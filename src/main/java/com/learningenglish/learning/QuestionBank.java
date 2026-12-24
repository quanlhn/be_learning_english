package com.learningenglish.learning;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import com.learningenglish.learning.LearningDtos.Answer;
import com.learningenglish.learning.LearningDtos.Feedback;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Content-only boundary reused by review and matches; it never depends on review/match services. */
@Service
@Transactional(readOnly = true)
public class QuestionBank {
    private static final int MATCH_TEXT_LIMIT = 1200;
    private final QuestionVersionRepository repository;
    private final QuestionCodec codec;
    private final QuestionGrader grader;
    public QuestionBank(QuestionVersionRepository repository, QuestionCodec codec, QuestionGrader grader) {
        this.repository = repository; this.codec = codec; this.grader = grader;
    }
    public ReviewedQuestion get(UUID id) {
        var version=repository.findById(id).orElseThrow(QuestionCodec::unavailable);
        if(!version.isLearnerVisible()) { throw QuestionCodec.unavailable(); } return reviewed(version);
    }
    /** Empty when the version was withdrawn; unlike get, it leaves the caller's transaction usable. */
    public java.util.Optional<ReviewedQuestion> find(UUID id) { return repository.findById(id).map(this::optional); }
    /** Prompt for showing a past answer; empty when that version is no longer visible to learners. */
    public java.util.Optional<QuestionDefinition.Prompt> prompt(UUID id) {
        return repository.findById(id).map(this::optional).map(question -> question.definition().prompt());
    }
    /** Another current question on the same knowledge, chosen at random so repeated reviews differ. */
    public ReviewedQuestion variant(String knowledge, StudyArea area, EnglishLevel level, UUID original) {
        for (int page = 0; ; page++) {
            var batch = new ArrayList<>(repository.findByKnowledgeKeyAndAreaAndLevelAndApprovedTrueAndRetiredFalseOrderByRevisionDescIdAsc(
                    knowledge, area, level, org.springframework.data.domain.PageRequest.of(page, 64)));
            int found = batch.size();
            java.util.Collections.shuffle(batch);
            for (QuestionVersion candidate : batch) {
                if (!candidate.getId().equals(original)) {
                    ReviewedQuestion value = optional(candidate);
                    if (value != null && value.definition().type() != QuestionType.SELF_RECORDING) { return value; }
                }
            }
            if (found < 64) { break; }
        }
        ReviewedQuestion fallback = get(original);
        if (!fallback.knowledgeKey().equals(knowledge) || fallback.area() != area || fallback.level() != level
                || fallback.definition().type() == QuestionType.SELF_RECORDING) { throw QuestionCodec.unavailable(); }
        return fallback;
    }
    /** Random approved questions that fit a timed round; retired ones only fill a shortage. */
    public List<ReviewedQuestion> matchQuestions(StudyArea area, EnglishLevel level, int count) {
        List<ReviewedQuestion> current = new ArrayList<>(), retired = new ArrayList<>();
        for (int page = 0; ; page++) {
            var batch = repository.findByAreaAndLevelAndApprovedTrueOrderByRetiredAscIdAsc(area, level,
                    org.springframework.data.domain.PageRequest.of(page, 64));
            for (QuestionVersion candidate : batch) {
                ReviewedQuestion question = optional(candidate);
                if (question != null && question.definition().type() != QuestionType.SELF_RECORDING && fitsTimedRound(question.definition())) {
                    (candidate.isRetired() ? retired : current).add(question);
                }
            }
            if (batch.size() < 64) { break; }
        }
        if (current.size() + retired.size() < count) {
            throw LearningProblem.conflict("INSUFFICIENT_CONTENT", "Not enough approved scored questions for this configuration.");
        }
        java.util.Collections.shuffle(current); java.util.Collections.shuffle(retired);
        current.addAll(retired);
        return List.copyOf(current.subList(0, count));
    }
    /** A round lasts at most two minutes per question, too short for a full article or recording. */
    private boolean fitsTimedRound(QuestionDefinition definition) {
        String context = definition.prompt().context(), transcript = definition.transcript();
        return (context == null || context.length() <= MATCH_TEXT_LIMIT) && (transcript == null || transcript.length() <= MATCH_TEXT_LIMIT);
    }
    public java.util.Optional<ReviewedQuestion> availableVariant(String knowledge, StudyArea area, EnglishLevel level, UUID original) {
        try { return java.util.Optional.of(variant(knowledge,area,level,original)); }
        catch(LearningProblem unavailable) { return java.util.Optional.empty(); }
    }
    public java.util.Optional<ReviewedQuestion> telegramVariant(String knowledge,StudyArea area,EnglishLevel level,UUID original) {
        return availableVariant(knowledge,area,level,original).filter(this::telegramMedia);
    }
    public List<ReviewedQuestion> newQuestions(UUID owner, StudyArea area, EnglishLevel level, int count, java.util.Set<String> previouslySent) {
        java.util.Set<String> seen = new java.util.HashSet<>(repository.learnedKnowledge(owner));
        seen.addAll(previouslySent);
        List<ReviewedQuestion> result = new ArrayList<>();
        for (int page=0;;page++) {
            var batch=repository.findByAreaAndLevelAndApprovedTrueAndRetiredFalseOrderByIdAsc(area,level,org.springframework.data.domain.PageRequest.of(page,64));
            for (QuestionVersion candidate:batch) {
                if (seen.contains(candidate.getKnowledgeKey())) { continue; }
                ReviewedQuestion q=optional(candidate);
                if(q!=null && q.definition().type()!=QuestionType.SELF_RECORDING && telegramMedia(q)) {
                    result.add(q); seen.add(q.knowledgeKey());
                    if(result.size()==count) { return List.copyOf(result); }
                }
            }
            if(batch.size()<64) { break; }
        }
        return List.copyOf(result);
    }
    /**
     * Unused questions on knowledge the learner has met, for when newQuestions runs out.
     * Takes one question per knowledge in turn: first knowledge missing from recentKeys, then the oldest entries.
     * @param used versions that must not be sent again
     * @param recentKeys knowledge keys sent before, least recent first
     */
    public List<ReviewedQuestion> furtherQuestions(StudyArea area, EnglishLevel level, int count, java.util.Set<UUID> used, List<String> recentKeys) {
        java.util.Map<String, java.util.ArrayDeque<ReviewedQuestion>> byKey = new java.util.LinkedHashMap<>();
        for (ReviewedQuestion question : telegramQuestions(area, level, Integer.MAX_VALUE)) {
            if (!used.contains(question.id())) { byKey.computeIfAbsent(question.knowledgeKey(), key -> new java.util.ArrayDeque<>()).add(question); }
        }
        List<String> order = new ArrayList<>(byKey.keySet());
        order.sort(java.util.Comparator.comparingInt(recentKeys::indexOf));
        List<ReviewedQuestion> result = new ArrayList<>();
        for (boolean found = true; found && result.size() < count; ) {
            found = false;
            for (String key : order) {
                var next = byKey.get(key).poll();
                if (next != null && result.size() < count) { result.add(next); found = true; }
            }
        }
        return List.copyOf(result);
    }
    /** False when every question of this skill and level needs the web, for example private recordings. */
    public boolean telegramReady(StudyArea area, EnglishLevel level) { return !telegramQuestions(area, level, 1).isEmpty(); }
    private List<ReviewedQuestion> telegramQuestions(StudyArea area, EnglishLevel level, int limit) {
        List<ReviewedQuestion> result = new ArrayList<>();
        for (int page = 0; ; page++) {
            var batch = repository.findByAreaAndLevelAndApprovedTrueAndRetiredFalseOrderByIdAsc(area, level, org.springframework.data.domain.PageRequest.of(page, 64));
            for (QuestionVersion candidate : batch) {
                ReviewedQuestion question = optional(candidate);
                if (question != null && question.definition().type() != QuestionType.SELF_RECORDING && telegramMedia(question)) {
                    result.add(question);
                    if (result.size() == limit) { return result; }
                }
            }
            if (batch.size() < 64) { return result; }
        }
    }
    public Evaluation evaluate(UUID id, Answer answer) {
        ReviewedQuestion question = get(id);
        return new Evaluation(question, grader.grade(question.definition(), answer), feedback(question.definition()));
    }
    public Feedback feedback(QuestionDefinition definition) {
        var rules = definition.rules();
        return new Feedback(rules == null ? List.of() : rules.correctOptionIds(), rules == null ? List.of() : rules.acceptedText(),
                rules == null ? List.of() : rules.acceptedOrders(), rules == null ? List.of() : rules.correctEvidenceIds(),
                rules == null ? null : rules.errorSegmentId(), definition.explanation(), definition.example(), definition.transcript());
    }
    private ReviewedQuestion reviewed(QuestionVersion value) {
        return new ReviewedQuestion(value.getId(), value.getKnowledgeKey(), value.getKnowledgeTitle(), value.getArea(),
                value.getLevel(), codec.question(value));
    }
    private ReviewedQuestion optional(QuestionVersion value) {
        if(!value.isLearnerVisible()) { return null; }
        try { return reviewed(value); } catch (LearningProblem problem) { return null; }
    }
    private boolean telegramMedia(ReviewedQuestion question) { var url=question.definition().prompt().audioUrl();return url==null || !url.startsWith("/api/learning/media/"); }
    public record ReviewedQuestion(UUID id, String knowledgeKey, String knowledgeTitle, StudyArea area,
            EnglishLevel level, QuestionDefinition definition) { }
    public record Evaluation(ReviewedQuestion question, QuestionGrader.Grade grade, Feedback feedback) { }
}
