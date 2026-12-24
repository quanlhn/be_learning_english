package com.learningenglish.learning;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import com.learningenglish.learning.LearningDtos.Answer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Public authoring boundary for trusted callers. The caller owns its transaction and authoring lock. */
@Service
public class LearningContentAuthoringService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final QuestionCodec codec;
    private final QuestionGrader grader;

    public LearningContentAuthoringService(JdbcTemplate jdbc, ObjectMapper mapper, QuestionCodec codec, QuestionGrader grader) {
        this.jdbc = jdbc; this.mapper = mapper.copy().disable(com.fasterxml.jackson.databind.SerializationFeature.INDENT_OUTPUT);
        this.codec = codec; this.grader = grader;
    }
    public record Question(UUID id, String key, EnglishLevel level, String knowledgeKey, String knowledgeTitle, QuestionDefinition definition) { }
    public record Lesson(UUID id, String title, String objective, String topicKey, String topicTitle, EnglishLevel level, List<Question> questions) {
        public Lesson { questions = List.copyOf(questions); }
    }

    public void createDraft(Lesson lesson) {
        transaction();
        require(!lesson.questions().isEmpty() && lesson.questions().size() <= 50
                && lesson.questions().stream().allMatch(q -> q.level() == lesson.level())
                && lesson.questions().stream().map(Question::id).distinct().count() == lesson.questions().size(), "Invalid authored lesson questions.");
        jdbc.update("INSERT INTO learning_lesson(id,title,objective,topic_key,topic_title,area,english_level,published,lesson_kind) VALUES (?,?,?,?,?,'VOCABULARY',?,FALSE,'WORD')",
                lesson.id(), lesson.title(), lesson.objective(), lesson.topicKey(), lesson.topicTitle(), lesson.level().name());
        for (int position = 0; position < lesson.questions().size(); position++) {
            Question question = lesson.questions().get(position);
            insertVersion(question, question.id(), false);
            jdbc.update("INSERT INTO learning_lesson_question(lesson_id,position,question_version_id) VALUES (?,?,?)", lesson.id(), position, question.id());
        }
    }

    public void publish(Lesson draft, Map<UUID, UUID> approvedIds) {
        transaction(); verifyDraft(draft);
        require(approvedIds.size() == draft.questions().size() && approvedIds.values().stream().distinct().count() == approvedIds.size(), "Invalid approved version mapping.");
        for (int position = 0; position < draft.questions().size(); position++) {
            Question question = draft.questions().get(position);
            UUID approved = approvedIds.get(question.id());
            require(approved != null && !approved.equals(question.id()), "Approved version must have a new UUID.");
            insertVersion(question, approved, true);
            require(jdbc.update("UPDATE learning_lesson_question SET question_version_id=? WHERE lesson_id=? AND position=? AND question_version_id=?",
                    approved, draft.id(), position, question.id()) == 1, "Lesson reference changed.");
        }
        require(jdbc.update("UPDATE learning_lesson SET published=TRUE WHERE id=? AND published=FALSE", draft.id()) == 1, "Lesson publication changed.");
    }

    public void verifyDraft(Lesson lesson) {
        transaction();
        require(jdbc.queryForObject("SELECT COUNT(*) FROM learning_lesson WHERE id=? AND title=? AND objective=? AND topic_key=? AND topic_title=? AND example IS NULL AND area='VOCABULARY' AND english_level=? AND published=FALSE",
                Integer.class, lesson.id(), lesson.title(), lesson.objective(), lesson.topicKey(), lesson.topicTitle(), lesson.level().name()) == 1, "Draft lesson metadata changed.");
        require(jdbc.queryForObject("SELECT COUNT(*) FROM learning_lesson_question WHERE lesson_id=?", Integer.class, lesson.id()) == lesson.questions().size(), "Draft lesson size changed.");
        for (int position = 0; position < lesson.questions().size(); position++) {
            Question question = lesson.questions().get(position);
            require(jdbc.queryForObject("SELECT COUNT(*) FROM learning_lesson_question lq JOIN learning_question_version q ON q.id=lq.question_version_id "
                    + "WHERE lq.lesson_id=? AND lq.position=? AND q.id=? AND q.approved=FALSE AND q.question_key=? AND q.area='VOCABULARY' "
                    + "AND q.english_level=? AND q.knowledge_key=? AND q.knowledge_title=? AND q.definition_json=?",
                    Integer.class, lesson.id(), position, question.id(), question.key(), question.level().name(), question.knowledgeKey(), question.knowledgeTitle(), json(question.definition())) == 1, "Draft question content changed.");
        }
    }

    private void insertVersion(Question question, UUID id, boolean approved) {
        String definition = json(question.definition());
        var checked = codec.question(new QuestionVersion(question.key(), 1, StudyArea.VOCABULARY, question.level(),
                question.knowledgeKey(), question.knowledgeTitle(), true, definition));
        require(checked.type() == QuestionType.SINGLE_CHOICE && checked.prompt().options().size() == 4 && checked.rules().correctOptionIds().size() == 1, "Unsupported generated definition.");
        for (var option : checked.prompt().options()) {
            boolean expected = checked.rules().correctOptionIds().contains(option.id());
            require(Boolean.valueOf(expected).equals(grader.grade(checked, new Answer(option.id(), null, null, null, null, null)).correct()), "Generated grading failed.");
        }
        Integer revision = jdbc.queryForObject("SELECT COALESCE(MAX(revision),0)+1 FROM learning_question_version WHERE question_key=?", Integer.class, question.key());
        jdbc.update("INSERT INTO learning_question_version(id,question_key,revision,area,english_level,knowledge_key,knowledge_title,approved,definition_json) VALUES (?,?,?,'VOCABULARY',?,?,?,?,?)",
                id, question.key(), revision, question.level().name(), question.knowledgeKey(), question.knowledgeTitle(), approved, definition);
    }
    private String json(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (JsonProcessingException invalid) { throw new IllegalStateException("Cannot encode authored content."); }
    }
    private void transaction() {
        if (!TransactionSynchronizationManager.isActualTransactionActive() || TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            throw new IllegalStateException("Content authoring requires an existing write transaction.");
        }
    }
    private static void require(boolean condition, String message) { if (!condition) { throw new IllegalArgumentException(message); } }
}
