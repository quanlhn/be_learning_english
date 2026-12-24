package com.learningenglish.learning;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.AccountResponse;
import com.learningenglish.account.AccountService;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import com.learningenglish.learning.LearningDtos.*;
import com.learningenglish.learning.LearningLessonRepository.OutlineProjection;
import com.learningenglish.review.ReviewInboxService;
import com.learningenglish.shared.error.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Course outline and next-step suggestions, derived only from the learner's saved attempts. */
@Service
@Transactional(readOnly = true)
public class LearningGuideService {
    /** Starting threshold from the learning plan; revisit once real results exist. */
    static final double WEAK_ACCURACY = 0.6;
    private static final int LIMIT = 4;
    private final LearningLessonRepository lessons;
    private final LearningAttemptRepository attempts;
    private final LearningSubmissionRepository submissions;
    private final AccountService accounts;
    private final ReviewInboxService review;
    private final QuestionCodec codec;
    private final ObjectMapper mapper;
    private final JdbcTemplate jdbc;

    public LearningGuideService(LearningLessonRepository lessons, LearningAttemptRepository attempts,
            LearningSubmissionRepository submissions, AccountService accounts, ReviewInboxService review,
            QuestionCodec codec, ObjectMapper mapper, JdbcTemplate jdbc) {
        this.lessons = lessons; this.attempts = attempts; this.submissions = submissions; this.accounts = accounts;
        this.review = review; this.codec = codec; this.mapper = mapper; this.jdbc = jdbc;
    }

    private record Score(int graded, int correct) {
        boolean weak() { return graded > 0 && (double) correct / graded < WEAK_ACCURACY; }
    }

    public LessonTheory theory(UUID lessonId) {
        LearningLesson lesson = lessons.findByIdAndPublishedTrue(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson not found."));
        List<SourceCredit> sources = jdbc.query("SELECT title,credit,source_url FROM learning_content_source "
                + "WHERE lesson_id=? AND credit IS NOT NULL ORDER BY source_kind,source_key",
                (rs, row) -> new SourceCredit(rs.getString(1), rs.getString(2), rs.getString(3)), lessonId);
        return new LessonTheory(lessonId, read(lesson.getTheoryJson()), sources);
    }

    public TopicOutline topics(UUID owner, StudyArea area, EnglishLevel level) {
        EnglishLevel selected = level == null ? configured(accounts.getProfile(owner)).effectiveLevels().get(area) : level;
        List<OutlineProjection> outline = lessons.outline(area, selected);
        Map<UUID, LearningAttempt> latest = latest(owner);
        Map<Long, Score> scores = scores(latest.values());
        Map<String, List<OutlineProjection>> topics = outline.stream()
                .collect(Collectors.groupingBy(OutlineProjection::getTopicKey, LinkedHashMap::new, Collectors.toList()));
        return new TopicOutline(area, selected, topics.values().stream().map(items -> topic(items, latest, scores)).toList());
    }

    /** Unfinished lesson, due review, weakest topic, then the next lesson of the least recently practised skills. */
    public Recommendations recommendations(UUID owner) {
        AccountResponse profile = configured(accounts.getProfile(owner));
        Map<UUID, LearningAttempt> latest = latest(owner);
        Map<Long, Score> scores = scores(latest.values());
        List<OutlineProjection> outline = Arrays.stream(StudyArea.values())
                .flatMap(area -> lessons.outline(area, profile.effectiveLevels().get(area)).stream()).toList();
        List<Recommendation> result = new ArrayList<>();
        Set<StudyArea> covered = EnumSet.noneOf(StudyArea.class);

        latest.values().stream().filter(attempt -> attempt.getStatus() == AttemptStatus.IN_PROGRESS)
                .filter(attempt -> lessons.findByIdAndPublishedTrue(attempt.getLessonId()).isPresent()).findFirst().ifPresent(attempt -> {
                    covered.add(attempt.getArea());
                    result.add(new Recommendation(RecommendationKind.CONTINUE, attempt.getArea(), attempt.getLevel(), attempt.getLessonId(),
                            attempt.getLessonTitle(), null, attempt.getId(), attempt.getAnsweredCount(), attempt.getQuestionVersionIds().size(),
                            null, null, null, attempt.getStartedAt()));
                });
        long due = review.summary(owner).dueItems();
        if (due > 0) {
            result.add(new Recommendation(RecommendationKind.REVIEW, null, null, null, null, null, null, null, null, null, null, due, null));
        }
        weakest(outline, latest, scores).ifPresent(value -> { covered.add(value.area()); result.add(value); });

        Map<StudyArea, Instant> practised = new EnumMap<>(StudyArea.class);
        latest.values().forEach(attempt -> practised.merge(attempt.getArea(), attempt.getStartedAt(), (a, b) -> a.isAfter(b) ? a : b));
        Map<StudyArea, OutlineProjection> next = new EnumMap<>(StudyArea.class);
        outline.stream().filter(lesson -> !latest.containsKey(lesson.getId())).forEach(lesson -> next.putIfAbsent(lesson.getArea(), lesson));
        next.values().stream().filter(lesson -> !covered.contains(lesson.getArea()))
                .sorted(Comparator.comparing((OutlineProjection lesson) -> practised.getOrDefault(lesson.getArea(), Instant.EPOCH))
                        .thenComparing(OutlineProjection::getArea))
                .forEach(lesson -> result.add(new Recommendation(RecommendationKind.NEXT, lesson.getArea(), lesson.getLevel(), lesson.getId(),
                        lesson.getTitle(), lesson.getTopicTitle(), null, null, null, null, null, null, practised.get(lesson.getArea()))));
        return new Recommendations(result.stream().limit(LIMIT).toList());
    }

    /** Prefers an untouched lesson of the weak topic; otherwise repeats its lowest-scoring lesson. */
    private Optional<Recommendation> weakest(List<OutlineProjection> outline, Map<UUID, LearningAttempt> latest, Map<Long, Score> scores) {
        return outline.stream().collect(Collectors.groupingBy(lesson -> lesson.getArea() + ":" + lesson.getTopicKey(), LinkedHashMap::new, Collectors.toList()))
                .values().stream().map(items -> Map.entry(items, topic(items, latest, scores)))
                .filter(entry -> new Score(entry.getValue().gradedAnswers(), entry.getValue().correctAnswers()).weak())
                .min(Comparator.comparingDouble(entry -> (double) entry.getValue().correctAnswers() / entry.getValue().gradedAnswers()))
                .map(entry -> {
                    OutlineProjection lesson = entry.getKey().stream().filter(item -> !latest.containsKey(item.getId())).findFirst()
                            .orElseGet(() -> entry.getKey().stream().filter(item -> score(item, latest, scores).graded() > 0)
                                    .min(Comparator.comparingDouble(item -> {
                                        Score value = score(item, latest, scores);
                                        return (double) value.correct() / value.graded();
                                    })).orElseThrow());
                    return new Recommendation(RecommendationKind.PRACTISE_AGAIN, lesson.getArea(), lesson.getLevel(), lesson.getId(), lesson.getTitle(),
                            lesson.getTopicTitle(), null, null, null, entry.getValue().gradedAnswers(), entry.getValue().correctAnswers(), null, null);
                });
    }

    private TopicProgress topic(List<OutlineProjection> items, Map<UUID, LearningAttempt> latest, Map<Long, Score> scores) {
        int completed = 0, graded = 0, correct = 0;
        boolean active = false;
        for (OutlineProjection item : items) {
            LearningAttempt attempt = latest.get(item.getId());
            if (attempt == null) { continue; }
            if (attempt.getStatus() == AttemptStatus.IN_PROGRESS) { active = true; continue; }
            Score score = score(item, latest, scores);
            completed++; graded += score.graded(); correct += score.correct();
        }
        return new TopicProgress(items.get(0).getTopicKey(), items.get(0).getTopicTitle(), items.size(), completed, active, graded, correct);
    }

    private Score score(OutlineProjection lesson, Map<UUID, LearningAttempt> latest, Map<Long, Score> scores) {
        LearningAttempt attempt = latest.get(lesson.getId());
        return attempt == null ? new Score(0, 0) : scores.getOrDefault(attempt.getId(), new Score(0, 0));
    }

    private Map<UUID, LearningAttempt> latest(UUID owner) {
        return attempts.latestPerLesson(owner).stream()
                .collect(Collectors.toMap(LearningAttempt::getLessonId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
    }

    private Map<Long, Score> scores(Collection<LearningAttempt> values) {
        List<Long> ids = values.stream().filter(attempt -> attempt.getStatus() == AttemptStatus.COMPLETED).map(LearningAttempt::getId).toList();
        if (ids.isEmpty()) { return Map.of(); }
        return submissions.findAllByAttemptIdIn(ids).stream().map(codec::result).filter(SubmissionResult::graded)
                .collect(Collectors.toMap(SubmissionResult::attemptId, answer -> new Score(1, Boolean.TRUE.equals(answer.correct()) ? 1 : 0),
                        (a, b) -> new Score(a.graded() + b.graded(), a.correct() + b.correct())));
    }

    private Theory read(String json) {
        if (json == null) { return null; }
        try { return mapper.readValue(json, Theory.class); }
        catch (JsonProcessingException failure) { throw new IllegalStateException("Cannot read lesson theory."); }
    }

    private AccountResponse configured(AccountResponse profile) {
        if (!profile.levelConfigured()) {
            throw LearningProblem.conflict("LEVEL_REQUIRED", "Choose a default learning level before practising.");
        }
        return profile;
    }
}
