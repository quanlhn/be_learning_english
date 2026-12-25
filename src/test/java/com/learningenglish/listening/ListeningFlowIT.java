package com.learningenglish.listening;

import java.util.*;
import java.util.stream.*;
import com.fasterxml.jackson.databind.*;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import com.learningenglish.listening.ListeningDtos.*;
import com.learningenglish.shadowing.*;
import com.learningenglish.shadowing.ShadowingDtos.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Each stored test recording is about 32 kB per second, so 1 MB per learner and 2 MB in total are reached quickly. */
@SpringBootTest(properties={"app.shadowing.worker-enabled=false","app.shadowing.max-stored-mb=1","app.shadowing.total-stored-mb=2",
        "app.matches.scheduling-enabled=false","app.telegram.worker-enabled=false"})
@AutoConfigureMockMvc @ActiveProfiles("test")
class ListeningFlowIT {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    @Autowired ShadowingContentAuthoringService author;
    @Autowired ShadowingLibraryService library;
    @Autowired ShadowingService recordings;
    @Autowired ListeningService listening;
    record Learner(UUID id,String token) { }
    @BeforeEach void emptyStorage() { jdbc.update("UPDATE shadowing_media SET payload=NULL,deleted_at=CURRENT_TIMESTAMP WHERE account_id IS NOT NULL"); }

    Learner learner() throws Exception {
        var body=mapper.readTree(mvc.perform(post("/api/auth/register").contentType("application/json").content(mapper.writeValueAsString(Map.of("email",UUID.randomUUID()+"@example.com","password","test-listening-password"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsByteArray());
        return new Learner(UUID.fromString(body.at("/account/id").asText()),"Bearer "+body.path("accessToken").asText());
    }
    UUID lesson(EnglishLevel level) {
        UUID lesson=UUID.randomUUID();
        var manifest=new ShadowingImportCommand.Manifest(lesson,"Library "+lesson,"Practice rhythm",level,"daily-life","Daily life","en-GB","sample.wav","Test-only synthesized tone",
                List.of(new ShadowingImportCommand.Segment(0,1000,"Good morning.","Stress morning"),new ShadowingImportCommand.Segment(1000,2000,"How are you?",null)));
        new TransactionTemplate(manager).executeWithoutResult(s->TestLessons.publish(jdbc,author,manifest,lesson));
        return lesson;
    }
    CreateSet request(String... sentences) { return new CreateSet(UUID.randomUUID(),"A day off","en-US","Test voice",0.9,List.of(sentences)); }
    Take take(Learner l,TakeSource source,UUID request,int seconds) { return recordings.upload(l.id(),source,request,Mode.LISTEN_REPEAT,1,TestLessons.wav(seconds)); }
    static TakeSource sentence(UUID id) { return new TakeSource(null,null,null,id); }
    static TakeSource segment(UUID id) { return new TakeSource(null,null,id,null); }
    static void refused(String code,org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ShadowingProblem.class,p->assertThat(p.code()).isEqualTo(code));
    }
    ResultActions create(Learner l,CreateSet set) throws Exception { return mvc.perform(post("/api/listening/sets").header("Authorization",l.token()).contentType("application/json").content(mapper.writeValueAsString(set))); }

    @Test void aLearnerMakesPractisesAndDeletesTheirOwnSet() throws Exception {
        var me=learner();var other=learner();var request=request("I need  a day\noff.","Is that all right?");
        var created=mapper.readTree(create(me,request).andExpect(status().isCreated()).andExpect(jsonPath("$.sentences.length()").value(2))
                .andExpect(jsonPath("$.sentences[0].text").value("I need a day off.")).andExpect(jsonPath("$.sentences[0].progress").doesNotExist()).andReturn().getResponse().getContentAsByteArray());
        UUID set=UUID.fromString(created.path("id").asText()),first=UUID.fromString(created.at("/sentences/0/id").asText());
        create(me,request).andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(set.toString()));
        create(me,new CreateSet(request.requestId(),"Another name","en-US","Test voice",0.9,request.sentences())).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REQUEST_ID_REUSED"));

        String practice="{\"sentenceId\":\""+first+"\",\"dictationCorrect\":4,\"dictationTotal\":5}";
        mvc.perform(put("/api/listening/practice").header("Authorization",me.token()).contentType("application/json").content(practice)).andExpect(status().isNoContent());
        listening.practise(me.id(),new PracticeRequest(null,first,null,null));listening.practise(me.id(),new PracticeRequest(null,first,null,null));
        var progress=listening.get(me.id(),set).sentences().get(0).progress();
        assertThat(progress.lastShadowedAt()).isNotNull();assertThat(progress.dictationCorrect()).isEqualTo(4);assertThat(progress.dictationTotal()).isEqualTo(5);
        assertThat(listening.list(me.id(),0,20).items()).singleElement().satisfies(s->{ assertThat(s.sentences()).isEqualTo(2);assertThat(s.practised()).isEqualTo(1); });
        refused("INVALID_PRACTICE",()->listening.practise(me.id(),new PracticeRequest(null,first,null,5)));
        refused("INVALID_PRACTICE",()->listening.practise(me.id(),new PracticeRequest(null,first,6,5)));
        refused("INVALID_PRACTICE",()->listening.practise(me.id(),new PracticeRequest(null,null,1,5)));

        UUID recording=UUID.randomUUID();var take=take(me,sentence(first),recording,1);
        assertThat(take.attemptId()).isNull();assertThat(take.questionPosition()).isNull();assertThat(take.segmentId()).isNull();assertThat(take.listeningSentenceId()).isEqualTo(first);
        assertThat(take.referenceText()).isEqualTo("I need a day off.");
        assertThat(take(me,sentence(first),recording,1).id()).isEqualTo(take.id());
        UUID second=UUID.fromString(created.at("/sentences/1/id").asText());
        refused("REQUEST_ID_REUSED",()->take(me,sentence(second),recording,1));
        assertThat(recordings.takes(me.id(),null,null,first,0,20).items()).hasSize(1);assertThat(recordings.takes(me.id(),null,null,second,0,20).items()).isEmpty();

        for(var call:List.of(get("/api/listening/sets/{id}",set),delete("/api/listening/sets/{id}",set),put("/api/listening/practice").contentType("application/json").content(practice))) {
            mvc.perform(call.header("Authorization",other.token())).andExpect(status().isNotFound());
        }
        refused("SHADOWING_NOT_FOUND",()->take(other,sentence(first),UUID.randomUUID(),1));
        mvc.perform(get("/api/listening/sets")).andExpect(status().isUnauthorized());

        mvc.perform(delete("/api/listening/sets/{id}",set).header("Authorization",me.token())).andExpect(status().isNoContent());
        mvc.perform(get("/api/listening/sets/{id}",set).header("Authorization",me.token())).andExpect(status().isNotFound());
        create(me,request).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LISTENING_SET_DELETED"));
        assertThat(recordings.take(me.id(),take.id())).satisfies(t->{ assertThat(t.available()).isFalse();assertThat(t.referenceText()).isEmpty(); });
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM listening_sentence WHERE set_id=? AND sentence_text<>''",Integer.class,set)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sentence_practice WHERE account_id=?",Integer.class,me.id())).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM shadowing_media WHERE account_id=? AND payload IS NOT NULL",Integer.class,me.id())).isZero();
        refused("SHADOWING_NOT_FOUND",()->take(me,sentence(first),UUID.randomUUID(),1));
    }
    @Test void theServerChecksEveryLimitItself() throws Exception {
        var me=learner();
        create(me,request("x".repeat(401))).andExpect(status().isBadRequest());
        create(me,request(Collections.nCopies(41,"Hello.").toArray(String[]::new))).andExpect(status().isBadRequest());
        create(me,request()).andExpect(status().isBadRequest());create(me,request("Hello."," ")).andExpect(status().isBadRequest());
        create(me,request(Collections.nCopies(8,"x".repeat(376)).toArray(String[]::new))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_LISTENING_SET"));
        create(me,request(Collections.nCopies(8,"x".repeat(375)).toArray(String[]::new))).andExpect(status().isCreated());
        create(me,new CreateSet(UUID.randomUUID(),"Name","vi-VN",null,1,List.of("Hello."))).andExpect(status().isBadRequest());
        create(me,new CreateSet(UUID.randomUUID(),"Name","en-US",null,2,List.of("Hello."))).andExpect(status().isBadRequest());
        create(me,new CreateSet(UUID.randomUUID(),"Name\u0000","en-US",null,1,List.of("Hel\u0000lo."))).andExpect(status().isCreated()).andExpect(jsonPath("$.sentences[0].text").value("Hel lo."));
        for(int i=2;i<ListeningService.MAX_SETS;i++) { listening.create(me.id(),request("Sentence "+i)); }
        create(me,request("One more.")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LISTENING_SET_LIMIT"));
    }
    @Test void theLibraryShowsPublishedLessonsWithMyProgressAndRecordsWithoutAnAttempt() throws Exception {
        var me=learner();var other=learner();UUID b1=lesson(EnglishLevel.B1);lesson(EnglishLevel.C1);
        var detail=library.lesson(me.id(),b1);var segments=detail.parts().get(0).segments();UUID segment=segments.get(1).id();
        assertThat(segments).extracting(LibrarySegment::position).containsExactly(1,2);assertThat(detail.parts().get(0).locale()).isEqualTo("en-GB");
        listening.practise(me.id(),new PracticeRequest(segment,null,null,null));
        assertThat(library.lesson(me.id(),b1).parts().get(0).segments().get(1).progress().lastShadowedAt()).isNotNull();
        assertThat(library.lesson(other.id(),b1).parts().get(0).segments().get(1).progress()).isNull();
        var list=library.list(me.id(),EnglishLevel.B1);
        assertThat(list.levels()).contains("B1","C1").doesNotContain("C2");assertThat(list.resume().id()).isEqualTo(b1);
        assertThat(list.lessons()).allMatch(l->l.level().equals("B1")).anySatisfy(l->{ assertThat(l.id()).isEqualTo(b1);assertThat(l.segments()).isEqualTo(2);assertThat(l.practised()).isEqualTo(1);assertThat(l.durationMs()).isEqualTo(2000); });
        assertThat(library.list(other.id(),null).resume()).isNull();
        mvc.perform(get("/api/shadowing/library").param("level","B1").header("Authorization",me.token())).andExpect(status().isOk());
        mvc.perform(get("/api/shadowing/library").param("level","A1").header("Authorization",me.token())).andExpect(status().isBadRequest());

        UUID request=UUID.randomUUID();
        var upload=mvc.perform(multipart("/api/shadowing/takes").file(new MockMultipartFile("audio","voice.wav","audio/wav",TestLessons.wav(1))).param("segmentId",segment.toString())
                .param("requestId",request.toString()).param("mode","LISTEN_REPEAT").param("playbackRate","1").header("Authorization",me.token())).andExpect(status().isCreated())
                .andExpect(jsonPath("$.attemptId").doesNotExist()).andExpect(jsonPath("$.referenceText").value("How are you?")).andReturn();
        UUID id=UUID.fromString(mapper.readTree(upload.getResponse().getContentAsByteArray()).path("id").asText());
        assertThat(take(me,segment(segment),request,1).id()).isEqualTo(id);
        refused("REQUEST_ID_REUSED",()->take(me,segment(segments.get(0).id()),request,1));
        assertThat(recordings.takes(me.id(),null,segment,null,0,20).items()).hasSize(1);assertThat(recordings.takes(other.id(),null,segment,null,0,20).items()).isEmpty();
        mvc.perform(get("/api/shadowing/takes/{id}/audio",id).header("Authorization",other.token())).andExpect(status().isNotFound());
        for(var bad:List.of(new TakeSource(null,null,null,null),new TakeSource(1L,1,null,UUID.randomUUID()),new TakeSource(1L,null,segment,null),new TakeSource(null,1,segment,null),new TakeSource(null,null,segment,UUID.randomUUID()),new TakeSource(1L,1,null,null))) {
            refused("INVALID_SOURCE",()->take(me,bad,UUID.randomUUID(),1));
        }
        var version=detail.parts().get(0).questionVersionId();
        for(String hide:List.of("learning_question_version SET retired=TRUE WHERE id=?","learning_question_version SET retired=FALSE,approved=FALSE WHERE id=?","learning_question_version SET approved=TRUE,learner_visible=FALSE WHERE id=?")) {
            jdbc.update("UPDATE "+hide,version);refused("SHADOWING_NOT_FOUND",()->take(me,segment(segment),UUID.randomUUID(),1));refused("SHADOWING_NOT_FOUND",()->library.lesson(me.id(),b1));
        }
        jdbc.update("UPDATE learning_question_version SET learner_visible=TRUE WHERE id=?",version);jdbc.update("UPDATE learning_lesson SET published=FALSE WHERE id=?",b1);
        refused("SHADOWING_NOT_FOUND",()->take(me,segment(segment),UUID.randomUUID(),1));refused("SHADOWING_NOT_FOUND",()->listening.practise(me.id(),new PracticeRequest(segment,null,null,null)));
        assertThat(library.list(me.id(),null).lessons()).noneMatch(l->l.id().equals(b1));
    }
    @Test void recordingsStopAtTheLearnerCapAndAtTheSharedCap() throws Exception {
        List<Learner> learners=new ArrayList<>();for(int i=0;i<3;i++) { learners.add(learner()); }
        List<UUID> sentences=new ArrayList<>();for(var l:learners) { sentences.add(listening.create(l.id(),request("Hello.")).sentences().get(0).id()); }
        UUID replay=UUID.randomUUID();var first=take(learners.get(0),sentence(sentences.get(0)),replay,30);
        refused("SHADOWING_STORAGE_FULL",()->take(learners.get(0),sentence(sentences.get(0)),UUID.randomUUID(),30));
        assertThat(take(learners.get(0),sentence(sentences.get(0)),replay,30).id()).isEqualTo(first.id());
        take(learners.get(1),sentence(sentences.get(1)),UUID.randomUUID(),30);
        refused("SHADOWING_STORAGE_TOTAL",()->take(learners.get(2),sentence(sentences.get(2)),UUID.randomUUID(),30));
        recordings.delete(learners.get(0).id(),first.id());
        assertThat(take(learners.get(2),sentence(sentences.get(2)),UUID.randomUUID(),30).available()).isTrue();
    }
    @Test void learnersWhoSaveAtTheSameMomentStayUnderTheSharedCap() throws Exception {
        int many=6;var ready=new java.util.concurrent.CyclicBarrier(many);var pool=java.util.concurrent.Executors.newFixedThreadPool(many);
        try {
            List<java.util.concurrent.Future<Boolean>> results=new ArrayList<>();
            for(int i=0;i<many;i++) {
                var l=learner();var sentence=listening.create(l.id(),request("Hello.")).sentences().get(0).id();
                results.add(pool.submit(()->{
                    ready.await();
                    try { take(l,sentence(sentence),UUID.randomUUID(),30);return true; }
                    catch(ShadowingProblem full) { assertThat(full.code()).isEqualTo("SHADOWING_STORAGE_TOTAL");return false; }
                }));
            }
            int saved=0;for(var result:results) { if(result.get(30,java.util.concurrent.TimeUnit.SECONDS)) { saved++; } }
            assertThat(saved).isEqualTo(2);
        } finally { pool.shutdownNow(); }
        assertThat(jdbc.queryForObject("SELECT SUM(size_bytes) FROM shadowing_media WHERE payload IS NOT NULL AND account_id IS NOT NULL",Long.class)).isLessThanOrEqualTo(2*1048576L);
    }
}
