package com.learningenglish.review;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import com.learningenglish.testing.ReviewMatchSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ReviewFlowIT extends ReviewMatchSupport {
    @Autowired private ReviewSessionService service;
    @Autowired private ReviewInboxService inbox;
    @Autowired private ReviewItemRepository items;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private LearningService learning;

    @Test void ac0301SourcesDeduplicateKnowledgeButKeepEveryDistinctSourceEvent() throws Exception {
        var q = seed("source-" + UUID.randomUUID());
        var first = items.findByAccountIdAndKnowledgeKey(owner, q.getKnowledgeKey()).orElseThrow();
        var source = new MistakeSource(q.getKnowledgeKey(), q.getKnowledgeTitle(), q.getArea(), q.getLevel(), null, q.getId(),
                UUID.randomUUID(), now.get(), ReviewSource.TELEGRAM, null, null);
        new TransactionTemplate(transactions).executeWithoutResult(status -> { inbox.recordMistake(owner, source); inbox.recordMistake(owner, source); });
        assertThat(items.findByAccountIdAndKnowledgeKey(owner, q.getKnowledgeKey()).orElseThrow().getWrongCount()).isEqualTo(2);
        mvc.perform(get("/api/review/items/{id}/history", first.getId()).with(learner(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[0].prompt.instruction").isNotEmpty());
        mvc.perform(get("/api/review/items/{id}/history", first.getId()).with(learner(account()))).andExpect(status().isNotFound());
    }
    @Test void ac0303PrefersAnotherApprovedVariantAndAcceptsItsOwnAnswer() {
        String knowledge = "variants-" + UUID.randomUUID();
        var original = seed(knowledge);
        var base = LearningFixtures.text();
        var variant = new QuestionDefinition(base.type(), base.prompt(),
                new QuestionDefinition.Rules(List.of("made"), null, null, null, null, false, false),
                "Past tense make -> made.", "We finally made a decision yesterday.", null);
        var next = fixtures.question(original.getArea(), original.getLevel(), variant, knowledge);
        var session = service.start(owner, start());
        assertThat(session.currentQuestion().questionVersionId()).isEqualTo(next.getId());
        assertThat(service.submit(owner, session.id(), 1, submit("made")).correct()).isTrue();
    }
    @Test void ac0304CorrectIndependentReviewHidesItemUntilTheNewDueDate() throws Exception {
        seed("schedule-" + UUID.randomUUID());
        var session = service.start(owner, start());
        var result = service.submit(owner, session.id(), 1, submit("make"));
        assertThat(result.nextDueAt()).isEqualTo(now.get().plus(Duration.ofDays(1)));
        assertThat(inbox.summary(owner).dueItems()).isZero();
        assertThat(inbox.summary(owner).state()).isEqualTo("NOT_DUE");
        assertThat(inbox.summary(owner).nextDueAt()).isEqualTo(result.nextDueAt());
        assertThatThrownBy(() -> service.start(owner, start())).isInstanceOf(LearningProblem.class).extracting("code").isEqualTo("NO_DUE_ITEMS");
        now.set(result.nextDueAt());
        assertThat(inbox.summary(owner).dueItems()).isEqualTo(1);
    }
    @Test void ac0305ThreeReviewOutcomesAndReplayPreserveExactScheduleAndSummary() throws Exception {
        var base = LearningFixtures.text();
        for (int i = 0; i < 3; i++) {
            String key = "three-" + i + "-" + UUID.randomUUID();
            var hinted = new QuestionDefinition(base.type(), base.prompt(), base.rules(), base.explanation(), base.example(), null, "Think of the collocation.");
            seed(key, hinted);
        }
        var session = service.start(owner, start());
        var independent = service.submit(owner, session.id(), 1, submit("make"));
        service.hint(owner, session.id(), 2);
        var request = submit("make");
        var assisted = service.submit(owner, session.id(), 2, request);
        assertThat(service.resume(owner).currentQuestion().position()).isEqualTo(3);
        var wrong = service.submit(owner, session.id(), 3, submit("do"));
        assertThat(independent.nextDueAt()).isAfter(assisted.nextDueAt());
        assertThat(assisted.nextDueAt()).isAfter(wrong.nextDueAt());
        assertThat(service.submit(owner, session.id(), 2, request)).isEqualTo(assisted);
        var summary = service.result(owner, session.id());
        assertThat(summary.reviewedItems()).isEqualTo(3);
        assertThat(summary.independentCorrect()).isEqualTo(1);
        assertThat(summary.assistedCorrect()).isEqualTo(1);
        assertThat(summary.wrong()).isEqualTo(1);
        assertThat(summary.prompts()).extracting(ReviewDtos.AnsweredPrompt::position).containsExactly(1, 2, 3);
        assertThat(summary.prompts()).allSatisfy(value -> assertThat(value.prompt()).isNotNull());
    }
    @Test void hintUsageIsRecordedByServerAndCannotBeChangedAfterSubmitting() throws Exception {
        var base = LearningFixtures.text();
        seed("hint-" + UUID.randomUUID(), new QuestionDefinition(base.type(), base.prompt(), base.rules(), base.explanation(), null, null, "Use make."));
        var session = service.start(owner, start());
        mvc.perform(post("/api/review/sessions/{id}/questions/1/hint", session.id()).with(learner(owner)).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hintUsed").value(true));
        var result = service.submit(owner, session.id(), 1, submit("make"));
        assertThat(result.outcome()).isEqualTo(ReviewOutcome.ASSISTED_CORRECT);
        assertThat(result.hintUsed()).isTrue();
        assertThatThrownBy(() -> service.hint(owner, session.id(), 1)).isInstanceOf(LearningProblem.class);
    }
    @Test void sameRequestWithChangedAnswerConflictsAndDoesNotAppendHistory() {
        seed("retry-" + UUID.randomUUID());
        var session = service.start(owner, start());
        var request = submit("make");
        service.submit(owner, session.id(), 1, request);
        assertThatThrownBy(() -> service.submit(owner, session.id(), 1,
                new ReviewDtos.SubmitRequest(request.requestId(), text("do")))).isInstanceOf(LearningProblem.class);
        assertThat(service.get(owner, session.id()).answers()).hasSize(1);
    }
    @Test void emptyStatesOnboardingOwnershipAndCsrfAreEnforced() throws Exception {
        assertThat(inbox.summary(owner).state()).isEqualTo("NO_HISTORY");
        seed("private-" + UUID.randomUUID());
        var session = service.start(owner, start());
        mvc.perform(get("/api/review/sessions/{id}", session.id()).with(learner(account()))).andExpect(status().isNotFound());
        mvc.perform(post("/api/review/sessions").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(start()))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/review/summary")).andExpect(status().isUnauthorized());
    }
    @Test void newMistakeBeforeNextDueResetsItemToDueWithoutCreatingAnotherItem() {
        var q = seed("again-" + UUID.randomUUID());
        var session = service.start(owner, start());
        service.submit(owner, session.id(), 1, submit("make"));
        assertThat(inbox.summary(owner).dueItems()).isZero();
        record(q, UUID.randomUUID());
        assertThat(inbox.summary(owner).totalItems()).isEqualTo(1);
        assertThat(inbox.summary(owner).dueItems()).isEqualTo(1);
    }
    @Test void webMistakeAndTrustedTelegramEventShareHistoryAndKnowledge() {
        String knowledge = "web-telegram-" + UUID.randomUUID();
        var q = fixtures.question(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.text(), knowledge);
        var lesson = fixtures.lesson(StudyArea.VOCABULARY, EnglishLevel.B2, "wt-" + UUID.randomUUID(), List.of(q));
        long attempt = learning.start(owner, lesson.getId(), UUID.randomUUID()).id();
        learning.submit(owner, attempt, 1, new LearningDtos.SubmitRequest(UUID.randomUUID(), text("do")));
        record(q, UUID.randomUUID());
        var item = items.findByAccountIdAndKnowledgeKey(owner, knowledge).orElseThrow();
        var history = inbox.history(owner, item.getId(), 0, 20);
        assertThat(history.totalElements()).isEqualTo(2);
        assertThat(history.items().stream().map(ReviewInboxService.History::source))
                .containsExactlyInAnyOrder(ReviewSource.WEB_LESSON, ReviewSource.TELEGRAM);
    }
    @Test void dueFiltersAndPinnedResumeDoNotRescheduleUnansweredItems() {
        seed("fixed-1-" + UUID.randomUUID()); seed("fixed-2-" + UUID.randomUUID());
        var request = new ReviewDtos.StartRequest(UUID.randomUUID(), 1, StudyArea.VOCABULARY, EnglishLevel.B2);
        var first = service.start(owner, request);
        assertThat(first.totalCount()).isEqualTo(1);
        assertThat(service.start(owner, request).id()).isEqualTo(first.id());
        assertThat(inbox.summary(owner).dueItems()).isEqualTo(2);
        service.submit(owner, first.id(), 1, submit("make"));
        assertThat(inbox.summary(owner).dueItems()).isEqualTo(1);
    }
    @Test void simultaneousReviewReplayAppendsOnlyOneResultAndOneScheduleUpdate() throws Exception {
        var q = seed("parallel-" + UUID.randomUUID());
        var session = service.start(owner, start());
        var request = submit("make");
        var results = parallel(() -> service.submit(owner, session.id(), 1, request),
                () -> service.submit(owner, session.id(), 1, request));
        assertThat(results.get(0)).isEqualTo(results.get(1));
        assertThat(service.get(owner, session.id()).answers()).hasSize(1);
        var item = items.findByAccountIdAndKnowledgeKey(owner, q.getKnowledgeKey()).orElseThrow();
        assertThat(inbox.history(owner, item.getId(), 0, 20).totalElements()).isEqualTo(2);
    }
    private QuestionVersion seed(String knowledge) { return seed(knowledge, LearningFixtures.text()); }
    private QuestionVersion seed(String knowledge, QuestionDefinition definition) {
        var q = fixtures.question(StudyArea.VOCABULARY, EnglishLevel.B2, definition, knowledge);
        record(q, UUID.randomUUID()); return q;
    }
    private void record(QuestionVersion q, UUID event) {
        new TransactionTemplate(transactions).executeWithoutResult(status -> inbox.recordMistake(owner,
                new MistakeSource(q.getKnowledgeKey(), q.getKnowledgeTitle(), q.getArea(), q.getLevel(), null, q.getId(), event,
                        now.get(), ReviewSource.TELEGRAM, text("do"), null)));
    }
    private ReviewDtos.StartRequest start() { return new ReviewDtos.StartRequest(UUID.randomUUID(), 20, null, null); }
    private ReviewDtos.SubmitRequest submit(String value) { return new ReviewDtos.SubmitRequest(UUID.randomUUID(), text(value)); }
    private LearningDtos.Answer text(String value) { return new LearningDtos.Answer(null, value, null, null, null, null); }
}
