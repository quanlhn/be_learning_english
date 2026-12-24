package com.learningenglish.learning;

import java.util.List;
import java.util.UUID;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import com.learningenglish.learning.QuestionDefinition.*;

/** SRS-derived technical test content, never seeded automatically into production. */
public final class LearningFixtures {
    private final QuestionVersionRepository questions;
    private final LearningLessonRepository lessons;
    private final ObjectMapper mapper;

    public LearningFixtures(QuestionVersionRepository questions, LearningLessonRepository lessons, ObjectMapper mapper) {
        this.questions = questions; this.lessons = lessons; this.mapper = mapper;
    }

    public QuestionVersion question(StudyArea area, EnglishLevel level, QuestionDefinition definition, String knowledge) {
        return version("question-" + UUID.randomUUID(), 1, area, level, definition, knowledge, true);
    }

    public QuestionVersion version(String key, int revision, StudyArea area, EnglishLevel level,
            QuestionDefinition definition, String knowledge, boolean approved) {
        try {
            return questions.saveAndFlush(new QuestionVersion(key, revision, area, level, knowledge,
                    "Knowledge " + knowledge, approved, mapper.writeValueAsString(definition)));
        } catch (JsonProcessingException exception) { throw new IllegalStateException(exception); }
    }

    public LearningLesson lesson(StudyArea area, EnglishLevel level, String topic, List<QuestionVersion> versions) {
        return lessons.saveAndFlush(new LearningLesson("Lesson " + topic, "Mục tiêu bài học", "Example sentence.",
                topic, "Topic " + topic, area, level, true, versions.stream().map(QuestionVersion::getId).toList()));
    }

    public static Prompt prompt(String text, List<Part> options, List<Part> tiles, List<Part> sentences,
            List<Part> segments, String audio) {
        return new Prompt("Đọc yêu cầu và trả lời.", text, "English context.", options, tiles, sentences, segments, audio);
    }

    public static QuestionDefinition choice() {
        return new QuestionDefinition(QuestionType.SINGLE_CHOICE,
                prompt("Choose the correct answer.", List.of(new Part("a", "First choice"), new Part("b", "Second choice")),
                        null, null, null, null),
                new Rules(null, List.of("a"), null, null, null, false, false), "Approved explanation.", "Example.", null);
    }

    public static QuestionDefinition listening() {
        return new QuestionDefinition(QuestionType.SINGLE_CHOICE,
                prompt("What is the new departure time?", List.of(new Part("a", "8:50"), new Part("b", "8:15")),
                        null, null, null, "/media/test/departure.wav"),
                new Rules(null, List.of("a"), null, null, null, false, false),
                "The new departure time is 8:50.", "The train departs at 8:50.", "The departure has changed from 8:15 to 8:50.");
    }

    static QuestionDefinition word() {
        return new QuestionDefinition(QuestionType.WORD_ASSEMBLY,
                prompt("Ghép từ có nghĩa học tập.", null, List.of(new Part("d", "d"), new Part("y", "y"),
                        new Part("s", "s"), new Part("u", "u"), new Part("t", "t")), null, null, null),
                new Rules(List.of("study"), null, null, null, null, false, false), "Study means học tập.", "I study English.", null);
    }

    public static QuestionDefinition text() {
        return new QuestionDefinition(QuestionType.TEXT_INPUT,
                prompt("We need to ___ a decision today.", null, null, null, null, null),
                new Rules(List.of("make"), null, null, null, null, false, true),
                "Use the collocation make a decision.", "We need to make a decision today.", null);
    }

    public static QuestionDefinition matching() {
        return new QuestionDefinition(QuestionType.MATCHING, prompt("Nối 2 từ với nghĩa.", List.of(new Part("a", "con mèo"), new Part("b", "con chó")),
                List.of(new Part("1", "dog"), new Part("2", "cat")), null, null, null),
                new QuestionDefinition.Rules(null, null, List.of(List.of("b", "a")), null, null, false, false), "dog là con chó.", null, null);
    }

    static QuestionDefinition order() {
        return new QuestionDefinition(QuestionType.SENTENCE_ORDER,
                prompt("Xếp các thẻ thành câu.", null, List.of(new Part("left", "had left"),
                        new Part("arrived", "we arrived"), new Part("train", "The train"), new Part("before", "before")),
                        null, null, null),
                new Rules(List.of("The train had left before we arrived.", "Before we arrived, the train had left."), null,
                        List.of(List.of("train", "left", "before", "arrived"), List.of("before", "arrived", "train", "left")),
                        null, null, false, false), "Both approved clause orders are accepted.", "Past perfect example.", null);
    }

    static QuestionDefinition correction() {
        return new QuestionDefinition(QuestionType.ERROR_CORRECTION,
                prompt("She has lived here since three years.", null, null, null,
                        List.of(new Part("verb", "has lived"), new Part("since", "since")), null),
                new Rules(List.of("for"), null, null, null, "since", false, false),
                "Use for with a duration.", "She has lived here for three years.", null);
    }

    static QuestionDefinition evidence() {
        return new QuestionDefinition(QuestionType.READING_EVIDENCE,
                prompt("How does Mai travel?", List.of(new Part("a", "By train"), new Part("b", "By car")), null,
                        List.of(new Part("s1", "Mai takes the train to work."), new Part("s2", "She enjoys reading.")), null, null),
                new Rules(null, List.of("a"), null, List.of("s1"), null, false, false),
                "The first sentence supports the answer.", "Mai takes the train.", null);
    }

    public static QuestionDefinition recording() {
        return new QuestionDefinition(QuestionType.SELF_RECORDING,
                prompt("Nghe mẫu, thu rồi tự so sánh bản thu.", null, null, null, null, "/media/test/sample.wav"),
                null, null, null, null);
    }
}
