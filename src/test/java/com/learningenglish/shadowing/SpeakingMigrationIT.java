package com.learningenglish.shadowing;

import java.util.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.assertj.core.api.Assertions.*;

/** V19 relaxes shadowing_take, so recordings made before it must survive. Uses PostgreSQL when TEST_DB_URL points to it, in a schema of its own. */
class SpeakingMigrationIT {
    static final String SCHEMA="upgrade_v19_"+UUID.randomUUID().toString().substring(0,8);
    static DriverManagerDataSource database() {
        String url=System.getenv("TEST_DB_URL");
        if(url==null || !url.startsWith("jdbc:postgresql:")) { return new DriverManagerDataSource("jdbc:h2:mem:"+SCHEMA+";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS \""+SCHEMA+"\"\\;SET SCHEMA \""+SCHEMA+"\"","sa",""); }
        return new DriverManagerDataSource(url+(url.contains("?")?"&":"?")+"currentSchema="+SCHEMA,System.getenv("TEST_DB_USERNAME"),System.getenv("TEST_DB_PASSWORD"));
    }
    static Flyway flyway(DriverManagerDataSource ds,String target) { return Flyway.configure().dataSource(ds).schemas(SCHEMA).locations("classpath:db/migration").target(target).load(); }

    @Test void keepsRecordingsAndRejectsMixedSourcesAndHalfDictationResults() {
        var ds=database();var jdbc=new JdbcTemplate(ds);flyway(ds,"18").migrate();
        UUID owner=UUID.randomUUID(),other=UUID.randomUUID(),lesson=UUID.randomUUID(),question=UUID.randomUUID(),segment=UUID.randomUUID(),old=UUID.randomUUID();
        for(UUID id:List.of(owner,other)) { jdbc.update("INSERT INTO learner_account(id,email,password_hash,created_at,version) VALUES (?,?,'test-only-hash',CURRENT_TIMESTAMP,0)",id,id+"@example.com"); }
        jdbc.update("INSERT INTO learning_lesson(id,title,objective,topic_key,topic_title,area,english_level,published) VALUES (?,'Lesson','Objective','topic','Topic','PRONUNCIATION','B1',TRUE)",lesson);
        jdbc.update("INSERT INTO learning_question_version(id,question_key,revision,area,english_level,knowledge_key,knowledge_title,approved,definition_json) VALUES (?,'q',1,'PRONUNCIATION','B1','k','K',TRUE,'{}')",question);
        jdbc.update("INSERT INTO learning_attempt(id,account_id,lesson_id,start_request_id,lesson_title,area,english_level,started_at,answered_count,status) VALUES (7,?,?,?,'Lesson','PRONUNCIATION','B1',CURRENT_TIMESTAMP,0,'IN_PROGRESS')",owner,lesson,UUID.randomUUID());
        UUID model=media(jdbc,null);
        jdbc.update("INSERT INTO shadowing_exercise_version(question_version_id,media_id,locale,reference_text,content_hash,source_credit,created_at) VALUES (?,?,'en-US','Hello','h','Test',CURRENT_TIMESTAMP)",question,model);
        jdbc.update("INSERT INTO shadowing_segment(id,question_version_id,position,start_ms,end_ms,reference_text) VALUES (?,?,1,0,1000,'Hello')",segment,question);
        jdbc.update("INSERT INTO shadowing_take(id,account_id,request_id,attempt_id,question_position,question_version_id,segment_id,media_id,mode,playback_rate,reference_text,locale,created_at) VALUES (?,?,?,7,1,?,?,?,'SHADOWING',1,'Hello','en-US',CURRENT_TIMESTAMP)",
                old,owner,UUID.randomUUID(),question,segment,media(jdbc,owner));

        var upgraded=flyway(ds,"latest");upgraded.migrate();assertThat(upgraded.validateWithResult().validationSuccessful).isTrue();
        assertThat(jdbc.queryForMap("SELECT attempt_id,question_position,segment_id,listening_sentence_id FROM shadowing_take WHERE id=?",old))
                .containsEntry("attempt_id",7L).containsEntry("question_position",1).containsEntry("segment_id",segment).containsEntry("listening_sentence_id",null);

        UUID set=UUID.randomUUID(),sentence=UUID.randomUUID();
        jdbc.update("INSERT INTO listening_set(id,account_id,request_id,title,locale,playback_rate,created_at) VALUES (?,?,?,'Set','en-GB',0.90,CURRENT_TIMESTAMP)",set,owner,UUID.randomUUID());
        jdbc.update("INSERT INTO listening_sentence(id,set_id,account_id,position,sentence_text) VALUES (?,?,?,1,'Hello.')",sentence,set,owner);
        take(jdbc,owner,null,null,question,segment,null);take(jdbc,owner,null,null,null,null,sentence);take(jdbc,owner,7L,1,question,segment,null);
        rejected(()->take(jdbc,owner,null,null,null,null,null));rejected(()->take(jdbc,owner,null,null,question,segment,sentence));
        rejected(()->take(jdbc,owner,7L,null,question,segment,null));rejected(()->take(jdbc,owner,null,1,question,segment,null));
        rejected(()->take(jdbc,owner,null,null,null,segment,null));rejected(()->take(jdbc,owner,7L,1,null,null,sentence));
        rejected(()->take(jdbc,other,null,null,null,null,sentence));

        String practice="INSERT INTO sentence_practice(id,account_id,segment_id,listening_sentence_id,dictation_correct,dictation_total,dictation_at,updated_at) VALUES (?,?,?,?,?,?,CASE WHEN ? THEN CURRENT_TIMESTAMP END,CURRENT_TIMESTAMP)";
        rejected(()->jdbc.update(practice,UUID.randomUUID(),owner,segment,null,null,5,true));
        rejected(()->jdbc.update(practice,UUID.randomUUID(),owner,segment,null,3,5,false));
        rejected(()->jdbc.update(practice,UUID.randomUUID(),owner,segment,null,6,5,true));
        rejected(()->jdbc.update(practice,UUID.randomUUID(),owner,segment,sentence,null,null,false));
        rejected(()->jdbc.update(practice,UUID.randomUUID(),other,null,sentence,null,null,false));
        jdbc.update(practice,UUID.randomUUID(),owner,segment,null,null,null,false);jdbc.update(practice,UUID.randomUUID(),owner,null,sentence,4,5,true);
        rejected(()->jdbc.update(practice,UUID.randomUUID(),owner,segment,null,null,null,false));
        rejected(()->jdbc.update("INSERT INTO speech_consent(account_id,purpose,provider,notice_version,agreed_at) VALUES (?,'OTHER','AZURE',1,CURRENT_TIMESTAMP)",owner));
    }
    private static UUID media(JdbcTemplate jdbc,UUID owner) {
        UUID id=UUID.randomUUID();jdbc.update("INSERT INTO shadowing_media(id,account_id,content_type,size_bytes,duration_ms,sha256,created_at) VALUES (?,?,'audio/wav',1,1,'x',CURRENT_TIMESTAMP)",id,owner);return id;
    }
    private static void take(JdbcTemplate jdbc,UUID owner,Long attempt,Integer position,UUID question,UUID segment,UUID sentence) {
        jdbc.update("INSERT INTO shadowing_take(id,account_id,request_id,attempt_id,question_position,question_version_id,segment_id,listening_sentence_id,media_id,mode,playback_rate,reference_text,locale,created_at) VALUES (?,?,?,?,?,?,?,?,?,'SHADOWING',1,'Hello','en-US',CURRENT_TIMESTAMP)",
                UUID.randomUUID(),owner,UUID.randomUUID(),attempt,position,question,segment,sentence,media(jdbc,owner));
    }
    private static void rejected(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) { assertThatThrownBy(call).isInstanceOf(DataIntegrityViolationException.class); }
}
