package com.learningenglish.vocabulary;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.learning.LearningContentAuthoringService;
import com.learningenglish.vocabulary.VocabularyLessonGenerator.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import static com.learningenglish.vocabulary.VocabularyLessonGenerator.VERSION;

/** Operator boundary: draft creation and explicit, hash-reviewed publication, never a learner API. */
@Service
public class VocabularyLessonGenerationService {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate write;
    private final TransactionTemplate read;
    private final ObjectMapper mapper;
    private final VocabularyLessonGenerator generator;
    private final LearningContentAuthoringService authoring;

    public VocabularyLessonGenerationService(JdbcTemplate jdbc, PlatformTransactionManager transactions,
            ObjectMapper mapper, VocabularyLessonGenerator generator, LearningContentAuthoringService authoring) {
        this.jdbc = jdbc; this.mapper = mapper.copy().disable(SerializationFeature.INDENT_OUTPUT);
        this.generator = generator; this.authoring = authoring;
        write = new TransactionTemplate(transactions);
        read = new TransactionTemplate(transactions);
        read.setReadOnly(true);
        read.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    }

    public record Topic(UUID id, String title, String level, int contexts) { }
    public record Preview(String contentHash, Plan plan) { }
    public record QuestionLink(UUID contextId, UUID draftVersionId, UUID publishedVersionId) { }
    public record LessonLink(UUID lessonId, String title, List<QuestionLink> questions) {
        public LessonLink { questions = List.copyOf(questions); }
    }
    public record Generation(UUID requestId, String status, String contentHash, Plan plan, List<LessonLink> lessons) {
        public Generation { lessons = List.copyOf(lessons); }
    }
    private record StoredRun(String specification, String plan, String hash, String status) { }

    public List<Topic> topics(EnglishLevel level) {
        Objects.requireNonNull(level, "level");
        return read.execute(status -> jdbc.query("SELECT t.id,t.title,c.english_level,COUNT(*) AS contexts "
                + "FROM vocabulary_topic t JOIN vocabulary_sense_context c ON c.topic_id=t.id "
                + "WHERE c.english_level=? GROUP BY t.id,t.title,c.english_level ORDER BY t.title,t.id",
                (rs, row) -> new Topic(rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("english_level"), rs.getInt("contexts")), level.name()));
    }

    public Preview preview(Specification specification) {
        Objects.requireNonNull(specification, "specification");
        return read.execute(status -> previewInside(specification));
    }

    public Generation generate(UUID requestId, Specification specification) {
        Objects.requireNonNull(requestId, "requestId"); Objects.requireNonNull(specification, "specification");
        return write.execute(status -> {
            lock();
            StoredRun previous = find(requestId);
            if (previous != null) {
                require(previous.specification().equals(json(specification)), "Request UUID was already used with different parameters.");
                return response(requestId, previous);
            }
            Preview preview = previewInside(specification);
            Plan plan = preview.plan();
            require(plan.questionCount() > 0, "No eligible questions; inspect preview skip reasons or choose another topic.");
            jdbc.update("INSERT INTO vocabulary_generation_run(id,specification_json,generator_version,plan_json,content_hash,status,created_at) VALUES (?,?,?,?,?,'DRAFT',?)",
                    requestId, json(specification), VERSION, json(plan), preview.contentHash(), Timestamp.from(Instant.now()));
            for (int number = 0; number < plan.lessons().size(); number++) {
                DraftLesson lesson = plan.lessons().get(number);
                UUID lessonId = lessonId(requestId, number);
                authoring.createDraft(authored(requestId, number, plan));
                jdbc.update("INSERT INTO vocabulary_generated_lesson(generation_id,lesson_id,lesson_number) VALUES (?,?,?)", requestId, lessonId, number);
                for (int position = 0; position < lesson.questions().size(); position++) {
                    DraftQuestion question = lesson.questions().get(position);
                    UUID draft = questionId(requestId, question, false);
                    jdbc.update("INSERT INTO vocabulary_question_origin(generation_id,lesson_id,position,context_id,draft_question_version_id) VALUES (?,?,?,?,?)",
                            requestId, lessonId, position, question.target().contextId(), draft);
                }
            }
            return response(requestId, find(requestId));
        });
    }

    public Generation show(UUID requestId) {
        Objects.requireNonNull(requestId, "requestId");
        return read.execute(status -> response(requestId, find(requestId)));
    }

    public Generation publish(UUID requestId, String reviewedHash) {
        Objects.requireNonNull(requestId, "requestId");
        require(reviewedHash != null && reviewedHash.matches("[a-f0-9]{64}"), "Supply the exact contentHash after reviewing the generation report.");
        return write.execute(status -> {
            lock();
            StoredRun run = find(requestId);
            Generation current = response(requestId, run);
            require(current.contentHash().equals(reviewedHash), "Reviewed hash does not match this generation.");
            if (run.status().equals("PUBLISHED")) { return current; }
            verifyDraftGraph(requestId, current.plan());
            for (int number = 0; number < current.plan().lessons().size(); number++) {
                DraftLesson lesson = current.plan().lessons().get(number);
                UUID lessonId = lessonId(requestId, number);
                var approvedIds = new HashMap<UUID, UUID>();
                for (DraftQuestion question : lesson.questions()) {
                    approvedIds.put(questionId(requestId, question, false), questionId(requestId, question, true));
                }
                authoring.publish(authored(requestId, number, current.plan()), approvedIds);
                for (int position = 0; position < lesson.questions().size(); position++) {
                    DraftQuestion question = lesson.questions().get(position);
                    UUID approved = questionId(requestId, question, true);
                    require(jdbc.update("UPDATE vocabulary_question_origin SET published_question_version_id=? WHERE generation_id=? AND lesson_id=? AND position=? AND published_question_version_id IS NULL",
                            approved, requestId, lessonId, position) == 1, "Question origin changed.");
                }
            }
            jdbc.update("UPDATE vocabulary_generation_run SET status='PUBLISHED',published_at=?,reviewed_hash=? WHERE id=?",
                    Timestamp.from(Instant.now()), reviewedHash, requestId);
            return response(requestId, find(requestId));
        });
    }

    private Preview previewInside(Specification specification) {
        Plan plan = generator.plan(specification, vocabulary());
        return new Preview(hash(json(plan)), plan);
    }

    private List<Word> vocabulary() {
        record Reference(UUID context, Source source) { }
        var provenance = new HashMap<UUID, List<Source>>();
        var references = jdbc.query("SELECT r.context_id,b.file_name,b.file_sha256,b.importer_version,r.record_number,s.license_code,r.normalization_notes_json "
                + "FROM vocabulary_import_record r JOIN vocabulary_import_batch b ON b.id=r.batch_id "
                + "JOIN vocabulary_source s ON s.id=b.source_id WHERE r.status='IMPORTED' ORDER BY b.file_name,b.file_sha256,b.importer_version,r.record_number",
                (rs, row) -> new Reference(rs.getObject("context_id", UUID.class), new Source(rs.getString("file_name"),
                        rs.getString("file_sha256"), rs.getString("importer_version"), rs.getInt("record_number"), rs.getString("license_code"), notes(rs.getString("normalization_notes_json")))));
        for (var reference : references) { provenance.computeIfAbsent(reference.context(), ignored -> new ArrayList<>()).add(reference.source()); }
        return jdbc.query("SELECT c.id AS context_id,c.sense_id,c.topic_id,c.english_level,t.title,e.id AS entry_id,e.headword,s.part_of_speech,s.meaning_vi,s.review_status "
                + "FROM vocabulary_sense_context c JOIN vocabulary_sense s ON s.id=c.sense_id JOIN vocabulary_entry e ON e.id=s.entry_id JOIN vocabulary_topic t ON t.id=c.topic_id",
                (rs, row) -> new Word(rs.getObject("context_id", UUID.class), rs.getObject("sense_id", UUID.class), rs.getObject("entry_id", UUID.class),
                        rs.getObject("topic_id", UUID.class), rs.getString("title"), EnglishLevel.valueOf(rs.getString("english_level")),
                        rs.getString("headword"), rs.getString("part_of_speech"), rs.getString("meaning_vi"), rs.getString("review_status"),
                        provenance.getOrDefault(rs.getObject("context_id", UUID.class), List.of())));
    }

    private void verifyDraftGraph(UUID requestId, Plan plan) {
        require(jdbc.queryForObject("SELECT COUNT(*) FROM vocabulary_generated_lesson WHERE generation_id=?", Integer.class, requestId) == plan.lessons().size(), "Generation lessons changed.");
        require(jdbc.queryForObject("SELECT COUNT(*) FROM vocabulary_question_origin WHERE generation_id=?", Integer.class, requestId) == plan.questionCount(), "Generation origins changed.");
        for (int number = 0; number < plan.lessons().size(); number++) {
            DraftLesson expected = plan.lessons().get(number);
            UUID lesson = lessonId(requestId, number);
            require(jdbc.queryForObject("SELECT COUNT(*) FROM vocabulary_generated_lesson WHERE generation_id=? AND lesson_id=? AND lesson_number=?", Integer.class, requestId, lesson, number) == 1, "Lesson mapping changed.");
            authoring.verifyDraft(authored(requestId, number, plan));
            for (int position = 0; position < expected.questions().size(); position++) {
                DraftQuestion question = expected.questions().get(position);
                UUID draft = questionId(requestId, question, false);
                require(jdbc.queryForObject("SELECT COUNT(*) FROM vocabulary_question_origin WHERE generation_id=? AND lesson_id=? AND position=? AND context_id=? "
                        + "AND draft_question_version_id=? AND published_question_version_id IS NULL",
                        Integer.class, requestId, lesson, position, question.target().contextId(), draft) == 1, "Draft question origin changed.");
            }
        }
    }

    private Generation response(UUID requestId, StoredRun run) {
        require(run != null, "Generation not found.");
        require(hash(run.plan()).equals(run.hash()), "Stored generation plan was modified.");
        Plan plan;
        try { plan = mapper.readValue(run.plan(), Plan.class); }
        catch (JsonProcessingException invalid) { throw new IllegalStateException("Cannot read generation snapshot."); }
        require(VERSION.equals(plan.generatorVersion()) && json(plan.specification()).equals(run.specification()), "Generation specification changed.");
        var lessons = new ArrayList<LessonLink>();
        for (int number = 0; number < plan.lessons().size(); number++) {
            DraftLesson lesson = plan.lessons().get(number);
            lessons.add(new LessonLink(lessonId(requestId, number), lesson.title(), lesson.questions().stream()
                    .map(question -> new QuestionLink(question.target().contextId(), questionId(requestId, question, false),
                            run.status().equals("PUBLISHED") ? questionId(requestId, question, true) : null)).toList()));
        }
        return new Generation(requestId, run.status(), run.hash(), plan, lessons);
    }

    private StoredRun find(UUID requestId) {
        return jdbc.query("SELECT specification_json,plan_json,content_hash,status FROM vocabulary_generation_run WHERE id=?",
                (rs, row) -> new StoredRun(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)), requestId).stream().findFirst().orElse(null);
    }
    private LearningContentAuthoringService.Lesson authored(UUID run, int number, Plan plan) {
        DraftLesson lesson = plan.lessons().get(number);
        return new LearningContentAuthoringService.Lesson(lessonId(run, number), lesson.title(), objective(), "vocab-" + lesson.topicId(),
                shorten(lesson.topic(), 160), plan.specification().level(), lesson.questions().stream()
                    .map(question -> new LearningContentAuthoringService.Question(questionId(run, question, false), key(question), question.target().level(),
                            "vocab." + question.target().senseId(), title(question.target()), question.definition())).toList());
    }
    private void lock() { jdbc.queryForObject("SELECT id FROM vocabulary_import_guard WHERE id=1 FOR UPDATE", Integer.class); }
    private String key(DraftQuestion question) { return "vocab." + question.target().contextId() + ".choice-vi"; }
    private String title(Word word) { return shorten(word.headword() + " — " + word.meaningVi(), 200); }
    private String objective() { return "Nhận biết nghĩa tiếng Việt của từ/cụm từ theo chủ đề."; }
    private UUID lessonId(UUID run, int number) { return id("vocab.lesson:" + run + ":" + number); }
    private UUID questionId(UUID run, DraftQuestion question, boolean approved) { return id("vocab." + (approved ? "published:" : "draft:") + run + ":" + question.target().contextId()); }
    private UUID id(String text) { return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8)); }
    private String hash(String text) { return VocabularyImportFiles.sha256(text.getBytes(StandardCharsets.UTF_8)); }
    private String json(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (JsonProcessingException invalid) { throw new IllegalStateException("Cannot encode generation snapshot."); }
    }
    private List<String> notes(String json) {
        try { return mapper.readValue(json, new TypeReference<List<String>>() { }); }
        catch (JsonProcessingException invalid) { throw new IllegalStateException("Cannot read source notes."); }
    }
    private static void require(boolean condition, String message) { if (!condition) { throw new IllegalArgumentException(message); } }
    private static String shorten(String text, int length) { return VocabularyLessonGenerator.shorten(text, length); }
}
