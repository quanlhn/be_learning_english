package com.learningenglish.learning;

import java.net.URI;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.StudyArea;
import com.learningenglish.learning.LearningDtos.SubmissionResult;
import com.learningenglish.learning.QuestionDefinition.Part;
import org.springframework.stereotype.Component;

@Component
public class QuestionCodec {
    private final ObjectMapper mapper;

    public QuestionCodec(ObjectMapper mapper) { this.mapper = mapper; }

    public QuestionDefinition question(QuestionVersion version) {
        try {
            check(version.isApproved() && version.getDefinitionJson().length() <= 65536);
            QuestionDefinition definition = mapper.readValue(version.getDefinitionJson(), QuestionDefinition.class);
            validate(definition, version.getArea());
            return definition;
        } catch (JsonProcessingException | IllegalArgumentException | NullPointerException exception) {
            throw unavailable();
        }
    }

    public String resultJson(SubmissionResult result) {
        try { return mapper.writeValueAsString(result); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Cannot persist learning result."); }
    }

    public SubmissionResult result(LearningSubmission submission) {
        try { return mapper.readValue(submission.getResultJson(), SubmissionResult.class); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Cannot read saved learning result."); }
    }

    public static LearningProblem unavailable() {
        return LearningProblem.conflict("CONTENT_UNAVAILABLE", "Reviewed content is unavailable or inconsistent.");
    }

    private void validate(QuestionDefinition definition, StudyArea area) {
        check(definition != null && definition.type() != null && definition.prompt() != null);
        var prompt = definition.prompt();
        check(text(prompt.instruction()) && text(prompt.text()));
        parts(prompt.options()); parts(prompt.tiles()); parts(prompt.sentences()); parts(prompt.errorSegments());
        if (prompt.audioUrl() != null) {
            URI uri = URI.create(prompt.audioUrl());
            check((prompt.audioUrl().startsWith("/") && !prompt.audioUrl().startsWith("//"))
                    || "https".equalsIgnoreCase(uri.getScheme()));
        }
        if (definition.type() == QuestionType.SELF_RECORDING) {
            check(area == StudyArea.PRONUNCIATION && text(prompt.audioUrl()));
            return;
        }
        check(text(definition.explanation()) && definition.rules() != null);
        var rules = definition.rules();
        if (area == StudyArea.LISTENING) { check(text(prompt.audioUrl()) && text(definition.transcript())); }
        switch (definition.type()) {
            case WORD_ASSEMBLY -> {
                check(area == StudyArea.VOCABULARY && !prompt.tiles().isEmpty());
                acceptedText(rules.acceptedText());
            }
            case TEXT_INPUT -> acceptedText(rules.acceptedText());
            case SENTENCE_ORDER -> {
                check(area == StudyArea.GRAMMAR && !prompt.tiles().isEmpty() && !rules.acceptedOrders().isEmpty());
                for (List<String> order : rules.acceptedOrders()) {
                    check(order.size() == prompt.tiles().size() && new HashSet<>(order).equals(ids(prompt.tiles()))
                            && new HashSet<>(order).size() == order.size());
                }
                acceptedText(rules.acceptedText());
            }
            case SINGLE_CHOICE -> check(!rules.correctOptionIds().isEmpty()
                    && ids(prompt.options()).containsAll(rules.correctOptionIds()));
            case ERROR_CORRECTION -> {
                check(area == StudyArea.GRAMMAR && ids(prompt.errorSegments()).contains(rules.errorSegmentId()));
                acceptedText(rules.acceptedText());
            }
            case READING_EVIDENCE -> check(area == StudyArea.READING && !rules.correctOptionIds().isEmpty()
                    && ids(prompt.options()).containsAll(rules.correctOptionIds()) && !rules.correctEvidenceIds().isEmpty()
                    && ids(prompt.sentences()).containsAll(rules.correctEvidenceIds()));
            default -> throw unavailable();
        }
    }

    private void parts(List<Part> values) {
        check(values.size() <= 50 && ids(values).size() == values.size());
        values.forEach(part -> check(part.id() != null && part.id().matches("[A-Za-z0-9_-]{1,80}") && text(part.text())));
    }

    private Set<String> ids(List<Part> values) {
        return values.stream().map(Part::id).collect(Collectors.toSet());
    }

    private void acceptedText(List<String> values) { check(!values.isEmpty() && values.stream().allMatch(this::text)); }
    private boolean text(String value) { return value != null && !value.isBlank(); }
    private void check(boolean valid) { if (!valid) { throw unavailable(); } }
}
