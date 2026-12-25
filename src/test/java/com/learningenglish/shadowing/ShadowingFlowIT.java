package com.learningenglish.shadowing;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import com.fasterxml.jackson.databind.*;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import com.learningenglish.shadowing.ShadowingDtos.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"app.shadowing.assessment-enabled=true","app.shadowing.azure-region=eastus","app.shadowing.azure-key=test-only",
        "app.shadowing.worker-enabled=false","app.shadowing.daily-uploads=3","app.shadowing.daily-assessments=2",
        "app.matches.scheduling-enabled=false","app.telegram.worker-enabled=false"})
@AutoConfigureMockMvc @ActiveProfiles("test")
class ShadowingFlowIT {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    @Autowired AccountService accounts;
    @Autowired LearningService learning;
    @Autowired ShadowingContentAuthoringService author;
    @Autowired ShadowingService service;
    @Autowired SpeechAssessmentWorker worker;
    @Autowired SpeechConsentService consents;
    @Autowired RecordingStorage storage;
    @Autowired ShadowingSettings settings;
    @MockitoBean PronunciationAssessmentGateway gateway;
    void agree(Context c) { consents.agree(c.owner(),ConsentPurpose.ASSESSMENT,SpeechConsentService.NOTICE_VERSION); }
    record Context(UUID owner,String token,long attempt,Exercise exercise) { }
    Context context() throws Exception {
        var response=mvc.perform(post("/api/auth/register").contentType("application/json")
                .content(mapper.writeValueAsString(Map.of("email",UUID.randomUUID()+"@example.com","password","test-shadowing-password"))))
                .andExpect(status().isCreated()).andReturn();
        var body=mapper.readTree(response.getResponse().getContentAsByteArray());UUID owner=UUID.fromString(body.path("account").path("id").asText());
        accounts.replaceLearningPreferences(owner,new LearningPreferencesRequest(EnglishLevel.B1,Map.of()));
        UUID lesson=UUID.randomUUID();var manifest=new ShadowingImportCommand.Manifest(lesson,"Shadowing","Practice rhythm",EnglishLevel.B1,"daily-life","Daily life","en-US","sample.wav","Test-only synthesized tone",
                List.of(new ShadowingImportCommand.Segment(0,1000,"Good morning.","Stress morning"),new ShadowingImportCommand.Segment(1000,2000,"How are you?",null)));
        new TransactionTemplate(manager).executeWithoutResult(status->ShadowingImportCommand.publish(jdbc,author,manifest,WavAudioTest.wav(2),2000,lesson.toString().replace("-","")+"a".repeat(32)));
        var attempt=learning.start(owner,lesson,UUID.randomUUID());
        return new Context(owner,body.path("accessToken").asText(),attempt.id(),service.exercise(owner,attempt.id(),1));
    }
    Take upload(Context c,UUID request) { return service.upload(c.owner(),new TakeSource(c.attempt(),1,c.exercise().segments().get(0).id(),null),request,Mode.SHADOWING,1,WavAudioTest.wav(1)); }
    @Test void uploadPlaybackOwnershipIdempotencyAndCompletionRemainCompatible() throws Exception {
        var c=context();var request=UUID.randomUUID();var segment=c.exercise().segments().get(0);
        var upload=mvc.perform(multipart("/api/shadowing/takes").file(new MockMultipartFile("audio","voice.wav","audio/wav",WavAudioTest.wav(1)))
                .param("attemptId",Long.toString(c.attempt())).param("position","1").param("segmentId",segment.id().toString()).param("requestId",request.toString())
                .param("mode","SHADOWING").param("playbackRate","1").header("Authorization","Bearer "+c.token()))
                .andExpect(status().isCreated()).andReturn();
        UUID id=UUID.fromString(mapper.readTree(upload.getResponse().getContentAsByteArray()).path("id").asText());
        assertThat(upload(c,request).id()).isEqualTo(id);
        assertThatThrownBy(()->service.upload(c.owner(),new TakeSource(c.attempt(),1,segment.id(),null),request,Mode.LISTEN_REPEAT,1,WavAudioTest.wav(1))).isInstanceOf(ShadowingProblem.class);
        mvc.perform(get("/api/shadowing/takes/{id}/audio",id).header("Authorization","Bearer "+c.token()))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andExpect(content().bytes(WavAudioTest.wav(1)));
        var other=context();
        mvc.perform(get("/api/shadowing/takes/{id}/audio",id).header("Authorization","Bearer "+other.token())).andExpect(status().isNotFound());
        mvc.perform(get("/api/shadowing/attempts/{id}/questions/1",c.attempt()).header("Authorization","Bearer "+other.token())).andExpect(status().isNotFound());
        mvc.perform(get("/api/shadowing/takes/{id}/audio",id)).andExpect(status().isUnauthorized());
        var submit=mapper.writeValueAsString(Map.of("requestId",UUID.randomUUID(),"answer",Map.of("activityStatus","COMPLETED")));
        mvc.perform(post("/api/learning/attempts/{id}/questions/1/submissions",c.attempt()).header("Authorization","Bearer "+c.token()).contentType("application/json").content(submit))
                .andExpect(status().isOk()).andExpect(jsonPath("$.graded").value(false));
        mvc.perform(get("/api/learning/attempts/{id}/result",c.attempt()).header("Authorization","Bearer "+c.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.gradedQuestions").value(0)).andExpect(jsonPath("$.activities.length()").value(1));
        assertThat(service.takes(c.owner(),null,null,null,0,20).items()).hasSize(1);
        assertThat(service.takes(c.owner(),null,null,null,0,20).assessmentEnabled()).isTrue();
    }
    @Test void concurrentUploadReplaysOneTakeAndQuotaDoesNotBlockReplay() throws Exception {
        var c=context();var request=UUID.randomUUID();var pool=Executors.newFixedThreadPool(2);
        try {
            var one=pool.submit(()->upload(c,request));var two=pool.submit(()->upload(c,request));
            assertThat(one.get(10,TimeUnit.SECONDS).id()).isEqualTo(two.get(10,TimeUnit.SECONDS).id());
        } finally { pool.shutdownNow(); }
        upload(c,UUID.randomUUID());upload(c,UUID.randomUUID());
        assertThatThrownBy(()->upload(c,UUID.randomUUID())).isInstanceOf(ShadowingProblem.class);
        assertThat(upload(c,request)).isNotNull();
    }
    @Test void assessmentRunsOutsideTransactionsPersistsFeedbackAndDoesNotChargeAgainOnReplay() throws Exception {
        var c=context();agree(c);var take=upload(c,UUID.randomUUID());
        var scores=new Scores(80.0,81.0,79.0,100.0,null,"Good morning.",List.of());
        when(gateway.assess(any(),anyString(),anyString())).thenAnswer(invocation->{
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();return scores;
        });
        var job=service.assess(c.owner(),take.id());assertThat(service.assess(c.owner(),take.id()).id()).isEqualTo(job.id());
        worker.processOne();
        var result=service.assessment(c.owner(),job.id());assertThat(result.status()).isEqualTo("SUCCEEDED");assertThat(result.scores().accuracy()).isEqualTo(81);
        worker.processOne();verify(gateway,times(1)).assess(any(),anyString(),anyString());
        service.delete(c.owner(),take.id());assertThat(service.take(c.owner(),take.id()).available()).isFalse();
        assertThat(service.assessment(c.owner(),job.id()).scores()).isNull();
        assertThatThrownBy(()->service.recording(c.owner(),take.id())).isInstanceOf(ShadowingProblem.class);
    }
    @Test void staleLeasesRecoverAndExpiryCancelsQueuedWorkWithoutLosingCompletedScores() throws Exception {
        var c=context();agree(c);var take=upload(c,UUID.randomUUID());var job=service.assess(c.owner(),take.id());
        jdbc.update("UPDATE speech_assessment_job SET status='PROCESSING',lease_token=?,lease_until=? WHERE id=?",UUID.randomUUID(),Timestamp.from(Instant.now().minusSeconds(10)),job.id());
        when(gateway.assess(any(),anyString(),anyString())).thenReturn(new Scores(80.0,80.0,80.0,100.0,null,"Good morning",List.of()));
        worker.processOne();assertThat(service.assessment(c.owner(),job.id()).status()).isEqualTo("SUCCEEDED");
        var queuedTake=upload(c,UUID.randomUUID());var queued=service.assess(c.owner(),queuedTake.id());
        jdbc.update("UPDATE shadowing_media SET expires_at=? WHERE account_id=?",Timestamp.from(Instant.now().minusSeconds(1)),c.owner());
        worker.purgeExpired();
        assertThat(service.assessment(c.owner(),queued.id()).status()).isEqualTo("CANCELLED");
        assertThat(service.assessment(c.owner(),job.id()).scores()).isNotNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM shadowing_media WHERE account_id=? AND payload IS NOT NULL",Integer.class,c.owner())).isZero();
    }
    @Test void invalidMediaIsRejectedAndProviderRetriesAreBounded() throws Exception {
        var c=context();agree(c);
        assertThatThrownBy(()->service.upload(c.owner(),new TakeSource(c.attempt(),1,c.exercise().segments().get(0).id(),null),UUID.randomUUID(),Mode.SHADOWING,1,new byte[80])).isInstanceOf(ShadowingProblem.class);
        var take=upload(c,UUID.randomUUID());var job=service.assess(c.owner(),take.id());
        when(gateway.assess(any(),anyString(),anyString())).thenThrow(new PronunciationAssessmentGateway.Failure("PROVIDER_BUSY",true));
        for(int i=0;i<3;i++) { jdbc.update("UPDATE speech_assessment_job SET next_run_at=? WHERE id=?",Timestamp.from(Instant.now().minusSeconds(1)),job.id());worker.processOne(); }
        assertThat(service.assessment(c.owner(),job.id()).status()).isEqualTo("FAILED");
        worker.processOne();verify(gateway,times(3)).assess(any(),anyString(),anyString());
    }
    /** The same worker, with something happening between the claim and the call to the provider. */
    void processWhile(Runnable event) {
        var slow=new RecordingStorage() {
            public void write(UUID id,byte[] bytes) { storage.write(id,bytes); }
            public byte[] read(UUID id) { var bytes=storage.read(id);event.run();return bytes; }
            public void remove(UUID id) { storage.remove(id); }
        };
        new SpeechAssessmentWorker(jdbc,manager,slow,gateway,settings,mapper,accounts,consents).processOne();
    }
    @Test void aConsentOrJobLostAfterTheClaimStopsTheRecordingBeforeItLeaves() throws Exception {
        var c=context();agree(c);var job=service.assess(c.owner(),upload(c,UUID.randomUUID()).id());
        processWhile(()->consents.withdraw(c.owner(),ConsentPurpose.ASSESSMENT));
        assertThat(service.assessment(c.owner(),job.id()).status()).isEqualTo("CANCELLED");assertThat(service.assessment(c.owner(),job.id()).errorCode()).isEqualTo("CONSENT_WITHDRAWN");
        // Agreeing again does not revive the old claim.
        agree(c);assertThat(service.assess(c.owner(),job.takeId()).status()).isEqualTo("QUEUED");
        processWhile(()->{ consents.withdraw(c.owner(),ConsentPurpose.ASSESSMENT);agree(c); });
        assertThat(service.assessment(c.owner(),job.id()).status()).isEqualTo("CANCELLED");
        verify(gateway,never()).assess(any(),anyString(),anyString());
    }
    @Test void nothingIsSentWithoutConsentAndWithdrawingCancelsWaitingWork() throws Exception {
        var c=context();var take=upload(c,UUID.randomUUID());String auth="Bearer "+c.token();
        mvc.perform(get("/api/speech/capabilities").header("Authorization",auth)).andExpect(status().isOk()).andExpect(jsonPath("$.consented").value(false))
                .andExpect(jsonPath("$.provider").value("AZURE")).andExpect(jsonPath("$.region").value("eastus")).andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("test-only"))));
        mvc.perform(post("/api/shadowing/takes/{id}/assessments",take.id()).header("Authorization",auth)).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM speech_assessment_job WHERE take_id=?",Integer.class,take.id())).isZero();
        mvc.perform(put("/api/speech/consents/ASSESSMENT").header("Authorization",auth).contentType("application/json").content("{\"noticeVersion\":99}")).andExpect(status().isConflict());
        mvc.perform(put("/api/speech/consents/OTHER").header("Authorization",auth).contentType("application/json").content("{\"noticeVersion\":1}")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/speech/consents/ASSESSMENT").header("Authorization",auth).contentType("application/json").content("{\"noticeVersion\":1}")).andExpect(status().isOk()).andExpect(jsonPath("$.consented").value(true));
        var job=service.assess(c.owner(),take.id());
        mvc.perform(delete("/api/speech/consents/ASSESSMENT").header("Authorization",auth)).andExpect(status().isNoContent());
        assertThat(service.assessment(c.owner(),job.id()).status()).isEqualTo("CANCELLED");
        // A job that slips through, for example from an older server, is stopped by the worker as well.
        jdbc.update("UPDATE speech_assessment_job SET status='QUEUED' WHERE id=?",job.id());worker.processOne();
        assertThat(service.assessment(c.owner(),job.id()).errorCode()).isEqualTo("CONSENT_WITHDRAWN");
        verify(gateway,never()).assess(any(),anyString(),anyString());
        assertThatThrownBy(()->service.assess(c.owner(),take.id())).isInstanceOfSatisfying(ShadowingProblem.class,p->assertThat(p.code()).isEqualTo("CONSENT_REQUIRED"));
        agree(c);when(gateway.assess(any(),anyString(),anyString())).thenReturn(new Scores(80.0,80.0,80.0,100.0,null,"Good morning",List.of()));
        assertThat(service.assess(c.owner(),take.id()).status()).isEqualTo("QUEUED");worker.processOne();
        assertThat(service.assessment(c.owner(),job.id()).status()).isEqualTo("SUCCEEDED");verify(gateway,times(1)).assess(any(),anyString(),anyString());
    }
}
