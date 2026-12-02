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
    public ReviewedQuestion variant(String knowledge, StudyArea area, EnglishLevel level, UUID original) {
        for (int page = 0; ; page++) {
            var batch = repository.findByKnowledgeKeyAndAreaAndLevelAndApprovedTrueOrderByRevisionDescIdAsc(
                    knowledge, area, level, org.springframework.data.domain.PageRequest.of(page, 64));
            for (QuestionVersion candidate : batch) {
                if (!candidate.getId().equals(original)) {
                    ReviewedQuestion value = optional(candidate);
                    if (value != null && value.definition().type() != QuestionType.SELF_RECORDING) { return value; }
                }
            }
            if (batch.size() < 64) { break; }
        }
        ReviewedQuestion fallback = get(original);
        if (!fallback.knowledgeKey().equals(knowledge) || fallback.area() != area || fallback.level() != level
                || fallback.definition().type() == QuestionType.SELF_RECORDING) { throw QuestionCodec.unavailable(); }
        return fallback;
    }
    public List<ReviewedQuestion> matchQuestions(StudyArea area, EnglishLevel level, int count) {
        List<ReviewedQuestion> result = new ArrayList<>();
        for (int page = 0; ; page++) {
            var batch = repository.findByAreaAndLevelAndApprovedTrueOrderByIdAsc(area, level,
                    org.springframework.data.domain.PageRequest.of(page, 64));
            for (QuestionVersion candidate : batch) {
                ReviewedQuestion question = optional(candidate);
                if (question != null && question.definition().type() != QuestionType.SELF_RECORDING) { result.add(question); }
                if (result.size() == count) { return List.copyOf(result); }
            }
            if (batch.size() < 64) { break; }
        }
        throw LearningProblem.conflict("INSUFFICIENT_CONTENT", "Not enough approved scored questions for this configuration.");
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
            var batch=repository.findByAreaAndLevelAndApprovedTrueOrderByIdAsc(area,level,org.springframework.data.domain.PageRequest.of(page,64));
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
