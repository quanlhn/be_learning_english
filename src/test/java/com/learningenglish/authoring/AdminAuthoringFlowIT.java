package com.learningenglish.authoring;

import java.nio.*;
import java.util.*;
import java.util.concurrent.*;
import com.fasterxml.jackson.databind.*;
import com.learningenglish.account.*;
import com.learningenglish.authoring.AuthoringDtos.*;
import com.learningenglish.learning.*;
import com.learningenglish.learning.QuestionDefinition.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"app.auth.admin-bootstrap-secret=","app.shadowing.worker-enabled=false","app.telegram.worker-enabled=false","app.matches.scheduling-enabled=false"})
@AutoConfigureMockMvc @ActiveProfiles("test")
class AdminAuthoringFlowIT {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired AccountService accounts;
    @Autowired AuthoringService service;
    @Autowired QuestionTemplates templates;
    @Autowired LearningService learning;
    @Autowired QuestionBank bank;
    @Autowired JdbcTemplate jdbc;
    record User(UUID id,String token) { }
    User user(boolean admin) throws Exception {
        String email=UUID.randomUUID()+"@example.com",password="test-admin-password";
        var profile=admin?accounts.registerAdmin(new RegistrationRequest(email,password)):accounts.register(new RegistrationRequest(email,password));
        accounts.replaceLearningPreferences(profile.id(),new LearningPreferencesRequest(EnglishLevel.B1,Map.of()));
        var response=mvc.perform(post("/api/auth/login").contentType("application/json").content(mapper.writeValueAsString(Map.of("email",email,"password",password)))).andExpect(status().isOk()).andReturn();
        return new User(profile.id(),mapper.readTree(response.getResponse().getContentAsByteArray()).path("accessToken").asText());
    }
    static byte[] wav() {
        var b=ByteBuffer.allocate(32044).order(ByteOrder.LITTLE_ENDIAN);b.put("RIFF".getBytes(java.nio.charset.StandardCharsets.US_ASCII)).putInt(32036).put("WAVEfmt ".getBytes(java.nio.charset.StandardCharsets.US_ASCII)).putInt(16).putShort((short)1).putShort((short)1).putInt(16000).putInt(32000).putShort((short)2).putShort((short)16).put("data".getBytes(java.nio.charset.StandardCharsets.US_ASCII)).putInt(32000);
        while(b.remaining()>0) { b.putShort((short)8000); }return b.array();
    }
    QuestionInput input(Template template,UUID media) {
        var type=template.type();List<Part> options=List.of(),tiles=List.of(),sentences=List.of(),errors=List.of();
        List<String> accepted=List.of(),correct=List.of(),evidence=List.of();List<List<String>> orders=List.of();String error=null;
        if(type==QuestionType.SINGLE_CHOICE || type==QuestionType.READING_EVIDENCE) { options=List.of(new Part("a","Cat"),new Part("b","Dog"));correct=List.of("a"); }
        if(type==QuestionType.TEXT_INPUT || type==QuestionType.WORD_ASSEMBLY) { accepted=List.of("cat"); }
        if(type==QuestionType.WORD_ASSEMBLY) { tiles=List.of(new Part("t1","c"),new Part("t2","a"),new Part("t3","t")); }
        if(type==QuestionType.SENTENCE_ORDER) { tiles=List.of(new Part("t1","She"),new Part("t2","left."));orders=List.of(List.of("t1","t2"));accepted=List.of("She left."); }
        if(type==QuestionType.ERROR_CORRECTION) { errors=List.of(new Part("e1","She"),new Part("e2","go"),new Part("e3","home."));error="e2";accepted=List.of("goes"); }
        if(type==QuestionType.READING_EVIDENCE) { sentences=List.of(new Part("s1","A cat sleeps."),new Part("s2","It is quiet."));evidence=List.of("s1"); }
        boolean audio=template.area()==StudyArea.LISTENING || template.area()==StudyArea.PRONUNCIATION;
        var prompt=new Prompt(template.instruction(),"Choose a cat.",template.area()==StudyArea.READING?"A cat sleeps. It is quiet.":null,options,tiles,sentences,errors,audio?"/api/learning/media/"+media:null);
        var rules=type==QuestionType.SELF_RECORDING?null:new Rules(accepted,correct,orders,evidence,error,false,true);
        return new QuestionInput(template.area(),EnglishLevel.B1,template.key(),"Admin question "+template.key(),"admin-test:"+UUID.randomUUID(),"A cat",new QuestionDefinition(type,prompt,rules,"A cat is correct.","Example.",template.area()==StudyArea.LISTENING?"PRIVATE spoken transcript.":null),audio?media:null,"en-US",type==QuestionType.SELF_RECORDING?List.of(new Segment(0,1000,"Choose a cat.",null)):List.of(),null);
    }
    Draft approved(User admin,QuestionInput input) { var draft=service.create(admin.id(),input);var pending=service.submit(admin.id(),draft.id(),new Review(draft.version(),null));return service.approve(admin.id(),draft.id(),new Review(pending.version(),"Reviewed")); }
    @Test void onlyAdminsCanUseEveryAdminRouteAndRegistrationCannotEscalateRoles() throws Exception {
        var learner=user(false);var admin=user(true);
        for(String path:List.of("/api/admin/question-templates","/api/admin/questions","/api/admin/vocabulary","/api/admin/lessons")) {
            mvc.perform(get(path).header("Authorization","Bearer "+learner.token())).andExpect(status().isForbidden());
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/admin/accounts").header("Authorization","Bearer "+learner.token()).contentType("application/json").content("{}" )).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/register").contentType("application/json").content(mapper.writeValueAsString(Map.of("email",UUID.randomUUID()+"@example.com","password","test-password-123","roles",List.of("ADMIN")))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.account.roles[0]").value("LEARNER"));
        mvc.perform(get("/api/admin/question-templates").header("Authorization","Bearer "+admin.token())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(17));
        jdbc.update("DELETE FROM account_role WHERE account_id=? AND role='ADMIN'",admin.id());
        mvc.perform(get("/api/admin/questions").header("Authorization","Bearer "+admin.token())).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/admin/bootstrap").header("X-Admin-Bootstrap-Secret","some-secret").contentType("application/json").content(mapper.writeValueAsString(Map.of("email",UUID.randomUUID()+"@example.com","password","test-password-123")))).andExpect(status().isForbidden());
    }
    @Test void administratorCreationPersistsRolesAndIssuesUsableAdminJwt() throws Exception {
        var admin=user(true);String email=UUID.randomUUID()+"@example.com";
        mvc.perform(post("/api/admin/accounts").header("Authorization","Bearer "+admin.token()).contentType("application/json").content(mapper.writeValueAsString(Map.of("email",email,"password","another-password-123"))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.roles").value(org.hamcrest.Matchers.hasItem("ADMIN"))).andExpect(jsonPath("$.password").doesNotExist());
        var login=mvc.perform(post("/api/auth/login").contentType("application/json").content(mapper.writeValueAsString(Map.of("email",email,"password","another-password-123")))).andExpect(status().isOk()).andReturn();
        String token=mapper.readTree(login.getResponse().getContentAsByteArray()).path("accessToken").asText();
        assertThat(mapper.readTree(Base64.getUrlDecoder().decode(token.split("\\.")[1])).path("roles").toString()).isEqualTo("[\"ADMIN\",\"LEARNER\"]");
        mvc.perform(get("/api/admin/questions").header("Authorization","Bearer "+token)).andExpect(status().isOk());
    }
    @Test void everySkillTemplateCanBeReviewedPublishedAndPlayedWithoutExposingTheAnswerKey() throws Exception {
        var admin=user(true);var learner=user(false);var audio=service.upload(admin.id(),"Test-only audio","Test fixture",wav());
        for(var template:templates.all()) {
            var question=approved(admin,input(template,audio.id()));
            assertThatThrownBy(()->bank.get(question.publishedVersionId())).isInstanceOf(LearningProblem.class);
            var saved=service.saveLesson(admin.id(),null,new SaveLesson(0,new LessonInput("Lesson "+template.key(),"Test objective",template.area(),EnglishLevel.B1,"admin-test","Admin test",List.of(question.id()))));
            var published=service.publishLesson(admin.id(),saved.id(),new Review(saved.version(),null));
            var attempt=learning.start(learner.id(),published.publishedLessonId(),UUID.randomUUID());
            mvc.perform(get("/api/learning/attempts/{id}/questions/1",attempt.id()).header("Authorization","Bearer "+learner.token()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.rules").doesNotExist()).andExpect(jsonPath("$.transcript").doesNotExist())
                    .andExpect(jsonPath("$.type").value(template.type().name()));
            assertThat(attempt.currentQuestion().questionVersionId()).isEqualTo(question.publishedVersionId());
            assertThat(bank.get(question.publishedVersionId()).id()).isEqualTo(question.publishedVersionId());
        }
        mvc.perform(get("/api/learning/media/{id}",audio.id()).header("Authorization","Bearer "+learner.token())).andExpect(status().isOk()).andExpect(content().bytes(wav()));
    }
    @Test void approvalNeverRewritesOldVersionsAndRejectEditUsesOptimisticConcurrency() throws Exception {
        var a=user(true);var b=user(true);var original=approved(a,input(templates.find("GRAMMAR_CHOICE"),null));
        String old=jdbc.queryForObject("SELECT definition_json FROM learning_question_version WHERE id=?",String.class,original.publishedVersionId());
        assertThatThrownBy(()->service.update(a.id(),original.id(),new SaveQuestion(original.version(),original.content()))).isInstanceOf(LearningProblem.class);
        var revision=service.copy(a.id(),original.id(),true);var pending=service.submit(a.id(),revision.id(),new Review(revision.version(),null));
        var rejected=service.reject(b.id(),revision.id(),new Review(pending.version(),"Explain the distractor."));
        var updated=service.update(a.id(),revision.id(),new SaveQuestion(rejected.version(),revision.content()));
        assertThatThrownBy(()->service.update(b.id(),revision.id(),new SaveQuestion(rejected.version(),revision.content()))).isInstanceOf(LearningProblem.class);
        var resubmitted=service.submit(a.id(),updated.id(),new Review(updated.version(),null));var approved=service.approve(b.id(),updated.id(),new Review(resubmitted.version(),"Checked"));
        assertThat(approved.publishedVersionId()).isNotEqualTo(original.publishedVersionId());
        assertThat(jdbc.queryForObject("SELECT definition_json FROM learning_question_version WHERE id=?",String.class,original.publishedVersionId())).isEqualTo(old);
        assertThat(jdbc.queryForObject("SELECT MAX(revision) FROM learning_question_version WHERE question_key=?",Integer.class,original.questionKey())).isEqualTo(2);
        assertThat(service.events(a.id(),updated.id()).stream().map(Event::action)).contains("REJECTED","EDITED","APPROVED");
    }
    @Test void concurrentReviewIsIdempotentAndLessonRejectsUnapprovedOrMixedQuestions() throws Exception {
        var a=user(true);var b=user(true);var draft=service.create(a.id(),input(templates.find("VOCAB_EN_VI"),null));
        assertThatThrownBy(()->service.saveLesson(a.id(),null,new SaveLesson(0,new LessonInput("Bad","Bad",StudyArea.VOCABULARY,EnglishLevel.B1,"test","Test",List.of(draft.id()))))).isInstanceOf(LearningProblem.class);
        var pending=service.submit(a.id(),draft.id(),new Review(0,null));var pool=Executors.newFixedThreadPool(2);
        try {
            var one=pool.submit(()->service.approve(a.id(),draft.id(),new Review(pending.version(),null)));
            var two=pool.submit(()->service.approve(b.id(),draft.id(),new Review(pending.version(),null)));
            assertThat(one.get(10,TimeUnit.SECONDS).publishedVersionId()).isEqualTo(two.get(10,TimeUnit.SECONDS).publishedVersionId());
        } finally { pool.shutdownNow(); }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM learning_question_version WHERE question_key=?",Integer.class,draft.questionKey())).isEqualTo(1);
        assertThatThrownBy(()->service.saveLesson(a.id(),null,new SaveLesson(0,new LessonInput("Bad","Bad",StudyArea.READING,EnglishLevel.B1,"test","Test",List.of(draft.id()))))).isInstanceOf(LearningProblem.class);
    }
    @Test void bulkReviewReportsEveryItemAndNeverStopsAtABadOne() throws Exception {
        var admin=user(true);var learner=user(false);
        var first=service.create(admin.id(),input(templates.find("GRAMMAR_CHOICE"),null));var second=service.create(admin.id(),input(templates.find("GRAMMAR_CHOICE"),null));
        var done=approved(admin,input(templates.find("GRAMMAR_CHOICE"),null));
        var waiting=service.create(admin.id(),input(templates.find("GRAMMAR_CHOICE"),null));var pending=service.submit(admin.id(),waiting.id(),new Review(waiting.version(),null));
        service.reject(admin.id(),waiting.id(),new Review(pending.version(),"Rewrite it."));
        UUID missing=UUID.randomUUID();String body=mapper.writeValueAsString(Map.of("ids",List.of(first.id(),missing,done.id(),waiting.id(),second.id())));
        mvc.perform(post("/api/admin/questions/bulk-approve").header("Authorization","Bearer "+learner.token()).contentType("application/json").content(body)).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/questions/bulk-approve").header("Authorization","Bearer "+admin.token()).contentType("application/json").content(body)).andExpect(status().isOk())
                .andExpect(jsonPath("$.succeeded").value(2)).andExpect(jsonPath("$.failed").value(3)).andExpect(jsonPath("$.items[1].code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.items[2].code").value("ALREADY_APPROVED")).andExpect(jsonPath("$.items[3].code").value("NEEDS_CHANGES"));
        assertThat(service.question(admin.id(),second.id()).status()).isEqualTo(Status.APPROVED);
        var lesson=service.saveLesson(admin.id(),null,new SaveLesson(0,new LessonInput("Bulk lesson","Objective",StudyArea.GRAMMAR,EnglishLevel.B1,"bulk","Bulk",List.of(first.id(),second.id()))));
        String drafts=mvc.perform(get("/api/admin/lessons/ids").param("status","DRAFT").header("Authorization","Bearer "+admin.token())).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(drafts).contains(lesson.id().toString());
        mvc.perform(post("/api/admin/lessons/bulk-publish").header("Authorization","Bearer "+admin.token()).contentType("application/json").content(mapper.writeValueAsString(Map.of("ids",List.of(lesson.id())))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.succeeded").value(1));
        assertThat(service.lesson(admin.id(),lesson.id()).status()).isEqualTo("PUBLISHED");
        mvc.perform(post("/api/admin/questions/bulk-approve").header("Authorization","Bearer "+admin.token()).contentType("application/json").content("{\"ids\":[]}")).andExpect(status().isBadRequest());
    }
    @Test void unpublishedAudioAndRejectedDraftsStayPrivate() throws Exception {
        var admin=user(true);var learner=user(false);var media=service.upload(admin.id(),"Not published","Test source",wav());
        mvc.perform(get("/api/learning/media/{id}",media.id()).header("Authorization","Bearer "+learner.token())).andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/media/{id}/audio",media.id()).header("Authorization","Bearer "+learner.token())).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/media/{id}/audio",media.id()).header("Authorization","Bearer "+admin.token())).andExpect(status().isOk()).andExpect(content().bytes(wav()));
        var good=input(templates.find("VOCAB_ASSEMBLY"),null);var definition=good.definition();
        var impossible=new QuestionDefinition(definition.type(),definition.prompt(),new Rules(List.of("zzz"),List.of(),List.of(),List.of(),null,false,true),definition.explanation(),null,null);
        var bad=new QuestionInput(good.area(),good.level(),good.templateKey(),good.title(),good.knowledgeKey(),good.knowledgeTitle(),impossible,null,"en-US",List.of(),null);
        var incomplete=service.create(admin.id(),bad);
        assertThatThrownBy(()->service.submit(admin.id(),incomplete.id(),new Review(incomplete.version(),null))).isInstanceOf(LearningProblem.class);
        mvc.perform(multipart("/api/admin/media").file(new org.springframework.mock.web.MockMultipartFile("audio","fake.wav","audio/wav",new byte[20])).param("title","Invalid").param("sourceCredit","Test")
                .header("Authorization","Bearer "+admin.token())).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_AUDIO"));
    }
    @Test void vocabularySearchSupportsEnglishVietnameseAndLiteralWildcards() throws Exception {
        var admin=user(true);String marker="admin-"+UUID.randomUUID();UUID target=null;
        for(int i=0;i<4;i++) {
            UUID entry=UUID.randomUUID(),sense=UUID.randomUUID();String term=marker+(i==0?"%literal":"-"+i);
            jdbc.update("INSERT INTO vocabulary_entry(id,language_code,headword,normalized_headword,lookup_text,content_hash) VALUES (?,'en',?,?,?,?)",entry,term,term,term,UUID.randomUUID().toString());
            jdbc.update("INSERT INTO vocabulary_sense(id,entry_id,part_of_speech,meaning_vi,content_hash) VALUES (?,?,'noun',?,?)",sense,entry,"nghĩa thử "+marker+" "+i,UUID.randomUUID().toString());
            if(i==0) { target=sense; }
        }
        mvc.perform(get("/api/admin/vocabulary").param("q",marker).header("Authorization","Bearer "+admin.token())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(4));
        mvc.perform(get("/api/admin/vocabulary").param("q","%literal").header("Authorization","Bearer "+admin.token())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/admin/vocabulary").param("q","nghĩa thử "+marker).header("Authorization","Bearer "+admin.token())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(4));
        mvc.perform(get("/api/admin/vocabulary/{id}/alternatives",target).header("Authorization","Bearer "+admin.token())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(3)));
    }
}
