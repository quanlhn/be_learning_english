package com.learningenglish.shadowing;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import com.learningenglish.account.AccountService;
import com.learningenglish.shadowing.ShadowingDtos.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Nothing leaves the server for assessment unless the learner agreed to this provider and this notice. */
@Service
@Transactional(readOnly=true)
public class SpeechConsentService {
    static final String PROVIDER="AZURE";
    /** Raise when the notice text changes what is sent or to whom; everybody is then asked again. */
    static final int NOTICE_VERSION=1;
    private final JdbcTemplate jdbc;
    private final AccountService accounts;
    private final ShadowingSettings settings;
    public SpeechConsentService(JdbcTemplate jdbc,AccountService accounts,ShadowingSettings settings) { this.jdbc=jdbc;this.accounts=accounts;this.settings=settings; }
    public boolean agreed(UUID owner) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM speech_consent WHERE account_id=? AND purpose='ASSESSMENT' AND provider=? AND notice_version=?",Integer.class,owner,PROVIDER,NOTICE_VERSION)>0;
    }
    public Capabilities capabilities(UUID owner) {
        boolean on=settings.assessmentEnabled();
        return new Capabilities(on,on?PROVIDER:null,on?settings.azureRegion():null,NOTICE_VERSION,agreed(owner),
                settings.maxDurationSeconds(),settings.maxBytes(),settings.retentionDays(),settings.maxStoredMb());
    }
    @Transactional
    public Capabilities agree(UUID owner,ConsentPurpose purpose,int noticeVersion) {
        if(!settings.assessmentEnabled()) { throw new ShadowingProblem(HttpStatus.SERVICE_UNAVAILABLE,"ASSESSMENT_DISABLED","Automatic pronunciation assessment is not configured."); }
        if(noticeVersion!=NOTICE_VERSION) { throw ShadowingProblem.conflict("CONSENT_OUTDATED","The notice changed. Read it again before agreeing."); }
        accounts.lockProfileForLearningWrite(owner);
        Timestamp now=Timestamp.from(Instant.now());
        if(jdbc.update("UPDATE speech_consent SET notice_version=?,agreed_at=? WHERE account_id=? AND purpose=? AND provider=?",noticeVersion,now,owner,purpose.name(),PROVIDER)==0) {
            jdbc.update("INSERT INTO speech_consent(account_id,purpose,provider,notice_version,agreed_at) VALUES (?,?,?,?,?)",owner,purpose.name(),PROVIDER,noticeVersion,now);
        }
        return capabilities(owner);
    }
    @Transactional
    public void withdraw(UUID owner,ConsentPurpose purpose) {
        accounts.lockProfileForLearningWrite(owner);
        jdbc.update("DELETE FROM speech_consent WHERE account_id=? AND purpose=?",owner,purpose.name());
        jdbc.update("UPDATE speech_assessment_job SET status='CANCELLED',error_code='CONSENT_WITHDRAWN',lease_token=NULL,lease_until=NULL,updated_at=CURRENT_TIMESTAMP WHERE status IN ('QUEUED','PROCESSING') AND take_id IN (SELECT id FROM shadowing_take WHERE account_id=?)",owner);
    }
}
