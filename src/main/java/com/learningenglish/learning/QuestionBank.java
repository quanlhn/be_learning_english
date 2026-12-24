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
        List<ReviewedQuestion> result = new ArrayList<>();
        // Shuffling IDs first means only a few of possibly thousands of questions are read.
        for (boolean retired : new boolean[] { false, true }) {
            List<UUID> ids = new ArrayList<>(repository.selectableIds(area, level, retired));
            java.util.Collections.shuffle(ids);
            for (int from = 0; from < ids.size(); from += 64) {
                var batch = ids.subList(from, Math.min(ids.size(), from + 64));
                java.util.Map<UUID, QuestionVersion> versions = new java.util.HashMap<>();
                repository.findAllById(batch).forEach(version -> versions.put(version.getId(), version));
                // The database returns a batch in its own order; the shuffled one decides.
                for (UUID id : batch) {
                    ReviewedQuestion question = versions.containsKey(id) ? optional(versions.get(id)) : null;
                    if (question != null && question.definition().type() != QuestionType.SELF_RECORDING
                            && question.definition().type() != QuestionType.MATCHING && fitsTimedRound(question.definition())) {
                        result.add(question);
                        if (result.size() == count) { return List.copyOf(result); }
                    }
                }
            }
        }
        throw LearningProblem.conflict("INSUFFICIENT_CONTENT", "Not enough approved scored questions for this configuration.");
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
        return telegramQuestions(repository.candidates(area, level).stream().filter(candidate -> !seen.contains(candidate.getKnowledgeKey()))
                .map(QuestionVersionRepository.Candidate::getId).toList(), count, question -> seen.add(question.knowledgeKey()));
    }
    /**
     * Unused questions on knowledge the learner has met, for when newQuestions runs out.
     * Takes one question per knowledge in turn: first knowledge missing from recentKeys, then the oldest entries.
     * @param used versions that must not be sent again
     * @param recentKeys knowledge keys sent before, least recent first
     */
    public List<ReviewedQuestion> furtherQuestions(StudyArea area, EnglishLevel level, int count, java.util.Set<UUID> used, List<String> recentKeys) {
        java.util.Map<String, java.util.ArrayDeque<UUID>> byKey = new java.util.LinkedHashMap<>();
        for (var candidate : repository.candidates(area, level)) {
            if (!used.contains(candidate.getId())) { byKey.computeIfAbsent(candidate.getKnowledgeKey(), key -> new java.util.ArrayDeque<>()).add(candidate.getId()); }
        }
        java.util.Map<String, Integer> sentAt = new java.util.HashMap<>();
        for (String key : recentKeys) { sentAt.putIfAbsent(key, sentAt.size()); }
        List<String> order = new ArrayList<>(byKey.keySet());
        order.sort(java.util.Comparator.comparingInt(key -> sentAt.getOrDefault(key, -1)));
        List<UUID> turns = new ArrayList<>();
        for (boolean found = true; found; ) {
            found = false;
            for (String key : order) {
                UUID next = byKey.get(key).poll();
                if (next != null) { turns.add(next); found = true; }
            }
        }
        return telegramQuestions(turns, count, question -> true);
    }
    /** The first questions Telegram can show, in the given order; reads a few at a time. */
    private List<ReviewedQuestion> telegramQuestions(List<UUID> ids, int count, java.util.function.Predicate<ReviewedQuestion> wanted) {
        List<ReviewedQuestion> result = new ArrayList<>();
        for (int from = 0; from < ids.size(); from += 64) {
            var batch = ids.subList(from, Math.min(ids.size(), from + 64));
            java.util.Map<UUID, QuestionVersion> versions = new java.util.HashMap<>();
            repository.findAllById(batch).forEach(version -> versions.put(version.getId(), version));
            for (UUID id : batch) {
                ReviewedQuestion question = versions.containsKey(id) ? optional(versions.get(id)) : null;
                if (question != null && question.definition().type() != QuestionType.SELF_RECORDING && telegramMedia(question) && wanted.test(question)) {
                    result.add(question);
                    if (result.size() == count) { return List.copyOf(result); }
                }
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
    /** False for private recordings and for pairs, which need the web page. */
    private boolean telegramMedia(ReviewedQuestion question) {
        var url=question.definition().prompt().audioUrl();
        return question.definition().type()!=QuestionType.MATCHING && (url==null || !url.startsWith("/api/learning/media/"));
    }
    public record ReviewedQuestion(UUID id, String knowledgeKey, String knowledgeTitle, StudyArea area,
            EnglishLevel level, QuestionDefinition definition) { }
    public record Evaluation(ReviewedQuestion question, QuestionGrader.Grade grade, Feedback feedback) { }
}
