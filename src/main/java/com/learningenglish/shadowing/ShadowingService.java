package com.learningenglish.shadowing;

import java.sql.*;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.AccountService;
import com.learningenglish.learning.*;
import com.learningenglish.shadowing.ShadowingDtos.*;
import org.springframework.http.HttpStatus;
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
    private final SpeechConsentService consents;
    /** Learners lock only their own account, so the shared cap needs one upload at a time, commit included. The app runs as one process. */
    private final java.util.concurrent.locks.ReentrantLock storing=new java.util.concurrent.locks.ReentrantLock();
    public ShadowingService(JdbcTemplate jdbc,LearningService learning,AccountService accounts,RecordingStorage storage,
            AudioNormalizer normalizer,ShadowingSettings settings,PlatformTransactionManager manager,ObjectMapper mapper,SpeechConsentService consents) {
        this.jdbc=jdbc; this.learning=learning; this.accounts=accounts; this.storage=storage;
        this.normalizer=normalizer; this.settings=settings; this.tx=new TransactionTemplate(manager); this.mapper=mapper;this.consents=consents;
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
    private record Origin(UUID questionVersionId,String text,String locale) { }
    private Origin origin(UUID owner,TakeSource source) {
        boolean lesson=source.attemptId()!=null || source.position()!=null;
        if(source.sentenceId()!=null?lesson || source.segmentId()!=null:source.segmentId()==null || lesson && (source.attemptId()==null || source.position()==null)) {
            throw new ShadowingProblem(HttpStatus.BAD_REQUEST,"INVALID_SOURCE","Send a lesson question with its segment, a library segment, or a sentence of your own.");
        }
        if(source.sentenceId()!=null) {
            return jdbc.query("SELECT s.sentence_text,l.locale FROM listening_sentence s JOIN listening_set l ON l.id=s.set_id WHERE s.id=? AND s.account_id=? AND l.deleted_at IS NULL",
                    (rs,n)->new Origin(null,rs.getString(1),rs.getString(2)),source.sentenceId(),owner).stream().findFirst().orElseThrow(ShadowingProblem::missing);
        }
        if(!lesson) {
            return jdbc.query("SELECT g.question_version_id,g.reference_text,e.locale FROM shadowing_segment g JOIN shadowing_exercise_version e ON e.question_version_id=g.question_version_id WHERE g.id=? AND "+ShadowingLibraryService.IN_LIBRARY,
                    (rs,n)->new Origin(rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3)),source.segmentId()).stream().findFirst().orElseThrow(ShadowingProblem::missing);
        }
        var exercise=exercise(owner,source.attemptId(),source.position());
        var segment=exercise.segments().stream().filter(s->s.id().equals(source.segmentId())).findFirst().orElseThrow(ShadowingProblem::missing);
        return new Origin(exercise.questionVersionId(),segment.text(),exercise.locale());
    }
    public Take upload(UUID owner,TakeSource source,UUID requestId,Mode mode,double rate,byte[] bytes) {
        if(!Set.of(0.75,0.9,1.0).contains(rate)) { throw ShadowingProblem.invalid("Unsupported playback rate."); }
        var checked=origin(owner,source);
        var audio=normalizer.normalize(bytes); String hash=hash(audio.bytes());
        storing.lock();
        try { return store(owner,source,requestId,mode,rate,checked,audio,hash); } finally { storing.unlock(); }
    }
    private Take store(UUID owner,TakeSource source,UUID requestId,Mode mode,double rate,Origin checked,AudioNormalizer.Audio audio,String hash) {
        return tx.execute(status->{
            accounts.lockProfileForLearningWrite(owner);
            var previous=jdbc.query("SELECT t.id,m.sha256 FROM shadowing_take t JOIN shadowing_media m ON m.id=t.media_id WHERE t.account_id=? AND t.request_id=?",
                    (rs,n)->Map.entry(rs.getObject(1,UUID.class),rs.getString(2)),owner,requestId);
            if(!previous.isEmpty()) {
                var take=take(owner,previous.get(0).getKey());
                if(!new TakeSource(take.attemptId(),take.questionPosition(),take.segmentId(),take.listeningSentenceId()).equals(source)
                        || take.mode()!=mode || take.playbackRate()!=rate || !hash.equals(previous.get(0).getValue())) {
                    throw ShadowingProblem.conflict("REQUEST_ID_REUSED","This request ID belongs to a different recording.");
                } return take;
            }
            // A listening set can be deleted while the audio is being normalized; its text must not come back.
            var origin=source.sentenceId()==null?checked:origin(owner,source);
            var now=Instant.now(); var since=now.atOffset(ZoneOffset.UTC).toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC);
            long count=jdbc.queryForObject("SELECT COUNT(*) FROM shadowing_take WHERE account_id=? AND created_at>=?",Long.class,owner,Timestamp.from(since));
            if(count>=settings.dailyUploads()) { throw quota(); }
            room(owner,audio.bytes().length);
            UUID id=UUID.randomUUID(),media=UUID.randomUUID();
            jdbc.update("INSERT INTO shadowing_media(id,account_id,content_type,size_bytes,duration_ms,sha256,created_at,expires_at) VALUES (?,?,?,?,?,?,?,?)",
                    media,owner,"audio/wav",audio.bytes().length,audio.durationMs(),hash,Timestamp.from(now),Timestamp.from(now.plus(Duration.ofDays(settings.retentionDays()))));
            storage.write(media,audio.bytes());
            jdbc.update("INSERT INTO shadowing_take(id,account_id,request_id,attempt_id,question_position,question_version_id,segment_id,listening_sentence_id,media_id,mode,playback_rate,reference_text,locale,created_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    id,owner,requestId,source.attemptId(),source.position(),origin.questionVersionId(),source.segmentId(),source.sentenceId(),media,mode.name(),rate,origin.text(),origin.locale(),Timestamp.from(now));
            return take(owner,id);
        });
    }
    /** Registration is open and the disk is small, so recordings have a cap per learner and one for everybody. */
    private void room(UUID owner,int adding) {
        String stored="SELECT COALESCE(SUM(size_bytes),0) FROM shadowing_media WHERE payload IS NOT NULL AND ";
        if(jdbc.queryForObject(stored+"account_id=?",Long.class,owner)+adding>settings.maxStoredMb()*1048576L) {
            throw ShadowingProblem.conflict("SHADOWING_STORAGE_FULL","Your saved recordings are full. Delete some of them first.");
        }
        if(jdbc.queryForObject(stored+"account_id IS NOT NULL",Long.class)+adding>settings.totalStoredMb()*1048576L) {
            throw ShadowingProblem.conflict("SHADOWING_STORAGE_TOTAL","The server has no room for more recordings right now.");
        }
    }
    public boolean inLibrary(UUID segment) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM shadowing_segment g WHERE g.id=? AND "+ShadowingLibraryService.IN_LIBRARY,Integer.class,segment)>0;
    }
    /** Must run inside the transaction that deletes the set, after the owner lock. Rows stay so daily limits still count them. */
    public void removeForListeningSet(UUID owner,UUID set) {
        for(UUID id:jdbc.query("SELECT t.id FROM shadowing_take t JOIN listening_sentence s ON s.id=t.listening_sentence_id WHERE t.account_id=? AND s.set_id=?",(rs,n)->rs.getObject(1,UUID.class),owner,set)) {
            remove(id);jdbc.update("UPDATE shadowing_take SET reference_text='' WHERE id=?",id);
        }
    }
    private void remove(UUID id) {
        jdbc.update("UPDATE speech_assessment_job SET status='CANCELLED',lease_token=NULL,lease_until=NULL,updated_at=CURRENT_TIMESTAMP WHERE take_id=?",id);
        jdbc.update("DELETE FROM speech_assessment WHERE job_id IN (SELECT id FROM speech_assessment_job WHERE take_id=?)",id);
        storage.remove(media(id));
    }
    private static final String TAKE_SQL="SELECT t.*,m.duration_ms,m.expires_at,m.deleted_at FROM shadowing_take t JOIN shadowing_media m ON m.id=t.media_id ";
    public Take take(UUID owner,UUID id) {
        return jdbc.query(TAKE_SQL+"WHERE t.account_id=? AND t.id=?",this::mapTake,owner,id).stream().findFirst().orElseThrow(ShadowingProblem::missing);
    }
    public TakePage takes(UUID owner,Long attempt,UUID segment,UUID sentence,int page,int size) {
        String where="WHERE t.account_id=?"+(attempt==null?"":" AND t.attempt_id=?")+(segment==null?"":" AND t.segment_id=?")+(sentence==null?"":" AND t.listening_sentence_id=?");
        List<Object> args=new ArrayList<>();args.add(owner);for(Object filter:Arrays.asList(attempt,segment,sentence)) { if(filter!=null) { args.add(filter); } }
        long count=jdbc.queryForObject("SELECT COUNT(*) FROM shadowing_take t "+where,Long.class,args.toArray());
        args.add(size);args.add((long)page*size);
        return new TakePage(jdbc.query(TAKE_SQL+where+" ORDER BY t.created_at DESC,t.id DESC LIMIT ? OFFSET ?",this::mapTake,args.toArray()),page,size,count,settings.assessmentEnabled());
    }
    private Take mapTake(ResultSet rs,int row) throws SQLException {
        UUID id=rs.getObject("id",UUID.class);var expires=rs.getTimestamp("expires_at").toInstant();
        return new Take(id,rs.getObject("attempt_id",Long.class),rs.getObject("question_position",Integer.class),rs.getObject("question_version_id",UUID.class),
                rs.getObject("segment_id",UUID.class),rs.getObject("listening_sentence_id",UUID.class),rs.getString("reference_text"),Mode.valueOf(rs.getString("mode")),rs.getDouble("playback_rate"),
                rs.getInt("duration_ms"),rs.getTimestamp("created_at").toInstant(),expires,
                rs.getTimestamp("deleted_at")==null && expires.isAfter(Instant.now()),assessmentForTake(id));
    }
    public byte[] recording(UUID owner,UUID id) { var take=take(owner,id); if(!take.available()) { throw gone(); } return storage.read(media(id)); }
    UUID media(UUID take) { return jdbc.queryForObject("SELECT media_id FROM shadowing_take WHERE id=?",UUID.class,take); }
    public void delete(UUID owner,UUID id) {
        tx.executeWithoutResult(status->{ accounts.lockProfileForLearningWrite(owner);take(owner,id);remove(id); });
    }
    public Assessment assess(UUID owner,UUID id) {
        return tx.execute(status->{
            accounts.lockProfileForLearningWrite(owner);var take=take(owner,id);if(!take.available()) { throw gone(); }
            var existing=assessmentForTake(id);// A withdrawn consent cancels the job; asking again after agreeing resumes it with the attempts it has left.
            boolean cancelled=existing!=null && existing.status().equals("CANCELLED");
            if(existing!=null && !cancelled) { return existing; }
            if(!settings.assessmentEnabled()) { throw new ShadowingProblem(HttpStatus.SERVICE_UNAVAILABLE,"ASSESSMENT_DISABLED","Automatic pronunciation assessment is not configured. Your recording is saved."); }
            if(!consents.agreed(owner)) { throw new ShadowingProblem(HttpStatus.FORBIDDEN,"CONSENT_REQUIRED","Agree to send this recording to the assessment provider first."); }
            if(cancelled) {
                jdbc.update("UPDATE speech_assessment_job SET status='QUEUED',error_code=NULL,next_run_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP WHERE id=?",existing.id());
                return assessmentForTake(id);
            }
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
    private ShadowingProblem gone() { return new ShadowingProblem(HttpStatus.GONE,"RECORDING_EXPIRED","Recording has expired or was deleted."); }
    private ShadowingProblem quota() { return new ShadowingProblem(HttpStatus.TOO_MANY_REQUESTS,"SHADOWING_QUOTA","Daily recording or assessment limit reached."); }
}
