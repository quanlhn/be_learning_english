package com.learningenglish.vocabulary;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.learningenglish.account.EnglishLevel;
import com.learningenglish.learning.QuestionDefinition;
import com.learningenglish.learning.QuestionDefinition.Part;
import com.learningenglish.learning.QuestionType;
import org.springframework.stereotype.Component;

/** Deterministic templates only: no invented examples, CEFR certification or automatic semantic approval. */
@Component
public class VocabularyLessonGenerator {
    public static final String VERSION = "choice-vi-v1";
    public record Specification(EnglishLevel level, UUID topicId, int limit, int lessonSize) {
        public Specification {
            if (level == null || limit < 1 || limit > 5000 || lessonSize < 1 || lessonSize > 50) {
                throw new IllegalArgumentException("Specify a level, limit 1..5000 and lessonSize 1..50.");
            }
        }
    }
    public record Source(String file, String sha256, String importerVersion, int record, String license, List<String> notes) {
        public Source { notes = List.copyOf(notes); }
    }
    public record Word(UUID contextId, UUID senseId, UUID entryId, UUID topicId, String topic,
            EnglishLevel level, String headword, String partOfSpeech, String meaningVi,
            String reviewStatus, List<Source> sources) {
        public Word { sources = List.copyOf(sources); }
    }
    public record DraftQuestion(Word target, List<Word> distractors, QuestionDefinition definition, List<String> reviewFlags) {
        public DraftQuestion { distractors = List.copyOf(distractors); reviewFlags = List.copyOf(reviewFlags); }
    }
    public record DraftLesson(UUID topicId, String topic, String title, List<DraftQuestion> questions) {
        public DraftLesson { questions = List.copyOf(questions); }
    }
    public record Skipped(UUID contextId, String reason) { }
    public record Plan(String generatorVersion, Specification specification, int availableContexts,
            List<DraftLesson> lessons, List<Skipped> skipped) {
        public Plan { lessons = List.copyOf(lessons); skipped = List.copyOf(skipped); }
        public int questionCount() { return lessons.stream().mapToInt(lesson -> lesson.questions().size()).sum(); }
    }

    public Plan plan(Specification specification, List<Word> vocabulary) {
        var ordered = vocabulary.stream().sorted(Comparator.comparing((Word w) -> VocabularyCsvNormalizer.lookup(w.topic()))
                .thenComparing(w -> VocabularyCsvNormalizer.lookup(w.headword())).thenComparing(Word::headword)
                .thenComparing(w -> w.contextId().toString())).toList();
        var targets = ordered.stream().filter(w -> w.level() == specification.level()
                && (specification.topicId() == null || specification.topicId().equals(w.topicId()))).toList();
        var groups = new LinkedHashMap<UUID, List<DraftQuestion>>();
        var skipped = new ArrayList<Skipped>();
        var selectedSenses = new HashSet<UUID>();
        int selected = 0;
        for (Word target : targets) {
            if (selected == specification.limit()) { break; }
            if (selectedSenses.contains(target.senseId())) { skipped.add(new Skipped(target.contextId(), "DUPLICATE_KNOWLEDGE")); continue; }
            if (!eligible(target)) { skipped.add(new Skipped(target.contextId(), "AMBIGUOUS_SOURCE_STRUCTURE")); continue; }
            var acceptedMeanings = ordered.stream().filter(w -> sameWord(target, w)).map(Word::meaningVi).toList();
            var distractors = new ArrayList<Word>();
            var seenEntries = new HashSet<UUID>();
            for (Word other : ordered) {
                if (other.level() != target.level() || !other.topicId().equals(target.topicId())
                        || !other.partOfSpeech().equals(target.partOfSpeech()) || sameWord(target, other)
                        || !eligible(other) || seenEntries.contains(other.entryId())
                        || acceptedMeanings.stream().anyMatch(meaning -> overlaps(meaning, other.meaningVi()))
                        || distractors.stream().anyMatch(chosen -> overlaps(chosen.meaningVi(), other.meaningVi()))) { continue; }
                distractors.add(other); seenEntries.add(other.entryId());
                if (distractors.size() == 3) { break; }
            }
            if (distractors.size() != 3) { skipped.add(new Skipped(target.contextId(), "INSUFFICIENT_DISTINCT_DISTRACTORS")); continue; }
            var flags = new ArrayList<String>();
            flags.add("MANUAL_SEMANTIC_AND_CEFR_REVIEW_REQUIRED");
            if (!"APPROVED".equals(target.reviewStatus()) || distractors.stream().anyMatch(w -> !"APPROVED".equals(w.reviewStatus()))) {
                flags.add("UNREVIEWED_SOURCE");
            }
            if (java.util.stream.Stream.concat(java.util.stream.Stream.of(target), distractors.stream())
                    .anyMatch(w -> w.sources().isEmpty() || w.sources().stream().anyMatch(s -> "UNVERIFIED".equals(s.license())))) {
                flags.add("SOURCE_LICENSE_REVIEW_REQUIRED");
            }
            groups.computeIfAbsent(target.topicId(), ignored -> new ArrayList<>())
                    .add(new DraftQuestion(target, distractors, definition(target, distractors), flags));
            selectedSenses.add(target.senseId()); selected++;
        }
        var lessons = new ArrayList<DraftLesson>();
        for (var group : groups.entrySet()) {
            var questions = group.getValue();
            String topic = questions.get(0).target().topic();
            for (int start = 0; start < questions.size(); start += specification.lessonSize()) {
                String title = "Từ vựng " + specification.level() + ": " + shorten(topic, 120) + " · " + (start / specification.lessonSize() + 1);
                lessons.add(new DraftLesson(group.getKey(), topic, title,
                        questions.subList(start, Math.min(start + specification.lessonSize(), questions.size()))));
            }
        }
        return new Plan(VERSION, specification, targets.size(), lessons, skipped);
    }

    private boolean eligible(Word word) {
        return word.headword().matches("[\\p{L}][\\p{L}\\p{M} '\u2019-]{0,99}") && !word.partOfSpeech().contains(",")
                && !word.meaningVi().isBlank() && word.meaningVi().length() <= 250
                && !word.meaningVi().matches("(?s).*[()/].*")
                && word.sources().stream().flatMap(source -> source.notes().stream()).noneMatch(note -> note.contains("REQUIRE_REVIEW"));
    }

    private boolean sameWord(Word a, Word b) {
        return a.entryId().equals(b.entryId()) || VocabularyCsvNormalizer.lookup(a.headword()).equals(VocabularyCsvNormalizer.lookup(b.headword()));
    }

    private boolean overlaps(String a, String b) {
        String left = VocabularyCsvNormalizer.lookup(a), right = VocabularyCsvNormalizer.lookup(b);
        if (left.contains(right) || right.contains(left)) { return true; }
        Set<String> pieces = new HashSet<>(List.of(left.split("\\s*[,;]\\s*")));
        return java.util.Arrays.stream(right.split("\\s*[,;]\\s*")).anyMatch(pieces::contains);
    }

    private QuestionDefinition definition(Word target, List<Word> distractors) {
        var choices = new ArrayList<Word>(); choices.add(target); choices.addAll(distractors);
        java.util.Collections.rotate(choices, Math.floorMod(target.contextId().hashCode(), 4));
        var options = new ArrayList<Part>(); String correct = null;
        for (int i = 0; i < choices.size(); i++) {
            String id = "option-" + (i + 1);
            options.add(new Part(id, choices.get(i).meaningVi()));
            if (choices.get(i) == target) { correct = id; }
        }
        return new QuestionDefinition(QuestionType.SINGLE_CHOICE,
                new QuestionDefinition.Prompt("Chọn nghĩa tiếng Việt phù hợp của từ/cụm từ.", target.headword(),
                        "Chủ đề: " + target.topic() + (target.partOfSpeech().equals("unknown") ? "" : " · Từ loại: " + target.partOfSpeech()),
                        options, List.of(), List.of(), List.of(), null),
                new QuestionDefinition.Rules(List.of(), List.of(correct), List.of(), List.of(), null, false, false),
                target.headword() + ": " + target.meaningVi(), null, null);
    }

    public static String shorten(String text, int length) {
        return text.codePointCount(0, text.length()) <= length ? text : text.substring(0, text.offsetByCodePoints(0, length));
    }
}
