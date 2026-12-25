package com.learningenglish.learning;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.learningenglish.account.AccountResponse;
import com.learningenglish.account.AccountService;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import com.learningenglish.learning.LearningDtos.*;
import com.learningenglish.review.MistakeSource;
import com.learningenglish.review.ReviewInboxService;
import com.learningenglish.shared.text.VietnameseText;
import com.learningenglish.shared.error.ResourceNotFoundException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class LearningService {
    private final LearningLessonRepository lessons;
    private final QuestionVersionRepository questions;
    private final LearningAttemptRepository attempts;
    private final LearningSubmissionRepository submissions;
    private final AccountService accounts;
    private final ReviewInboxService review;
    private final QuestionCodec codec;
    private final QuestionGrader grader;

    public LearningService(LearningLessonRepository lessons, QuestionVersionRepository questions,
            LearningAttemptRepository attempts, LearningSubmissionRepository submissions, AccountService accounts,
            ReviewInboxService review, QuestionCodec codec, QuestionGrader grader) {
        this.lessons = lessons;
        this.questions = questions;
        this.attempts = attempts;
        this.submissions = submissions;
        this.accounts = accounts;
        this.review = review;
        this.codec = codec;
        this.grader = grader;
    }

    public Catalog catalog(UUID accountId, StudyArea area, EnglishLevel level, String topic, int page, int size) {
        AccountResponse profile = configured(accounts.getProfile(accountId));
        EnglishLevel selected = level == null ? profile.effectiveLevels().get(area) : level;
        var found = lessons.catalog(area, selected, topic, PageRequest.of(page, size));
        return new Catalog(area, selected, lessons.topics(area, selected).stream()
                .map(value -> new Topic(value.getKey(), value.getTitle())).toList(),
                summaries(accountId, found.getContent()),
                page, size, found.getTotalElements(), found.getTotalPages());
    }

    /** Vocabulary lessons by topic and category. level null means every level, unlike catalog. */
    public VocabularyLessons vocabularyLessons(UUID accountId, LessonKind kind, EnglishLevel level, String topic, String category, String text, int page, int size) {
        String query = text == null ? "" : java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFC).replaceAll("\\p{Cntrl}", " ").strip().toLowerCase(java.util.Locale.ROOT);
        String escaped = query.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        var found = lessons.vocabulary(kind, level, topic, category, query.isEmpty() ? null : "%" + escaped + "%", "%:% " + escaped + "%", VietnameseText.hasAccents(query) ? "" : VietnameseText.ACCENTED,
                VietnameseText.hasAccents(query) ? "" : VietnameseText.PLAIN, PageRequest.of(page, size));
        return new VocabularyLessons(summaries(accountId, found.getContent()), page, size, found.getTotalElements(), found.getTotalPages());
    }

    public VocabularyOutline vocabularyOutline(UUID accountId, LessonKind kind, EnglishLevel level) {
        var rows = lessons.vocabularyTopics(kind);
        Map<EnglishLevel, Long> levels = new java.util.EnumMap<>(EnglishLevel.class);
        rows.forEach(row -> levels.merge(row.getLevel(), row.getLessons(), Long::sum));
        // Older generated lessons each have a topic of their own under one title; the first of these topics stands for all.
        Map<String, String> firstByTitle = new java.util.HashMap<>(), merged = new java.util.HashMap<>();
        rows.stream().filter(row -> row.getGroupTitle() == null && row.getParentKey().equals(row.getTopicKey()))
                .forEach(row -> merged.put(row.getTopicKey(), firstByTitle.computeIfAbsent(row.getTopicTitle(), title -> row.getTopicKey())));
        Map<String, Long> done = lessons.vocabularyCompleted(accountId).stream().filter(row -> level == null || row.getLevel() == level)
                .collect(Collectors.toMap(row -> merged.getOrDefault(row.getTopicKey(), row.getTopicKey()), LearningLessonRepository.VocabularyDone::getLessons, Long::sum));
        Map<String, Map<String, Map<String, VocabularyCategory>>> tree = new java.util.LinkedHashMap<>();
        Map<String, String> titles = new java.util.HashMap<>();
        for (var row : rows) {
            if (level != null && row.getLevel() != level) { continue; }
            String key = merged.getOrDefault(row.getTopicKey(), row.getTopicKey()), parent = merged.getOrDefault(row.getParentKey(), row.getParentKey());
            titles.putIfAbsent(parent, row.getParentTitle());
            tree.computeIfAbsent(row.getGroupTitle() == null ? "" : row.getGroupTitle(), group -> new java.util.LinkedHashMap<>())
                    .computeIfAbsent(parent, topic -> new java.util.LinkedHashMap<>())
                    .merge(key, new VocabularyCategory(key, row.getTopicTitle(), row.getLessons(), done.getOrDefault(key, 0L)),
                            (a, b) -> new VocabularyCategory(a.key(), a.title(), a.lessons() + b.lessons(), a.completedLessons()));
        }
        return new VocabularyOutline(kind, level, levels.entrySet().stream().map(entry -> new VocabularyLevelCount(entry.getKey(), entry.getValue())).toList(),
                tree.entrySet().stream().map(group -> new VocabularyTopicGroup(group.getKey(), group.getValue().entrySet().stream().map(topic -> {
                    var categories = List.copyOf(topic.getValue().values());
                    return new VocabularyTopic(topic.getKey(), titles.get(topic.getKey()), categories.stream().mapToLong(VocabularyCategory::lessons).sum(),
                            categories.stream().mapToLong(VocabularyCategory::completedLessons).sum(), categories);
                }).toList())).toList());
    }

    private List<LessonSummary> summaries(UUID accountId, List<LearningLesson> found) {
        List<UUID> ids = found.stream().map(LearningLesson::getId).toList();
        Map<UUID, LearningAttempt> latest = ids.isEmpty() ? Map.of() : attempts.latestForLessons(accountId, ids).stream()
                .collect(Collectors.toMap(LearningAttempt::getLessonId, Function.identity()));
        return found.stream().map(lesson -> summary(lesson, latest.get(lesson.getId()))).toList();
    }

    /** Published lesson counts plus the caller's own finished lessons; levels without lessons are omitted. */
    public Overview overview(UUID accountId) {
        Map<String, Long> completed = lessons.countAttempted(accountId, AttemptStatus.COMPLETED).stream()
                .collect(Collectors.toMap(value -> value.getArea() + ":" + value.getLevel(), value -> value.getLessons()));
        return new Overview(lessons.countPublished().stream()
                .map(value -> new LevelOverview(value.getArea(), value.getLevel(), value.getLessons(),
                        completed.getOrDefault(value.getArea() + ":" + value.getLevel(), 0L)))
                .sorted(java.util.Comparator.comparing(LevelOverview::area).thenComparing(LevelOverview::level)).toList());
    }

    public AttemptHistory history(UUID accountId, int page, int size) {
        var found = attempts.findByAccountIdOrderByIdDesc(accountId, PageRequest.of(page, size));
        List<Long> ids = found.getContent().stream().map(LearningAttempt::getId).toList();
        Map<Long, List<SubmissionResult>> answers = ids.isEmpty() ? Map.of() : submissions.findAllByAttemptIdIn(ids).stream()
                .map(codec::result).collect(Collectors.groupingBy(SubmissionResult::attemptId));
        return new AttemptHistory(found.stream().map(attempt -> {
            List<SubmissionResult> own = answers.getOrDefault(attempt.getId(), List.of());
            return new AttemptSummary(attempt.getId(), attempt.getLessonId(), attempt.getLessonTitle(), attempt.getArea(),
                    attempt.getLevel(), attempt.getStartedAt(), attempt.getStatus(), attempt.getAnsweredCount(),
                    attempt.getQuestionVersionIds().size(), (int) own.stream().filter(SubmissionResult::graded).count(),
                    (int) own.stream().filter(answer -> Boolean.TRUE.equals(answer.correct())).count());
        }).toList(), page, size, found.getTotalElements());
    }

    public LessonSummary lesson(UUID accountId, UUID lessonId) {
        configured(accounts.getProfile(accountId));
        LearningLesson lesson = publishedLesson(lessonId);
        return summary(lesson, attempts.findFirstByAccountIdAndLessonIdOrderByIdDesc(accountId, lessonId).orElse(null));
    }

    @Transactional
    public AttemptView start(UUID accountId, UUID lessonId, UUID requestId) {
        configured(accounts.lockProfileForLearningWrite(accountId));
        LearningAttempt previous = attempts.findByAccountIdAndStartRequestId(accountId, requestId).orElse(null);
        if (previous != null) {
            if (!previous.getLessonId().equals(lessonId)) {
                throw LearningProblem.conflict("REQUEST_ID_REUSED", "This request ID belongs to another lesson.");
            }
            return view(previous);
        }
        LearningLesson lesson = publishedLesson(lessonId);
        validateLesson(lesson);
        return view(attempts.saveAndFlush(new LearningAttempt(accountId, requestId, lesson)));
    }

    public AttemptView attempt(UUID accountId, long attemptId) { return view(owned(accountId, attemptId)); }

    public AttemptView continueLatest(UUID accountId) {
        return view(attempts.findFirstByAccountIdAndStatusOrderByIdDesc(accountId, AttemptStatus.IN_PROGRESS)
                .orElseThrow(() -> new ResourceNotFoundException("No unfinished lesson attempt.")));
    }

    public AttemptView resume(UUID accountId, UUID lessonId) {
        return view(attempts.findFirstByAccountIdAndLessonIdOrderByIdDesc(accountId, lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("No saved attempt for this lesson.")));
    }

    public QuestionView question(UUID accountId, long attemptId, int position) {
        LearningAttempt attempt = owned(accountId, attemptId);
        if (position < 1 || position > attempt.getQuestionVersionIds().size()) {
            throw new ResourceNotFoundException("Question not found.");
        }
        if (position > attempt.getAnsweredCount() + 1) {
            throw LearningProblem.conflict("QUESTION_NOT_CURRENT", "Complete the current question first.");
        }
        return questionView(attempt, position);
    }

    @Transactional
    public SubmissionResult submit(UUID accountId, long attemptId, int position, SubmitRequest request) {
        configured(accounts.lockProfileForLearningWrite(accountId));
        LearningAttempt attempt = attempts.findOwnedForUpdate(attemptId, accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Attempt not found."));
        LearningSubmission existing = submissions.findByAccountIdAndRequestId(accountId, request.requestId()).orElse(null);
        if (existing != null) {
            SubmissionResult result = codec.result(existing);
            if (result.attemptId() != attemptId || result.position() != position || !result.answer().equals(request.answer())) {
                throw LearningProblem.conflict("REQUEST_ID_REUSED", "This request ID was used for a different answer.");
            }
            return result;
        }
        if (position <= attempt.getAnsweredCount()) {
            throw LearningProblem.conflict("QUESTION_ALREADY_ANSWERED", "This question already has a saved answer.");
        }
        if (attempt.getStatus() == AttemptStatus.COMPLETED || position != attempt.getAnsweredCount() + 1) {
            throw LearningProblem.conflict("QUESTION_NOT_CURRENT", "Submit the current question before continuing.");
        }
        QuestionVersion version = versionAt(attempt, position);
        QuestionDefinition definition = codec.question(version);
        QuestionGrader.Grade grade = grader.grade(definition, request.answer());
        Instant submittedAt = Instant.now();
        boolean wrong = grade.graded() && !Boolean.TRUE.equals(grade.correct());
        attempt.advance();
        SubmissionResult result = new SubmissionResult(request.requestId(), attemptId, position, version.getId(),
                request.answer(), submittedAt, grade.graded(), grade.correct(), grade.answerCorrect(), grade.evidenceCorrect(),
                grade.segmentCorrect(), feedback(definition), wrong, progress(attempt));
        UUID submissionId = UUID.randomUUID();
        submissions.saveAndFlush(new LearningSubmission(submissionId, accountId, attemptId, position,
                request.requestId(), version.getId(), codec.resultJson(result)));
        if (wrong) {
            review.recordMistake(accountId, new MistakeSource(version.getKnowledgeKey(), version.getKnowledgeTitle(),
                    attempt.getArea(), attempt.getLevel(), attempt.getLessonId(), version.getId(), submissionId, submittedAt,
                    com.learningenglish.review.ReviewSource.WEB_LESSON, request.answer(), feedback(definition)));
        }
        return result;
    }

    public LessonResult result(UUID accountId, long attemptId) {
        LearningAttempt attempt = owned(accountId, attemptId);
        if (attempt.getStatus() != AttemptStatus.COMPLETED) {
            throw LearningProblem.conflict("ATTEMPT_NOT_FINISHED", "Complete all questions before viewing final results.");
        }
        List<SubmissionResult> answers = savedAnswers(attemptId);
        int graded = (int) answers.stream().filter(SubmissionResult::graded).count();
        int correct = (int) answers.stream().filter(answer -> Boolean.TRUE.equals(answer.correct())).count();
        return new LessonResult(attemptId, attempt.getLessonId(), attempt.getLessonTitle(), answers.size(), graded,
                correct, answers.stream().filter(answer -> answer.graded() && !Boolean.TRUE.equals(answer.correct())).toList(),
                answers.stream().filter(answer -> !answer.graded()).toList(), answers);
    }

    private AccountResponse configured(AccountResponse profile) {
        if (!profile.levelConfigured()) {
            throw LearningProblem.conflict("LEVEL_REQUIRED", "Choose a default learning level before practising.");
        }
        return profile;
    }

    private LearningLesson publishedLesson(UUID id) {
        return lessons.findByIdAndPublishedTrue(id).orElseThrow(() -> new ResourceNotFoundException("Lesson not found."));
    }

    private LearningAttempt owned(UUID accountId, long id) {
        return attempts.findByIdAndAccountId(id, accountId).orElseThrow(() -> new ResourceNotFoundException("Attempt not found."));
    }

    private void validateLesson(LearningLesson lesson) {
        List<UUID> ids = lesson.getQuestionVersionIds();
        if (ids.isEmpty() || ids.size() > 50 || ids.stream().distinct().count() != ids.size()) { throw QuestionCodec.unavailable(); }
        List<QuestionVersion> versions = questions.findAllById(ids);
        if (versions.size() != ids.size()) { throw QuestionCodec.unavailable(); }
        for (QuestionVersion version : versions) {
            if (version.getArea() != lesson.getArea() || version.getLevel() != lesson.getLevel()) { throw QuestionCodec.unavailable(); }
            codec.question(version);
        }
    }

    private LessonSummary summary(LearningLesson lesson, LearningAttempt latest) {
        return new LessonSummary(lesson.getId(), lesson.getTitle(), lesson.getObjective(), lesson.getExample(),
                lesson.getTopicKey(), lesson.getArea(), lesson.getLevel(), lesson.getQuestionVersionIds().size(),
                latest == null ? "NOT_STARTED" : latest.getStatus().name(), latest == null ? null : latest.getId(),
                lesson.getEstimatedMinutes(), lesson.getTheoryJson() != null,
                lesson.getTopicTitle(), lesson.getParentTopicTitle(), lesson.getKind());
    }

    private Progress progress(LearningAttempt attempt) {
        return new Progress(attempt.getStatus(), attempt.getAnsweredCount(), attempt.getQuestionVersionIds().size(),
                attempt.getStatus() == AttemptStatus.COMPLETED ? null : attempt.getAnsweredCount() + 1);
    }

    private AttemptView view(LearningAttempt attempt) {
        Progress progress = progress(attempt);
        return new AttemptView(attempt.getId(), attempt.getLessonId(), attempt.getLessonTitle(), attempt.getArea(),
                attempt.getLevel(), attempt.getStartedAt(), progress,
                progress.currentPosition() == null ? null : questionView(attempt, progress.currentPosition()), savedAnswers(attempt.getId()));
    }

    private QuestionVersion versionAt(LearningAttempt attempt, int position) {
        return questions.findById(attempt.getQuestionVersionIds().get(position - 1)).orElseThrow(QuestionCodec::unavailable);
    }

    private QuestionView questionView(LearningAttempt attempt, int position) {
        QuestionVersion version = versionAt(attempt, position);
        QuestionDefinition definition = codec.question(version);
        SubmissionResult saved = submissions.findByAttemptIdAndPosition(attempt.getId(), position).map(codec::result).orElse(null);
        return new QuestionView(position, version.getId(), definition.type(), definition.prompt(), saved);
    }

    private List<SubmissionResult> savedAnswers(long attemptId) {
        return submissions.findAllByAttemptIdOrderByPosition(attemptId).stream().map(codec::result).toList();
    }

    private Feedback feedback(QuestionDefinition definition) {
        var rules = definition.rules();
        return new Feedback(rules == null ? List.of() : rules.correctOptionIds(), rules == null ? List.of() : rules.acceptedText(),
                rules == null ? List.of() : rules.acceptedOrders(), rules == null ? List.of() : rules.correctEvidenceIds(),
                rules == null ? null : rules.errorSegmentId(), definition.explanation(), definition.example(), definition.transcript());
    }
}
