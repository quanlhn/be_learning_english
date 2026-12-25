package com.learningenglish.shadowing;

import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.AccountService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class SpeechAssessmentWorker {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final RecordingStorage storage;
    private final PronunciationAssessmentGateway gateway;
    private final ShadowingSettings settings;
    private final ObjectMapper mapper;
    private final AccountService accounts;
    private final SpeechConsentService consents;
    public SpeechAssessmentWorker(JdbcTemplate jdbc,PlatformTransactionManager manager,RecordingStorage storage,
            PronunciationAssessmentGateway gateway,ShadowingSettings settings,ObjectMapper mapper,AccountService accounts,SpeechConsentService consents) {
        this.jdbc=jdbc;this.tx=new TransactionTemplate(manager);this.storage=storage;this.gateway=gateway;this.settings=settings;this.mapper=mapper;this.accounts=accounts;this.consents=consents;
    }
    record Work(UUID owner,UUID id,UUID token,UUID media,String text,String locale,int attempts) { }
    @Scheduled(fixedDelayString="${app.shadowing.worker-delay-ms:3000}",scheduler="shadowingScheduler")
    public void tick() {
        if(!settings.workerEnabled() || !settings.assessmentEnabled()) { return; }
        processOne();
    }
    public void processOne() {
        if(!settings.assessmentEnabled()) { return; }
        Work work=claim();if(work==null) { return; }
        try {
            byte[] audio=storage.read(work.media());
            // Checked last, right before the voice leaves the server: consent or the job may have changed since the claim.
            if(!consents.agreed(work.owner())) {
                jdbc.update("UPDATE speech_assessment_job SET status='CANCELLED',error_code='CONSENT_WITHDRAWN',lease_token=NULL,lease_until=NULL,updated_at=CURRENT_TIMESTAMP WHERE id=? AND lease_token=?",work.id(),work.token());return;
            }
            if(jdbc.queryForObject("SELECT COUNT(*) FROM speech_assessment_job WHERE id=? AND lease_token=? AND status='PROCESSING'",Integer.class,work.id(),work.token())==0) { return; }
            var scores=gateway.assess(audio,work.text(),work.locale());
            String json=mapper.writeValueAsString(scores);
            tx.executeWithoutResult(status->{
                if(jdbc.update("UPDATE speech_assessment_job SET status='SUCCEEDED',lease_token=NULL,lease_until=NULL,error_code=NULL,updated_at=CURRENT_TIMESTAMP WHERE id=? AND lease_token=? AND status='PROCESSING'",work.id(),work.token())==1) {
                    jdbc.update("INSERT INTO speech_assessment(job_id,provider,policy_version,overall_score,accuracy_score,fluency_score,completeness_score,prosody_score,recognized_text,detail_json,created_at) VALUES (?,'AZURE','scripted-v1',?,?,?,?,?,?,?,CURRENT_TIMESTAMP)",
                            work.id(),scores.overall(),scores.accuracy(),scores.fluency(),scores.completeness(),scores.prosody(),scores.recognizedText(),json);
                }
            });
        } catch(PronunciationAssessmentGateway.Failure failure) { fail(work,failure.code,failure.retryable); }
        catch(Exception failure) { fail(work,"ASSESSMENT_FAILED",false); }
    }
    Work claim() {
        return tx.execute(status->{
            jdbc.update("UPDATE speech_assessment_job SET status='FAILED',error_code='RETRY_LIMIT',lease_token=NULL,lease_until=NULL,updated_at=CURRENT_TIMESTAMP WHERE attempts>=3 AND (status='QUEUED' OR (status='PROCESSING' AND lease_until<CURRENT_TIMESTAMP))");
            var ids=jdbc.query("SELECT id FROM speech_assessment_job WHERE attempts<3 AND ((status='QUEUED' AND next_run_at<=CURRENT_TIMESTAMP) OR (status='PROCESSING' AND lease_until<CURRENT_TIMESTAMP)) ORDER BY next_run_at LIMIT 10",(rs,n)->rs.getObject(1,UUID.class));
            for(UUID id:ids) {
                UUID token=UUID.randomUUID();
                if(jdbc.update("UPDATE speech_assessment_job SET status='PROCESSING',attempts=attempts+1,lease_token=?,lease_until=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND attempts<3 AND ((status='QUEUED' AND next_run_at<=CURRENT_TIMESTAMP) OR (status='PROCESSING' AND lease_until<CURRENT_TIMESTAMP))",token,Timestamp.from(Instant.now().plusSeconds(120)),id)!=1) { continue; }
                var items=jdbc.query("SELECT t.account_id,t.media_id,t.reference_text,t.locale,j.attempts FROM speech_assessment_job j JOIN shadowing_take t ON t.id=j.take_id JOIN shadowing_media m ON m.id=t.media_id WHERE j.id=? AND m.deleted_at IS NULL AND m.expires_at>CURRENT_TIMESTAMP",(rs,n)->new Work(rs.getObject(1,UUID.class),id,token,rs.getObject(2,UUID.class),rs.getString(3),rs.getString(4),rs.getInt(5)),id);
                if(!items.isEmpty()) { return items.get(0); }
                jdbc.update("UPDATE speech_assessment_job SET status='CANCELLED',error_code='RECORDING_EXPIRED',lease_token=NULL,lease_until=NULL WHERE id=? AND lease_token=?",id,token);
            } return null;
        });
    }
    private void fail(Work work,String code,boolean retry) {
        jdbc.update("UPDATE speech_assessment_job SET status=?,error_code=?,lease_token=NULL,lease_until=NULL,next_run_at=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND lease_token=? AND status='PROCESSING'",
                retry && work.attempts()<3?"QUEUED":"FAILED",code,Timestamp.from(Instant.now().plusSeconds(30L*work.attempts())),work.id(),work.token());
    }
    @Scheduled(fixedDelayString="${app.shadowing.cleanup-delay-ms:60000}",scheduler="shadowingScheduler")
    public void expire() {
        if(!settings.workerEnabled()) { return; }
        purgeExpired();
    }
    public void purgeExpired() {
        var expired=jdbc.query("SELECT id,account_id FROM shadowing_media WHERE expires_at<=CURRENT_TIMESTAMP AND deleted_at IS NULL ORDER BY expires_at LIMIT 100",(rs,n)->Map.entry(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class)));
        for(var media:expired) { tx.executeWithoutResult(status->{
            accounts.lockProfileForLearningWrite(media.getValue());
            jdbc.update("UPDATE speech_assessment_job SET status='CANCELLED',lease_token=NULL,lease_until=NULL,error_code='RECORDING_EXPIRED',updated_at=CURRENT_TIMESTAMP WHERE take_id IN (SELECT id FROM shadowing_take WHERE media_id=?) AND status IN ('QUEUED','PROCESSING')",media.getKey());
            storage.remove(media.getKey());
        }); }
    }
}
