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
    @MockitoBean PronunciationAssessmentGateway gateway;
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
    Take upload(Context c,UUID request) { return service.upload(c.owner(),c.attempt(),1,c.exercise().segments().get(0).id(),request,Mode.SHADOWING,1,WavAudioTest.wav(1)); }
    @Test void uploadPlaybackOwnershipIdempotencyAndCompletionRemainCompatible() throws Exception {
        var c=context();var request=UUID.randomUUID();var segment=c.exercise().segments().get(0);
        var upload=mvc.perform(multipart("/api/shadowing/takes").file(new MockMultipartFile("audio","voice.wav","audio/wav",WavAudioTest.wav(1)))
                .param("attemptId",Long.toString(c.attempt())).param("position","1").param("segmentId",segment.id().toString()).param("requestId",request.toString())
                .param("mode","SHADOWING").param("playbackRate","1").header("Authorization","Bearer "+c.token()))
                .andExpect(status().isCreated()).andReturn();
        UUID id=UUID.fromString(mapper.readTree(upload.getResponse().getContentAsByteArray()).path("id").asText());
        assertThat(upload(c,request).id()).isEqualTo(id);
        assertThatThrownBy(()->service.upload(c.owner(),c.attempt(),1,segment.id(),request,Mode.LISTEN_REPEAT,1,WavAudioTest.wav(1))).isInstanceOf(ShadowingProblem.class);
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
        assertThat(service.takes(c.owner(),null,0,20).items()).hasSize(1);
        assertThat(service.takes(c.owner(),null,0,20).assessmentEnabled()).isTrue();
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
        var c=context();var take=upload(c,UUID.randomUUID());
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
        var c=context();var take=upload(c,UUID.randomUUID());var job=service.assess(c.owner(),take.id());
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
        var c=context();
        assertThatThrownBy(()->service.upload(c.owner(),c.attempt(),1,c.exercise().segments().get(0).id(),UUID.randomUUID(),Mode.SHADOWING,1,new byte[80])).isInstanceOf(ShadowingProblem.class);
        var take=upload(c,UUID.randomUUID());var job=service.assess(c.owner(),take.id());
        when(gateway.assess(any(),anyString(),anyString())).thenThrow(new PronunciationAssessmentGateway.Failure("PROVIDER_BUSY",true));
        for(int i=0;i<3;i++) { jdbc.update("UPDATE speech_assessment_job SET next_run_at=? WHERE id=?",Timestamp.from(Instant.now().minusSeconds(1)),job.id());worker.processOne(); }
        assertThat(service.assessment(c.owner(),job.id()).status()).isEqualTo("FAILED");
        worker.processOne();verify(gateway,times(3)).assess(any(),anyString(),anyString());
    }
}
