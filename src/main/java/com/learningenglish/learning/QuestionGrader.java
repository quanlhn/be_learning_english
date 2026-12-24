package com.learningenglish.learning;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;
import com.learningenglish.learning.LearningDtos.Answer;
import com.learningenglish.learning.QuestionDefinition.Part;
import com.learningenglish.learning.QuestionDefinition.Rules;

@Component
public class QuestionGrader {

    public record Grade(boolean graded, Boolean correct, Boolean answerCorrect,
            Boolean evidenceCorrect, Boolean segmentCorrect) { }

    public Grade grade(QuestionDefinition definition, Answer answer) {
        Set<String> allowed = switch (definition.type()) {
            case WORD_ASSEMBLY, SENTENCE_ORDER, MATCHING -> Set.of("tileIds");
            case SINGLE_CHOICE -> Set.of("optionId");
            case TEXT_INPUT -> Set.of("text");
            case ERROR_CORRECTION -> Set.of("segmentId", "text");
            case READING_EVIDENCE -> Set.of("optionId", "evidenceId");
            case SELF_RECORDING -> Set.of("activityStatus");
        };
        validateShape(answer, allowed);
        Rules rules = definition.rules();
        return switch (definition.type()) {
            case SELF_RECORDING -> {
                require(answer.activityStatus() != null, "activityStatus", "Choose COMPLETED or SKIPPED.");
                yield new Grade(false, null, null, null, null);
            }
            case SINGLE_CHOICE -> {
                select(answer.optionId(), definition.prompt().options(), "optionId");
                boolean correct = rules.correctOptionIds().contains(answer.optionId());
                yield new Grade(true, correct, correct, null, null);
            }
            case TEXT_INPUT -> {
                requireText(answer.text());
                boolean correct = matches(answer.text(), rules);
                yield new Grade(true, correct, correct, null, null);
            }
            case WORD_ASSEMBLY -> {
                validateTiles(answer.tileIds(), definition.prompt().tiles());
                Map<String, String> text = new LinkedHashMap<>();
                definition.prompt().tiles().forEach(part -> text.put(part.id(), part.text()));
                String word = answer.tileIds().stream().map(text::get).reduce("", String::concat);
                boolean correct = matches(word, rules);
                yield new Grade(true, correct, correct, null, null);
            }
            case SENTENCE_ORDER -> {
                validateTiles(answer.tileIds(), definition.prompt().tiles());
                // Two tiles can carry the same word; swapping them still gives the same sentence.
                Map<String, String> text = new LinkedHashMap<>();
                definition.prompt().tiles().forEach(part -> text.put(part.id(), part.text()));
                List<String> words = answer.tileIds().stream().map(text::get).toList();
                boolean correct = rules.acceptedOrders().stream().anyMatch(order -> order.stream().map(text::get).toList().equals(words));
                yield new Grade(true, correct, correct, null, null);
            }
            case MATCHING -> {
                validateTiles(answer.tileIds(), definition.prompt().options());
                boolean correct = rules.acceptedOrders().contains(answer.tileIds());
                yield new Grade(true, correct, correct, null, null);
            }
            case ERROR_CORRECTION -> {
                select(answer.segmentId(), definition.prompt().errorSegments(), "segmentId");
                requireText(answer.text());
                boolean segment = rules.errorSegmentId().equals(answer.segmentId());
                boolean replacement = matches(answer.text(), rules);
                yield new Grade(true, segment && replacement, replacement, null, segment);
            }
            case READING_EVIDENCE -> {
                select(answer.optionId(), definition.prompt().options(), "optionId");
                select(answer.evidenceId(), definition.prompt().sentences(), "evidenceId");
                boolean option = rules.correctOptionIds().contains(answer.optionId());
                boolean evidence = rules.correctEvidenceIds().contains(answer.evidenceId());
                yield new Grade(true, option && evidence, option, evidence, null);
            }
        };
    }

    private void validateShape(Answer answer, Set<String> allowed) {
        Map<String, Boolean> present = Map.of("optionId", answer.optionId() != null, "text", answer.text() != null,
                "tileIds", !answer.tileIds().isEmpty(), "segmentId", answer.segmentId() != null,
                "evidenceId", answer.evidenceId() != null, "activityStatus", answer.activityStatus() != null);
        present.forEach((field, exists) -> require(!exists || allowed.contains(field), field,
                "This field does not apply to the current question type."));
    }

    private void requireText(String text) {
        require(text != null && !text.isBlank(), "text", "Enter an answer before submitting.");
    }

    private void select(String id, List<Part> parts, String field) {
        require(id != null && parts.stream().anyMatch(part -> part.id().equals(id)), field,
                "Choose one of the displayed values.");
    }

    private void validateTiles(List<String> selected, List<Part> available) {
        Set<String> ids = new HashSet<>();
        available.forEach(part -> ids.add(part.id()));
        require(selected.size() == available.size() && new HashSet<>(selected).size() == selected.size()
                && ids.containsAll(selected), "tileIds", "Use every displayed tile exactly once.");
    }

    private boolean matches(String text, Rules rules) {
        String normalized = normalize(text, rules);
        return rules.acceptedText().stream().anyMatch(candidate -> normalize(candidate, rules).equals(normalized));
    }

    private String normalize(String text, Rules rules) {
        String result = text.replace('\u2019', '\'').replace('\u2018', '\'').strip().replaceAll("\\s+", " ");
        if (!rules.caseSensitive()) { result = result.toLowerCase(Locale.ROOT); }
        if (rules.ignoreTerminalPunctuation()) { result = result.replaceFirst("[.!?]+$", "").stripTrailing(); }
        return result;
    }

    private void require(boolean valid, String field, String message) {
        if (!valid) { throw LearningProblem.invalid("answer." + field, message); }
    }
}
