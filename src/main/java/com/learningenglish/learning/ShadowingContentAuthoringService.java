package com.learningenglish.learning;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.EnglishLevel;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Learning owns lesson/question publication; only trusted operator importers call this boundary. */
@Service
public class ShadowingContentAuthoringService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    public ShadowingContentAuthoringService(JdbcTemplate jdbc,ObjectMapper mapper) { this.jdbc=jdbc;this.mapper=mapper; }
    public void publish(UUID lessonId,UUID versionId,String title,String objective,EnglishLevel level,String topic,
            String topicTitle,String text) {
        if(!TransactionSynchronizationManager.isActualTransactionActive()) { throw new IllegalStateException("Authoring requires a transaction."); }
        try {
            var prompt=new QuestionDefinition.Prompt("Nghe, nhại mẫu và tự so sánh bản thu.",text,null,List.of(),List.of(),List.of(),List.of(),
                    "/api/shadowing/exercises/"+versionId+"/audio");
            var definition=new QuestionDefinition(QuestionType.SELF_RECORDING,prompt,null,null,null,null);
            new QuestionCodec(mapper).question(new QuestionVersion("shadowing:"+lessonId,1,com.learningenglish.account.StudyArea.PRONUNCIATION,
                    level,"shadowing:"+lessonId,title,true,mapper.writeValueAsString(definition)));
            jdbc.update("INSERT INTO learning_lesson(id,title,objective,example,topic_key,topic_title,area,english_level,published) VALUES (?,?,?,?,?,?,'PRONUNCIATION',?,TRUE)",
                    lessonId,title,objective,text,topic,topicTitle,level.name());
            jdbc.update("INSERT INTO learning_question_version(id,question_key,revision,area,english_level,knowledge_key,knowledge_title,approved,definition_json) VALUES (?,?,1,'PRONUNCIATION',?,?,?,TRUE,?)",
                    versionId,"shadowing:"+lessonId,level.name(),"shadowing:"+lessonId,title,mapper.writeValueAsString(definition));
            jdbc.update("INSERT INTO learning_lesson_question(lesson_id,position,question_version_id) VALUES (?,0,?)",lessonId,versionId);
        } catch(com.fasterxml.jackson.core.JsonProcessingException failure) { throw new IllegalArgumentException("Invalid shadowing definition."); }
    }
}
