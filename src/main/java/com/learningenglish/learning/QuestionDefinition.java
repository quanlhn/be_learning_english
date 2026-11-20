package com.learningenglish.learning;

import java.util.List;

/** Trusted, reviewed content format. Never serialize this private answer key as a question response. */
public record QuestionDefinition(QuestionType type, Prompt prompt, Rules rules,
        String explanation, String example, String transcript, String hint) {

    public QuestionDefinition(QuestionType type, Prompt prompt, Rules rules, String explanation, String example, String transcript) {
        this(type, prompt, rules, explanation, example, transcript, null);
    }

    public record Part(String id, String text) { }

    public record Prompt(String instruction, String text, String context, List<Part> options,
            List<Part> tiles, List<Part> sentences, List<Part> errorSegments, String audioUrl) {
        public Prompt {
            options = copy(options);
            tiles = copy(tiles);
            sentences = copy(sentences);
            errorSegments = copy(errorSegments);
        }
    }

    public record Rules(List<String> acceptedText, List<String> correctOptionIds,
            List<List<String>> acceptedOrders, List<String> correctEvidenceIds,
            String errorSegmentId, boolean caseSensitive, boolean ignoreTerminalPunctuation) {
        public Rules {
            acceptedText = copy(acceptedText);
            correctOptionIds = copy(correctOptionIds);
            acceptedOrders = acceptedOrders == null ? List.of() : acceptedOrders.stream().map(List::copyOf).toList();
            correctEvidenceIds = copy(correctEvidenceIds);
        }
    }

    private static <T> List<T> copy(List<T> values) {
        return values == null ? List.of() : List.copyOf(values);
    }
}
