package com.learningenglish.learning;

import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.*;
import com.learningenglish.learning.LearningDtos.*;
import com.learningenglish.shared.error.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest @ActiveProfiles("test") @Transactional
class LearningGuideIT {
    @Autowired private LearningGuideService guide;
    @Autowired private LessonNoteService notes;
    @Autowired private LearningService learning;
    @Autowired private AccountService accounts;
    @Autowired private QuestionVersionRepository questions;
    @Autowired private LearningLessonRepository lessons;
    @Autowired private ObjectMapper mapper;
    private LearningFixtures fixtures;
    private UUID owner;

    @BeforeEach void setUp() { fixtures = new LearningFixtures(questions, lessons, mapper); owner = learner(EnglishLevel.C2); }

    private UUID learner(EnglishLevel level) {
        UUID id = accounts.register(new RegistrationRequest(UUID.randomUUID() + "@example.com", "test-guide-password")).id();
        accounts.replaceLearningPreferences(id, new LearningPreferencesRequest(level, Map.of()));
        return id;
    }
    private LearningLesson lesson(StudyArea area, String topic) {
        return fixtures.lesson(area, EnglishLevel.C2, topic, List.of(fixtures.question(area, EnglishLevel.C2, LearningFixtures.choice(), "guide-" + UUID.randomUUID())));
    }
    private void finish(LearningLesson lesson, String option) {
        var attempt = learning.start(owner, lesson.getId(), UUID.randomUUID());
        learning.submit(owner, attempt.id(), 1, new SubmitRequest(UUID.randomUUID(), new Answer(option, null, null, null, null, null)));
    }

    @Test void topicsSummariseOnlyTheCallersNewestResults() {
        String topic = "topic-" + UUID.randomUUID();
        var first = lesson(StudyArea.GRAMMAR, topic); lesson(StudyArea.GRAMMAR, topic);
        finish(first, "b"); finish(first, "a");
        var mine = guide.topics(owner, StudyArea.GRAMMAR, null).topics().stream().filter(item -> item.key().equals(topic)).findFirst().orElseThrow();
        assertThat(mine).isEqualTo(new TopicProgress(topic, "Topic " + topic, 2, 1, false, 1, 1));
        var other = guide.topics(learner(EnglishLevel.B1), StudyArea.GRAMMAR, EnglishLevel.C2).topics().stream().filter(item -> item.key().equals(topic)).findFirst().orElseThrow();
        assertThat(other.completedLessons()).isZero();
    }

    @Test void recommendationsContinueReviewThenPractiseTheWeakTopic() {
        var weak = lesson(StudyArea.GRAMMAR, "weak-" + UUID.randomUUID());
        var untouched = lesson(StudyArea.GRAMMAR, weak.getTopicKey());
        var open = lesson(StudyArea.READING, "open-" + UUID.randomUUID());
        finish(weak, "b");
        var attempt = learning.start(owner, open.getId(), UUID.randomUUID());
        var items = guide.recommendations(owner).items();
        assertThat(items.get(0).kind()).isEqualTo(RecommendationKind.CONTINUE);
        assertThat(items.get(0).attemptId()).isEqualTo(attempt.id());
        assertThat(items).filteredOn(item -> item.kind() == RecommendationKind.PRACTISE_AGAIN).singleElement().satisfies(item -> {
            assertThat(item.lessonId()).isEqualTo(untouched.getId());
            assertThat(item.gradedAnswers()).isEqualTo(1);
            assertThat(item.correctAnswers()).isZero();
        });
        assertThat(items).hasSizeLessThanOrEqualTo(4);
    }

    @Test void aNewLearnerGetsUntouchedLessons() {
        lesson(StudyArea.LISTENING, "new-" + UUID.randomUUID());
        assertThat(guide.recommendations(owner).items()).isNotEmpty().allMatch(item -> item.kind() == RecommendationKind.NEXT && item.lastPractisedAt() == null);
    }

    @Test void notesBelongToOneLearnerAndBlankTextClearsThem() {
        UUID id = lesson(StudyArea.LISTENING, "notes").getId();
        assertThat(notes.get(owner, id).body()).isEmpty();
        notes.save(owner, id, "first"); notes.save(owner, id, "second\nline");
        assertThat(notes.get(owner, id).body()).isEqualTo("second\nline");
        assertThat(notes.get(learner(EnglishLevel.B1), id).body()).isEmpty();
        notes.save(owner, id, "  ");
        assertThat(notes.get(owner, id).updatedAt()).isNull();
        assertThatThrownBy(() -> notes.get(owner, UUID.randomUUID())).isInstanceOf(ResourceNotFoundException.class);
    }
}
