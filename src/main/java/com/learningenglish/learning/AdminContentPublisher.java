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
        jdbc.update("INSERT INTO learning_lesson(id,title,objective,topic_key,topic_title,area,english_level,published,lesson_kind) VALUES (?,?,?,?,?,?,?,TRUE,?)",id,title,objective,topicKey,topicTitle,area.name(),level.name(),
                area==StudyArea.VOCABULARY?LessonKind.ofTopic(topicKey).name():null);
        for(int i=0;i<versions.size();i++) { jdbc.update("INSERT INTO learning_lesson_question(lesson_id,position,question_version_id) VALUES (?,?,?)",id,i,versions.get(i)); }
        versions.stream().sorted(Comparator.comparing(UUID::toString)).forEach(version->jdbc.update("UPDATE learning_question_version SET learner_visible=TRUE WHERE id=?",version));
        return id;
    }
    public record PackLesson(String key,String contentHash,String title,String objective,StudyArea area,EnglishLevel level,String topicKey,String topicTitle,
            int topicPosition,int lessonPosition,Integer estimatedMinutes,LearningDtos.Theory theory,
            LessonKind kind,String parentTopicKey,String parentTopicTitle,String topicGroupTitle) { }
    /** Creates or updates the lesson with this key. Past attempts keep their own pinned question versions. */
    public UUID packLesson(PackLesson lesson,List<UUID> versions) {
        transaction();
        var known=jdbc.query("SELECT id FROM learning_lesson WHERE lesson_key=? FOR UPDATE",(rs,n)->rs.getObject(1,UUID.class),lesson.key());
        UUID id=known.isEmpty()?UUID.nameUUIDFromBytes(("lesson:"+lesson.key()).getBytes(java.nio.charset.StandardCharsets.UTF_8)):known.get(0);
        if(known.isEmpty()) {
            jdbc.update("INSERT INTO learning_lesson(id,title,objective,topic_key,topic_title,area,english_level,published,lesson_key) VALUES (?,?,?,?,?,?,?,TRUE,?)",
                    id,lesson.title(),lesson.objective(),lesson.topicKey(),lesson.topicTitle(),lesson.area().name(),lesson.level().name(),lesson.key());
        }
        jdbc.update("UPDATE learning_lesson SET title=?,objective=?,topic_key=?,topic_title=?,area=?,english_level=?,published=TRUE,content_hash=?,theory_json=?,topic_position=?,lesson_position=?,estimated_minutes=?,lesson_kind=?,parent_topic_key=?,parent_topic_title=?,topic_group_title=? WHERE id=?",
                lesson.title(),lesson.objective(),lesson.topicKey(),lesson.topicTitle(),lesson.area().name(),lesson.level().name(),lesson.contentHash(),
                lesson.theory()==null?null:json(lesson.theory()),lesson.topicPosition(),lesson.lessonPosition(),lesson.estimatedMinutes(),
                lesson.kind()==null?null:lesson.kind().name(),lesson.parentTopicKey(),lesson.parentTopicTitle(),lesson.topicGroupTitle(),id);
        jdbc.update("UPDATE learning_question_version SET retired=TRUE WHERE id IN (SELECT question_version_id FROM learning_lesson_question WHERE lesson_id=?)",id);
        jdbc.update("DELETE FROM learning_lesson_question WHERE lesson_id=?",id);
        for(int i=0;i<versions.size();i++) {
            jdbc.update("INSERT INTO learning_lesson_question(lesson_id,position,question_version_id) VALUES (?,?,?)",id,i,versions.get(i));
            jdbc.update("UPDATE learning_question_version SET learner_visible=TRUE,retired=FALSE WHERE id=?",versions.get(i));
        }
        return id;
    }
    private String json(Object value) { try { return mapper.writeValueAsString(value); } catch(JsonProcessingException failure) { throw new IllegalArgumentException("Invalid content."); } }
    private void transaction() { if(!TransactionSynchronizationManager.isActualTransactionActive()) { throw new IllegalStateException("Publication requires a transaction."); } }
}
