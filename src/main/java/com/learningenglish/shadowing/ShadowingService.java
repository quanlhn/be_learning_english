package com.learningenglish.shadowing;

import java.sql.*;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.AccountService;
import com.learningenglish.learning.*;
import com.learningenglish.shadowing.ShadowingDtos.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ShadowingService {
    private final JdbcTemplate jdbc;
    private final LearningService learning;
    private final AccountService accounts;
    private final RecordingStorage storage;
    private final AudioNormalizer normalizer;
    private final ShadowingSettings settings;
    private final TransactionTemplate tx;
    private final ObjectMapper mapper;
    public ShadowingService(JdbcTemplate jdbc,LearningService learning,AccountService accounts,RecordingStorage storage,
            AudioNormalizer normalizer,ShadowingSettings settings,PlatformTransactionManager manager,ObjectMapper mapper) {
        this.jdbc=jdbc; this.learning=learning; this.accounts=accounts; this.storage=storage;
        this.normalizer=normalizer; this.settings=settings; this.tx=new TransactionTemplate(manager); this.mapper=mapper;
    }
    public Exercise exercise(UUID owner,long attempt,int position) {
        var question=learning.question(owner,attempt,position);
        if(question.type()!=QuestionType.SELF_RECORDING) { throw ShadowingProblem.missing(); }
        var versions=jdbc.query("SELECT * FROM shadowing_exercise_version WHERE question_version_id=?",(rs,n)->new Exercise(
                question.questionVersionId(),rs.getString("reference_text"),rs.getString("locale"),
                "/api/shadowing/exercises/"+question.questionVersionId()+"/audio",rs.getString("source_credit"),
                segments(question.questionVersionId()),settings.assessmentEnabled(),settings.maxDurationSeconds(),settings.maxBytes(),settings.retentionDays()),question.questionVersionId());
        if(versions.isEmpty()) { throw ShadowingProblem.missing(); } return versions.get(0);
    }
    private List<Segment> segments(UUID version) {
        return jdbc.query("SELECT * FROM shadowing_segment WHERE question_version_id=? ORDER BY position",(rs,n)->new Segment(
                rs.getObject("id",UUID.class),rs.getInt("position"),rs.getInt("start_ms"),rs.getInt("end_ms"),
                rs.getString("reference_text"),rs.getString("focus_note")),version);
    }
    public byte[] modelAudio(UUID version) {
        var ids=jdbc.query("SELECT s.media_id FROM shadowing_exercise_version s JOIN learning_question_version q ON q.id=s.question_version_id WHERE s.question_version_id=? AND q.approved=TRUE AND q.learner_visible=TRUE",
                (rs,n)->rs.getObject(1,UUID.class),version);
        if(ids.isEmpty()) { throw ShadowingProblem.missing(); } return storage.read(ids.get(0));
    }
    public Take upload(UUID owner,long attempt,int position,UUID segmentId,UUID requestId,Mode mode,double rate,byte[] bytes) {
        if(!Set.of(0.75,0.9,1.0).contains(rate)) { throw ShadowingProblem.invalid("Unsupported playback rate."); }
        var exercise=exercise(owner,attempt,position);
        var segment=exercise.segments().stream().filter(s->s.id().equals(segmentId)).findFirst().orElseThrow(ShadowingProblem::missing);
        var audio=normalizer.normalize(bytes); String hash=hash(audio.bytes());
        return tx.execute(status->{
            accounts.lockProfileForLearningWrite(owner);
            var previous=jdbc.query("SELECT t.id,m.sha256 FROM shadowing_take t JOIN shadowing_media m ON m.id=t.media_id WHERE t.account_id=? AND t.request_id=?",
                    (rs,n)->Map.entry(rs.getObject(1,UUID.class),rs.getString(2)),owner,requestId);
            if(!previous.isEmpty()) {
                var take=take(owner,previous.get(0).getKey());
                if(take.attemptId()!=attempt || take.questionPosition()!=position || !take.segmentId().equals(segmentId)
                        || take.mode()!=mode || take.playbackRate()!=rate || !hash.equals(previous.get(0).getValue())) {
                    throw ShadowingProblem.conflict("REQUEST_ID_REUSED","This request ID belongs to a different recording.");
                } return take;
            }
            var now=Instant.now(); var since=now.atOffset(ZoneOffset.UTC).toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC);
            long count=jdbc.queryForObject("SELECT COUNT(*) FROM shadowing_take WHERE account_id=? AND created_at>=?",Long.class,owner,Timestamp.from(since));
            if(count>=settings.dailyUploads()) { throw quota(); }
            UUID id=UUID.randomUUID(),media=UUID.randomUUID();
            jdbc.update("INSERT INTO shadowing_media(id,account_id,content_type,size_bytes,duration_ms,sha256,created_at,expires_at) VALUES (?,?,?,?,?,?,?,?)",
                    media,owner,"audio/wav",audio.bytes().length,audio.durationMs(),hash,Timestamp.from(now),Timestamp.from(now.plus(Duration.ofDays(settings.retentionDays()))));
            storage.write(media,audio.bytes());
            jdbc.update("INSERT INTO shadowing_take(id,account_id,request_id,attempt_id,question_position,question_version_id,segment_id,media_id,mode,playback_rate,reference_text,locale,created_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    id,owner,requestId,attempt,position,exercise.questionVersionId(),segmentId,media,mode.name(),rate,segment.text(),exercise.locale(),Timestamp.from(now));
            return take(owner,id);
        });
    }
    private static final String TAKE_SQL="SELECT t.*,m.duration_ms,m.expires_at,m.deleted_at FROM shadowing_take t JOIN shadowing_media m ON m.id=t.media_id ";
    public Take take(UUID owner,UUID id) {
        return jdbc.query(TAKE_SQL+"WHERE t.account_id=? AND t.id=?",this::mapTake,owner,id).stream().findFirst().orElseThrow(ShadowingProblem::missing);
    }
    public TakePage takes(UUID owner,Long attempt,int page,int size) {
        String where="WHERE t.account_id=?"+(attempt==null?"":" AND t.attempt_id=?");
        List<Object> args=new ArrayList<>();args.add(owner);if(attempt!=null) { args.add(attempt); }
        long count=jdbc.queryForObject("SELECT COUNT(*) FROM shadowing_take t "+where,Long.class,args.toArray());
        args.add(size);args.add((long)page*size);
        return new TakePage(jdbc.query(TAKE_SQL+where+" ORDER BY t.created_at DESC,t.id DESC LIMIT ? OFFSET ?",this::mapTake,args.toArray()),page,size,count,settings.assessmentEnabled());
    }
    private Take mapTake(ResultSet rs,int row) throws SQLException {
        UUID id=rs.getObject("id",UUID.class);var expires=rs.getTimestamp("expires_at").toInstant();
        return new Take(id,rs.getLong("attempt_id"),rs.getInt("question_position"),rs.getObject("question_version_id",UUID.class),
                rs.getObject("segment_id",UUID.class),rs.getString("reference_text"),Mode.valueOf(rs.getString("mode")),rs.getDouble("playback_rate"),
                rs.getInt("duration_ms"),rs.getTimestamp("created_at").toInstant(),expires,
                rs.getTimestamp("deleted_at")==null && expires.isAfter(Instant.now()),assessmentForTake(id));
    }
    public byte[] recording(UUID owner,UUID id) { var take=take(owner,id); if(!take.available()) { throw gone(); } return storage.read(media(id)); }
    UUID media(UUID take) { return jdbc.queryForObject("SELECT media_id FROM shadowing_take WHERE id=?",UUID.class,take); }
    public void delete(UUID owner,UUID id) {
        tx.executeWithoutResult(status->{ accounts.lockProfileForLearningWrite(owner);take(owner,id);
            jdbc.update("UPDATE speech_assessment_job SET status='CANCELLED',lease_token=NULL,lease_until=NULL,updated_at=CURRENT_TIMESTAMP WHERE take_id=?",id);
            jdbc.update("DELETE FROM speech_assessment WHERE job_id IN (SELECT id FROM speech_assessment_job WHERE take_id=?)",id);
            storage.remove(media(id));
        });
    }
    public Assessment assess(UUID owner,UUID id) {
        return tx.execute(status->{
            accounts.lockProfileForLearningWrite(owner);var take=take(owner,id);if(!take.available()) { throw gone(); }
            var existing=assessmentForTake(id);if(existing!=null) { return existing; }
            if(!settings.assessmentEnabled()) { throw new ShadowingProblem(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,"ASSESSMENT_DISABLED","Automatic pronunciation assessment is not configured. Your recording is saved."); }
            Instant now=Instant.now(),since=now.atOffset(ZoneOffset.UTC).toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC);
            long count=jdbc.queryForObject("SELECT COUNT(*) FROM speech_assessment_job j JOIN shadowing_take t ON t.id=j.take_id WHERE t.account_id=? AND j.created_at>=?",Long.class,owner,Timestamp.from(since));
            if(count>=settings.dailyAssessments()) { throw quota(); }
            UUID job=UUID.randomUUID();
            jdbc.update("INSERT INTO speech_assessment_job(id,take_id,status,next_run_at,created_at,updated_at) VALUES (?,?,'QUEUED',?,?,?)",job,id,Timestamp.from(now),Timestamp.from(now),Timestamp.from(now));
            return assessmentForTake(id);
        });
    }
    public Assessment assessment(UUID owner,UUID job) {
        var ids=jdbc.query("SELECT t.id FROM speech_assessment_job j JOIN shadowing_take t ON t.id=j.take_id WHERE j.id=? AND t.account_id=?",(rs,n)->rs.getObject(1,UUID.class),job,owner);
        if(ids.isEmpty()) { throw ShadowingProblem.missing(); } return assessmentForTake(ids.get(0));
    }
    Assessment assessmentForTake(UUID take) {
        return jdbc.query("SELECT j.*,a.detail_json FROM speech_assessment_job j LEFT JOIN speech_assessment a ON a.job_id=j.id WHERE j.take_id=?",(rs,n)->{
            Scores scores=null;String detail=rs.getString("detail_json");
            if(detail!=null) { try { scores=mapper.readValue(detail,Scores.class); } catch(java.io.IOException failure) { throw new IllegalStateException("Invalid stored assessment."); } }
            return new Assessment(rs.getObject("id",UUID.class),take,rs.getString("status"),rs.getString("error_code"),scores,rs.getTimestamp("updated_at").toInstant());
        },take).stream().findFirst().orElse(null);
    }
    static String hash(byte[] bytes) { try { return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch(java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); } }
    private ShadowingProblem gone() { return new ShadowingProblem(org.springframework.http.HttpStatus.GONE,"RECORDING_EXPIRED","Recording has expired or was deleted."); }
    private ShadowingProblem quota() { return new ShadowingProblem(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS,"SHADOWING_QUOTA","Daily recording or assessment limit reached."); }
}
