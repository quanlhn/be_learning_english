package com.learningenglish.learning;

import java.util.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Public Learning-owned publication boundary. Approved versions are append-only. */
@Service
public class AdminContentPublisher {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final QuestionCodec codec;
    public AdminContentPublisher(JdbcTemplate jdbc,ObjectMapper mapper,QuestionCodec codec) { this.jdbc=jdbc;this.mapper=mapper;this.codec=codec; }
    public void question(UUID id,String key,StudyArea area,EnglishLevel level,String knowledgeKey,String knowledgeTitle,QuestionDefinition definition) {
        transaction();
        if(definition.type()==QuestionType.SINGLE_CHOICE || definition.type()==QuestionType.READING_EVIDENCE) {
            var p=definition.prompt();var options=new ArrayList<>(p.options());Collections.shuffle(options,new Random(id.getLeastSignificantBits()));
            definition=new QuestionDefinition(definition.type(),new QuestionDefinition.Prompt(p.instruction(),p.text(),p.context(),options,p.tiles(),p.sentences(),p.errorSegments(),p.audioUrl()),definition.rules(),definition.explanation(),definition.example(),definition.transcript(),definition.hint());
        }
        String json=json(definition);codec.question(new QuestionVersion(key,1,area,level,knowledgeKey,knowledgeTitle,true,json));
        int revision=jdbc.queryForObject("SELECT COALESCE(MAX(revision),0)+1 FROM learning_question_version WHERE question_key=?",Integer.class,key);
        jdbc.update("INSERT INTO learning_question_version(id,question_key,revision,area,english_level,knowledge_key,knowledge_title,approved,definition_json,learner_visible) VALUES (?,?,?,?,?,?,?,TRUE,?,FALSE)",id,key,revision,area.name(),level.name(),knowledgeKey,knowledgeTitle,json);
    }
    public UUID lesson(String title,String objective,StudyArea area,EnglishLevel level,String topicKey,String topicTitle,List<UUID> versions) {
        transaction();UUID id=UUID.randomUUID();
        for(UUID version:versions) {
            if(jdbc.queryForObject("SELECT COUNT(*) FROM learning_question_version WHERE id=? AND area=? AND english_level=? AND approved=TRUE",Integer.class,version,area.name(),level.name())!=1) { throw LearningProblem.invalid("questionIds","Choose approved questions of the lesson skill and level."); }
        }
        jdbc.update("INSERT INTO learning_lesson(id,title,objective,topic_key,topic_title,area,english_level,published) VALUES (?,?,?,?,?,?,?,TRUE)",id,title,objective,topicKey,topicTitle,area.name(),level.name());
        for(int i=0;i<versions.size();i++) { jdbc.update("INSERT INTO learning_lesson_question(lesson_id,position,question_version_id) VALUES (?,?,?)",id,i,versions.get(i)); }
        versions.stream().sorted(Comparator.comparing(UUID::toString)).forEach(version->jdbc.update("UPDATE learning_question_version SET learner_visible=TRUE WHERE id=?",version));
        return id;
    }
    private String json(Object value) { try { return mapper.writeValueAsString(value); } catch(JsonProcessingException failure) { throw new IllegalArgumentException("Invalid content."); } }
    private void transaction() { if(!TransactionSynchronizationManager.isActualTransactionActive()) { throw new IllegalStateException("Publication requires a transaction."); } }
}
