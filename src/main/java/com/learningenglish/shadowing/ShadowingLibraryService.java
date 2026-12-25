package com.learningenglish.shadowing;

import java.sql.*;
import java.time.Instant;
import java.util.*;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.shadowing.ShadowingDtos.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Published shadowing lessons for practice outside a lesson attempt, with the learner's own progress. */
@Service
@Transactional(readOnly=true)
public class ShadowingLibraryService {
    private static final String READY="l.published=TRUE AND q.approved=TRUE AND q.learner_visible=TRUE AND q.retired=FALSE";
    /** Condition on alias g (shadowing_segment). */
    static final String IN_LIBRARY="EXISTS (SELECT 1 FROM learning_lesson_question lq JOIN learning_lesson l ON l.id=lq.lesson_id JOIN learning_question_version q ON q.id=lq.question_version_id WHERE lq.question_version_id=g.question_version_id AND "+READY+")";
    private final JdbcTemplate jdbc;
    public ShadowingLibraryService(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    public Library list(UUID owner,EnglishLevel level) {
        var lessons=jdbc.query("SELECT l.id,l.title,l.english_level,COUNT(g.id) segments,COUNT(p.id) practised,SUM(g.end_ms-g.start_ms) duration_ms,MAX(p.updated_at) last_at"
                +" FROM learning_lesson l JOIN learning_lesson_question lq ON lq.lesson_id=l.id JOIN learning_question_version q ON q.id=lq.question_version_id"
                +" JOIN shadowing_segment g ON g.question_version_id=q.id LEFT JOIN sentence_practice p ON p.segment_id=g.id AND p.account_id=?"
                +" WHERE "+READY+" GROUP BY l.id,l.title,l.english_level ORDER BY l.english_level,l.title,l.id",(rs,n)->new LibraryLesson(
                rs.getObject("id",UUID.class),rs.getString("title"),rs.getString("english_level"),rs.getInt("segments"),rs.getInt("practised"),
                rs.getInt("duration_ms"),instant(rs,"last_at")),owner);
        var levels=lessons.stream().map(LibraryLesson::level).distinct().toList();
        var resume=lessons.stream().filter(l->l.practised()>0 && l.practised()<l.segments()).max(Comparator.comparing(LibraryLesson::lastPractisedAt)).orElse(null);
        return new Library(levels,level==null?lessons:lessons.stream().filter(l->l.level().equals(level.name())).toList(),resume);
    }
    public LibraryDetail lesson(UUID owner,UUID lesson) {
        var parts=new LinkedHashMap<UUID,LibraryPart>();
        jdbc.query("SELECT e.question_version_id,e.locale,e.source_credit,g.id,g.start_ms,g.end_ms,g.reference_text,g.focus_note,p.last_shadowed_at,p.dictation_correct,p.dictation_total,p.dictation_at"
                +" FROM learning_lesson l JOIN learning_lesson_question lq ON lq.lesson_id=l.id JOIN learning_question_version q ON q.id=lq.question_version_id"
                +" JOIN shadowing_exercise_version e ON e.question_version_id=q.id JOIN shadowing_segment g ON g.question_version_id=q.id"
                +" LEFT JOIN sentence_practice p ON p.segment_id=g.id AND p.account_id=? WHERE l.id=? AND "+READY+" ORDER BY lq.position,g.position",rs->{
            UUID version=rs.getObject("question_version_id",UUID.class);var part=parts.get(version);
            if(part==null) { part=new LibraryPart(version,rs.getString("locale"),"/api/shadowing/exercises/"+version+"/audio",rs.getString("source_credit"),new ArrayList<>());parts.put(version,part); }
            int position=parts.values().stream().mapToInt(p->p.segments().size()).sum()+1;
            part.segments().add(new LibrarySegment(rs.getObject("id",UUID.class),position,rs.getInt("start_ms"),rs.getInt("end_ms"),rs.getString("reference_text"),rs.getString("focus_note"),progress(rs)));
        },owner,lesson);
        if(parts.isEmpty()) { throw ShadowingProblem.missing(); }
        return jdbc.queryForObject("SELECT title,objective,english_level FROM learning_lesson WHERE id=?",(rs,n)->new LibraryDetail(lesson,rs.getString(1),rs.getString(2),rs.getString(3),List.copyOf(parts.values())),lesson);
    }
    /** Reads the sentence_practice columns of a LEFT JOIN; null when the sentence was never practised. */
    public static Progress progress(ResultSet rs) throws SQLException {
        var progress=new Progress(instant(rs,"last_shadowed_at"),rs.getObject("dictation_correct",Integer.class),rs.getObject("dictation_total",Integer.class),instant(rs,"dictation_at"));
        return progress.lastShadowedAt()==null && progress.dictationAt()==null?null:progress;
    }
    public static Instant instant(ResultSet rs,String column) throws SQLException { var at=rs.getTimestamp(column);return at==null?null:at.toInstant(); }
}
