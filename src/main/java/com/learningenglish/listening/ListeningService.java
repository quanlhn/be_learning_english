package com.learningenglish.listening;

import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import com.learningenglish.account.AccountService;
import com.learningenglish.listening.ListeningDtos.*;
import com.learningenglish.shadowing.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Listening sets a learner makes from their own text. The browser reads them aloud; the server keeps text only. */
@Service
@Transactional(readOnly=true)
public class ListeningService {
    static final int MAX_CHARS=3000,MAX_SENTENCES=40,MAX_SENTENCE=400,MAX_SETS=50,MAX_SETS_PER_DAY=100;
    private static final Set<Double> RATES=Set.of(0.75,0.9,1.0);
    private final JdbcTemplate jdbc;
    private final AccountService accounts;
    private final ShadowingService recordings;
    public ListeningService(JdbcTemplate jdbc,AccountService accounts,ShadowingService recordings) { this.jdbc=jdbc;this.accounts=accounts;this.recordings=recordings; }

    @Transactional
    public SetDetail create(UUID owner,CreateSet request) {
        String title=clean(request.title()),voice=request.voiceName()==null || request.voiceName().isBlank()?null:clean(request.voiceName());
        var sentences=request.sentences().stream().map(ListeningService::clean).toList();
        if(title.isEmpty() || sentences.isEmpty() || sentences.stream().anyMatch(s->s.isEmpty() || s.length()>MAX_SENTENCE) || sentences.size()>MAX_SENTENCES
                || sentences.stream().mapToInt(String::length).sum()>MAX_CHARS || !RATES.contains(request.playbackRate())) {
            throw new ShadowingProblem(HttpStatus.BAD_REQUEST,"INVALID_LISTENING_SET","A listening set has a name, 1 to 40 sentences of up to 400 characters, and at most 3000 characters in total.");
        }
        accounts.lockProfileForLearningWrite(owner);
        var previous=jdbc.query("SELECT id,deleted_at FROM listening_set WHERE account_id=? AND request_id=?",(rs,n)->new Object[]{rs.getObject(1,UUID.class),rs.getTimestamp(2)},owner,request.requestId());
        if(!previous.isEmpty()) {
            if(previous.get(0)[1]!=null) { throw ShadowingProblem.conflict("LISTENING_SET_DELETED","This listening set was deleted."); }
            var set=get(owner,(UUID)previous.get(0)[0]);
            if(!set.title().equals(title) || !set.locale().equals(request.locale()) || !Objects.equals(set.voiceName(),voice)
                    || set.playbackRate()!=request.playbackRate() || !set.sentences().stream().map(Sentence::text).toList().equals(sentences)) {
                throw ShadowingProblem.conflict("REQUEST_ID_REUSED","This request ID belongs to a different listening set.");
            } return set;
        }
        Instant now=Instant.now(),today=now.atOffset(ZoneOffset.UTC).toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC);
        if(jdbc.queryForObject("SELECT COUNT(*) FROM listening_set WHERE account_id=? AND deleted_at IS NULL",Integer.class,owner)>=MAX_SETS) {
            throw ShadowingProblem.conflict("LISTENING_SET_LIMIT","You already have 50 listening sets. Delete one first.");
        }
        if(jdbc.queryForObject("SELECT COUNT(*) FROM listening_set WHERE account_id=? AND created_at>=?",Integer.class,owner,Timestamp.from(today))>=MAX_SETS_PER_DAY) {
            throw new ShadowingProblem(HttpStatus.TOO_MANY_REQUESTS,"LISTENING_SET_QUOTA","Too many listening sets were made today.");
        }
        UUID id=UUID.randomUUID();
        jdbc.update("INSERT INTO listening_set(id,account_id,request_id,title,locale,voice_name,playback_rate,created_at) VALUES (?,?,?,?,?,?,?,?)",
                id,owner,request.requestId(),title,request.locale(),voice,request.playbackRate(),Timestamp.from(now));
        List<Object[]> rows=new ArrayList<>();
        for(String sentence:sentences) { rows.add(new Object[]{UUID.randomUUID(),id,owner,rows.size()+1,sentence}); }
        jdbc.batchUpdate("INSERT INTO listening_sentence(id,set_id,account_id,position,sentence_text) VALUES (?,?,?,?,?)",rows);
        return get(owner,id);
    }

    public SetPage list(UUID owner,int page,int size) {
        long count=jdbc.queryForObject("SELECT COUNT(*) FROM listening_set WHERE account_id=? AND deleted_at IS NULL",Long.class,owner);
        var items=jdbc.query("SELECT l.id,l.title,l.locale,l.voice_name,l.playback_rate,l.created_at,COUNT(s.id) sentences,COUNT(p.id) practised,MAX(p.updated_at) last_at FROM listening_set l"
                +" JOIN listening_sentence s ON s.set_id=l.id LEFT JOIN sentence_practice p ON p.listening_sentence_id=s.id AND p.account_id=l.account_id"
                +" WHERE l.account_id=? AND l.deleted_at IS NULL GROUP BY l.id,l.title,l.locale,l.voice_name,l.playback_rate,l.created_at ORDER BY l.created_at DESC,l.id DESC LIMIT ? OFFSET ?",
                (rs,n)->new SetSummary(rs.getObject("id",UUID.class),rs.getString("title"),rs.getString("locale"),rs.getString("voice_name"),rs.getDouble("playback_rate"),
                        rs.getTimestamp("created_at").toInstant(),rs.getInt("sentences"),rs.getInt("practised"),ShadowingLibraryService.instant(rs,"last_at")),owner,size,(long)page*size);
        return new SetPage(items,page,size,count,MAX_SETS);
    }

    public SetDetail get(UUID owner,UUID id) {
        var sentences=jdbc.query("SELECT s.id,s.position,s.sentence_text,p.last_shadowed_at,p.dictation_correct,p.dictation_total,p.dictation_at FROM listening_sentence s"
                +" LEFT JOIN sentence_practice p ON p.listening_sentence_id=s.id AND p.account_id=s.account_id WHERE s.set_id=? AND s.account_id=? ORDER BY s.position",
                (rs,n)->new Sentence(rs.getObject("id",UUID.class),rs.getInt("position"),rs.getString("sentence_text"),ShadowingLibraryService.progress(rs)),id,owner);
        return jdbc.query("SELECT * FROM listening_set WHERE id=? AND account_id=? AND deleted_at IS NULL",(rs,n)->new SetDetail(id,rs.getString("title"),rs.getString("locale"),
                rs.getString("voice_name"),rs.getDouble("playback_rate"),rs.getTimestamp("created_at").toInstant(),sentences),id,owner).stream().findFirst().orElseThrow(ShadowingProblem::missing);
    }

    /** Text, recordings, scores and progress go away; empty rows stay so deleting cannot reset daily limits. */
    @Transactional
    public void delete(UUID owner,UUID id) {
        accounts.lockProfileForLearningWrite(owner);get(owner,id);
        recordings.removeForListeningSet(owner,id);
        jdbc.update("DELETE FROM sentence_practice WHERE account_id=? AND listening_sentence_id IN (SELECT id FROM listening_sentence WHERE set_id=?)",owner,id);
        jdbc.update("UPDATE listening_sentence SET sentence_text='' WHERE set_id=? AND account_id=?",id,owner);
        jdbc.update("UPDATE listening_set SET title='',voice_name=NULL,deleted_at=CURRENT_TIMESTAMP WHERE id=? AND account_id=?",id,owner);
    }

    @Transactional
    public void practise(UUID owner,PracticeRequest request) {
        boolean segment=request.segmentId()!=null,dictation=request.dictationTotal()!=null;
        if(segment==(request.sentenceId()!=null) || dictation!=(request.dictationCorrect()!=null) || dictation && request.dictationCorrect()>request.dictationTotal()) {
            throw new ShadowingProblem(HttpStatus.BAD_REQUEST,"INVALID_PRACTICE","Send one sentence, and both dictation counts or neither.");
        }
        accounts.lockProfileForLearningWrite(owner);
        String column=segment?"segment_id":"listening_sentence_id";UUID id=segment?request.segmentId():request.sentenceId();
        if(!(segment?recordings.inLibrary(id):jdbc.queryForObject("SELECT COUNT(*) FROM listening_sentence s JOIN listening_set l ON l.id=s.set_id WHERE s.id=? AND s.account_id=? AND l.deleted_at IS NULL",Integer.class,id,owner)>0)) {
            throw ShadowingProblem.missing();
        }
        Timestamp now=Timestamp.from(Instant.now());
        if(jdbc.queryForObject("SELECT COUNT(*) FROM sentence_practice WHERE account_id=? AND "+column+"=?",Integer.class,owner,id)==0) {
            jdbc.update("INSERT INTO sentence_practice(id,account_id,"+column+",updated_at) VALUES (?,?,?,?)",UUID.randomUUID(),owner,id,now);
        }
        if(dictation) {
            jdbc.update("UPDATE sentence_practice SET dictation_correct=?,dictation_total=?,dictation_at=?,updated_at=? WHERE account_id=? AND "+column+"=?",request.dictationCorrect(),request.dictationTotal(),now,now,owner,id);
        } else { jdbc.update("UPDATE sentence_practice SET last_shadowed_at=?,updated_at=? WHERE account_id=? AND "+column+"=?",now,now,owner,id); }
    }

    /** One line of text: PostgreSQL rejects NUL, and other control characters have no use in a sentence. */
    private static String clean(String text) { return text.replaceAll("[\\p{Cntrl}\\s]+"," ").strip(); }
}
