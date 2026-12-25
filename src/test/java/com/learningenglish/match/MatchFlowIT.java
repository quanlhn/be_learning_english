package com.learningenglish.match;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import com.learningenglish.review.*;
import com.learningenglish.testing.ReviewMatchSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MatchFlowIT extends ReviewMatchSupport {
    @Autowired private MatchService service;
    @Autowired private MatchRoomRepository rooms;
    @Autowired private MatchPlayerRepository players;
    @Autowired private MatchAnswerRepository answers;
    @Autowired private ReviewItemRepository reviewItems;
    @Autowired private ReviewInboxService inbox;
    @Autowired private ReviewSessionService reviewSessions;
    @Autowired private LearningService learning;
    @MockitoSpyBean private QuestionBank bank;
    @MockitoSpyBean private ReviewInboxService reviewSpy;
    private UUID other;
    private QuestionVersion first;
    private String knowledge;

    @BeforeEach void matchSetup() {
        other = account(); knowledge = "match-" + UUID.randomUUID();
        first = fixtures.question(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.choice(), knowledge);
        var second = fixtures.question(StudyArea.VOCABULARY, EnglishLevel.B2, LearningFixtures.choice(), "second-" + UUID.randomUUID());
        // Keep test selection independent of content created by other suites; grading/storage remain real.
        QuestionBank target = AopTestUtils.getUltimateTargetObject(bank);
        doReturn(List.of(bank.get(first.getId()))).when(target).matchQuestions(StudyArea.VOCABULARY, EnglishLevel.B2, 1);
        doReturn(List.of(bank.get(first.getId()), bank.get(second.getId()))).when(target).matchQuestions(StudyArea.VOCABULARY, EnglishLevel.B2, 2);
    }

    @Test void ac0401SameLeaderboardAndOnlyOwnMistakesAreExposed() throws Exception {
        var room = running(1);
        now.set(now.get().plusMillis(500));
        var receipt = service.submit(owner, room.id(), 1, answer("b"));
        mvc.perform(get("/api/matches/rooms/{id}", room.id()).with(learner(other))).andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString()).doesNotContain("correctOptionIds", "feedback", "answerJson"));
        end(room);
        var a = service.leaderboard(owner, room.id());
        var b = service.leaderboard(other, room.id());
        assertThat(a).isEqualTo(b);
        JsonNode rows = mapper.valueToTree(a).get("leaderboard");
        for (JsonNode row : rows) {
            assertThat(row.size()).isEqualTo(5);
            assertThat(row.has("answer")).isFalse(); assertThat(row.has("accountId")).isFalse();
        }
        assertThat(service.mistakes(owner, room.id()).mistakes().get(0).status()).isEqualTo("WRONG");
        assertThat(service.mistakes(other, room.id()).mistakes().get(0).status()).isEqualTo("SKIPPED");
        mvc.perform(get("/api/matches/rooms/{id}/players/{player}/mistakes", room.id(), room.selfPlayerId()).with(learner(other)))
                .andExpect(status().isNotFound());
        assertThat(reviewItems.findByAccountIdAndKnowledgeKey(owner, knowledge).orElseThrow().getWrongCount()).isEqualTo(1);
        assertThat(inbox.summary(other).totalItems()).isZero();
    }

    @Test void ac0402DuplicateLateAndReconnectCannotAddAnswersOrScore() {
        var room = running(1);
        var request = answer("a");
        now.set(now.get().plusSeconds(1));
        var original = service.submit(owner, room.id(), 1, request);
        var reconnect = service.join(owner, new MatchDtos.JoinRequest(room.code(), "Ignored rename"));
        assertThat(reconnect.selfPlayerId()).isEqualTo(room.selfPlayerId());
        assertThat(reconnect.ownSubmission()).isEqualTo(original);
        assertThat(service.submit(owner, room.id(), 1, request)).isEqualTo(original);
        assertThatThrownBy(() -> service.submit(owner, room.id(), 1, answer("a"))).isInstanceOf(LearningProblem.class);
        end(room);
        assertThatThrownBy(() -> service.submit(other, room.id(), 1, answer("a"))).isInstanceOf(LearningProblem.class);
        assertThat(service.submit(owner, room.id(), 1, request)).isEqualTo(original);
        assertThat(answers.findByRoomIdOrderByPositionAsc(room.id())).hasSize(1);
        assertThat(service.leaderboard(owner, room.id()).leaderboard().get(0).score()).isEqualTo(1);
    }

    @Test void leavingPassesHostRemovesEmptyRoomAndIsRefusedOnceStarted() throws Exception {
        var room = service.create(owner, create(1, 2));
        service.join(other, new MatchDtos.JoinRequest(room.code(), "Friend"));
        mvc.perform(post("/api/matches/rooms/{id}/leave", room.id()).with(learner(owner))).andExpect(status().isNoContent());
        var left = service.get(other, room.id());
        assertThat(left.host()).isTrue(); assertThat(left.players()).hasSize(1);
        mvc.perform(get("/api/matches/rooms/{id}", room.id()).with(learner(owner))).andExpect(status().isNotFound());
        service.leave(other, room.id());
        assertThat(rooms.findById(room.id())).isEmpty(); assertThat(players.findByRoomIdOrderByIdAsc(room.id())).isEmpty();
        var started = running(1);
        assertThatThrownBy(() -> service.leave(other, started.id())).isInstanceOf(LearningProblem.class).extracting("code").isEqualTo("ROOM_STARTED");
        assertThat(players.findByRoomIdOrderByIdAsc(started.id())).hasSize(2);
    }

    @Test void hostReadinessCapacityCodeAndConfigurationRulesAreEnforced() throws Exception {
        var room = service.create(owner, create(1, 2));
        assertThatThrownBy(() -> service.start(owner, room.id())).isInstanceOf(LearningProblem.class).extracting("code").isEqualTo("PLAYERS_NOT_READY");
        service.join(other, new MatchDtos.JoinRequest(room.code(), "Friend"));
        UUID third = account();
        assertThatThrownBy(() -> service.join(third, new MatchDtos.JoinRequest(room.code(), "Third")))
                .isInstanceOf(LearningProblem.class).extracting("code").isEqualTo("ROOM_FULL");
        mvc.perform(post("/api/matches/rooms/{id}/start", room.id()).with(learner(other)).with(csrf()))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("HOST_REQUIRED"));
        service.ready(owner, room.id(), true); service.ready(other, room.id(), true);
        var changed = service.configure(owner, room.id(), new MatchDtos.Config(StudyArea.VOCABULARY, EnglishLevel.B2, 1, 10, 2));
        assertThat(changed.players()).allMatch(player -> !player.ready());
        service.ready(owner, room.id(), true); service.ready(other, room.id(), true); service.start(owner, room.id());
        assertThatThrownBy(() -> service.join(third, new MatchDtos.JoinRequest(room.code(), "Third")))
                .isInstanceOf(LearningProblem.class).extracting("code").isEqualTo("ROOM_STARTED");
        assertThat(service.join(other, new MatchDtos.JoinRequest(room.code(), "Friend")).players()).hasSize(2);
        assertThatThrownBy(() -> service.join(third, new MatchDtos.JoinRequest("FFFFFFFFFFFFFFFF", "Third")))
                .isInstanceOf(com.learningenglish.shared.error.ResourceNotFoundException.class);
    }

    @Test void sharedTimelineRejectsAtDeadlineAndCountsOnlyTimeOfCorrectAnswers() {
        var room = running(2);
        var at = now.get();
        now.set(at.plusSeconds(2)); service.submit(owner, room.id(), 1, answer("b"));
        now.set(at.plusSeconds(5));
        assertThat(service.get(owner, room.id()).currentQuestion().position()).isEqualTo(2);
        assertThat(service.get(other, room.id()).currentQuestion()).isEqualTo(service.get(owner, room.id()).currentQuestion());
        assertThatThrownBy(() -> service.submit(other, room.id(), 1, answer("a")))
                .isInstanceOf(LearningProblem.class).extracting("code").isEqualTo("ANSWER_DEADLINE_PASSED");
        now.set(at.plusSeconds(6)); service.submit(owner, room.id(), 2, answer("a"));
        now.set(at.plusSeconds(10)); service.finalizeIfDue(room.id());
        var row = service.leaderboard(owner, room.id()).leaderboard().stream().filter(value -> value.displayName().equals("Host")).findFirst().orElseThrow();
        assertThat(row.correctAnswers()).isEqualTo(1);
        assertThat(row.correctTimeMillis()).isEqualTo(1000);
    }

    @Test void equalScoresAndTimesGiveSharedRankAndNoResultsAreExposedEarly() {
        var room = running(1);
        assertThatThrownBy(() -> service.leaderboard(owner, room.id())).isInstanceOf(LearningProblem.class);
        now.set(now.get().plusMillis(700));
        service.submit(owner, room.id(), 1, answer("a")); service.submit(other, room.id(), 1, answer("a"));
        end(room);
        assertThat(service.leaderboard(owner, room.id()).leaderboard()).allMatch(value -> value.rank() == 1 && value.score() == 1);
    }

    @Test void scheduledSweepFinalizesRoomWithoutConnectedPlayersAndIsIdempotent() {
        var room = running(1); service.submit(owner, room.id(), 1, answer("b"));
        now.set(rooms.findById(room.id()).orElseThrow().getEndsAt());
        var job = new MatchDeadlineJob(rooms, service, clock);
        job.finishElapsedRooms(); job.finishElapsedRooms();
        assertThat(rooms.findById(room.id()).orElseThrow().getStatus()).isEqualTo("FINISHED");
        assertThat(reviewItems.findByAccountIdAndKnowledgeKey(owner, knowledge).orElseThrow().getWrongCount()).isEqualTo(1);
    }

    @Test void failureDuringFinalizationRollsBackAllReviewWritesAndCanRetry() {
        var room = running(1); service.submit(owner, room.id(), 1, answer("b")); service.submit(other, room.id(), 1, answer("b"));
        now.set(rooms.findById(room.id()).orElseThrow().getEndsAt());
        ReviewInboxService target = AopTestUtils.getUltimateTargetObject(reviewSpy);
        doThrow(new IllegalStateException("Simulated queue failure")).when(target).recordMistake(eq(owner), any());
        assertThatThrownBy(() -> service.finalizeIfDue(room.id())).isInstanceOf(IllegalStateException.class);
        assertThat(rooms.findById(room.id()).orElseThrow().getStatus()).isEqualTo("RUNNING");
        assertThat(inbox.summary(owner).totalItems()).isZero(); assertThat(inbox.summary(other).totalItems()).isZero();
        doCallRealMethod().when(target).recordMistake(eq(owner), any());
        service.finalizeIfDue(room.id());
        assertThat(inbox.summary(owner).totalItems()).isEqualTo(1); assertThat(inbox.summary(other).totalItems()).isEqualTo(1);
    }

    @Test void ac0303WebAndMatchMistakesAggregateAndReviewUsesAnotherApprovedVariant() {
        var lesson = fixtures.lesson(StudyArea.VOCABULARY, EnglishLevel.B2, "source-" + UUID.randomUUID(), List.of(first));
        long attempt = learning.start(owner, lesson.getId(), UUID.randomUUID()).id();
        learning.submit(owner, attempt, 1, new LearningDtos.SubmitRequest(UUID.randomUUID(), option("b")));
        var room = running(1); service.submit(owner, room.id(), 1, answer("b")); end(room);
        var item = reviewItems.findByAccountIdAndKnowledgeKey(owner, knowledge).orElseThrow();
        assertThat(item.getWrongCount()).isEqualTo(2);
        assertThat(inbox.history(owner, item.getId(), 0, 20).items().stream().map(ReviewInboxService.History::source))
                .containsExactlyInAnyOrder(ReviewSource.WEB_LESSON, ReviewSource.QUICK_MATCH);
        var base = LearningFixtures.text();
        var variant = new QuestionDefinition(base.type(), base.prompt(), new QuestionDefinition.Rules(List.of("made"), null, null, null, null, false, false),
                "Use made in this past-tense example.", "We finally made a decision yesterday.", null);
        var alternative = fixtures.question(StudyArea.VOCABULARY, EnglishLevel.B2, variant, knowledge);
        var session = reviewSessions.start(owner, new ReviewDtos.StartRequest(UUID.randomUUID(), 20, null, null));
        assertThat(session.currentQuestion().questionVersionId()).isEqualTo(alternative.getId());
        var result = reviewSessions.submit(owner, session.id(), 1, new ReviewDtos.SubmitRequest(UUID.randomUUID(), new LearningDtos.Answer(null, "made", null, null, null, null)));
        assertThat(result.correct()).isTrue(); assertThat(inbox.summary(owner).dueItems()).isZero();
    }

    @Test void outsidersCsrfAndRequestKeyReuseAreRejected() throws Exception {
        var request = create(1, 2);
        var room = service.create(owner, request);
        assertThat(service.create(owner, request).id()).isEqualTo(room.id());
        assertThatThrownBy(() -> service.create(owner, new MatchDtos.CreateRequest(request.requestId(), "Changed", request.config())))
                .isInstanceOf(LearningProblem.class);
        mvc.perform(get("/api/matches/rooms/{id}", room.id()).with(learner(other))).andExpect(status().isNotFound());
        mvc.perform(get("/api/matches/rooms/{id}/leaderboard", room.id()).with(learner(other))).andExpect(status().isNotFound());
        mvc.perform(get("/api/matches/rooms/{id}", room.id())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/matches/rooms").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(create(1, 2)))).andExpect(status().isUnauthorized());
    }
    @Test void simultaneousAnswerReplayAndRoomCreationKeepSingleRows() throws Exception {
        var creation = create(1, 2);
        var created = parallel(() -> service.create(owner, creation), () -> service.create(owner, creation));
        assertThat(created.get(0).id()).isEqualTo(created.get(1).id());
        var room = created.get(0);
        service.join(other, new MatchDtos.JoinRequest(room.code(), "Friend"));
        service.ready(owner, room.id(), true); service.ready(other, room.id(), true); service.start(owner, room.id());
        var request = answer("b");
        var result = parallel(() -> service.submit(owner, room.id(), 1, request), () -> service.submit(owner, room.id(), 1, request));
        assertThat(result.get(0)).isEqualTo(result.get(1));
        assertThat(answers.findByRoomIdOrderByPositionAsc(room.id())).hasSize(1);
        end(room);
        assertThat(reviewItems.findByAccountIdAndKnowledgeKey(owner, knowledge).orElseThrow().getWrongCount()).isEqualTo(1);
    }
    @Test void concurrentJoinsCannotExceedRoomCapacity() throws Exception {
        var room = service.create(owner, create(1, 2));
        UUID third = account();
        java.util.concurrent.Callable<Boolean> joinA = () -> tryJoin(other, room);
        java.util.concurrent.Callable<Boolean> joinB = () -> tryJoin(third, room);
        assertThat(parallel(joinA, joinB)).containsExactlyInAnyOrder(true, false);
        assertThat(players.findByRoomIdOrderByIdAsc(room.id())).hasSize(2);
    }
    @Test void simultaneousRoomFinalizationsUseConsistentOwnerLockOrder() throws Exception {
        var one = running(1);
        var two = service.create(other, create(1, 2));
        service.join(owner, new MatchDtos.JoinRequest(two.code(), "Other host"));
        service.ready(owner, two.id(), true); service.ready(other, two.id(), true); service.start(other, two.id());
        for (var room : List.of(one, two)) {
            service.submit(owner, room.id(), 1, answer("b")); service.submit(other, room.id(), 1, answer("b"));
        }
        now.set(rooms.findById(one.id()).orElseThrow().getEndsAt());
        parallel(() -> { service.finalizeIfDue(one.id()); return true; }, () -> { service.finalizeIfDue(two.id()); return true; });
        assertThat(reviewItems.findByAccountIdAndKnowledgeKey(owner, knowledge).orElseThrow().getWrongCount()).isEqualTo(2);
        assertThat(reviewItems.findByAccountIdAndKnowledgeKey(other, knowledge).orElseThrow().getWrongCount()).isEqualTo(2);
    }
    @Test void sharedQuestionBoundaryRejectsOldAnswersAndTimesOnlyTheCurrentQuestion() {
        var room = running(2);
        var before = service.get(owner, room.id());
        assertThat(before.currentQuestion().position()).isEqualTo(1);
        now.set(before.deadline());
        var a = service.get(owner, room.id());
        var b = service.get(other, room.id());
        assertThat(a.currentQuestion()).isEqualTo(b.currentQuestion());
        assertThat(a.currentQuestion().position()).isEqualTo(2);
        assertThat(a.deadline()).isEqualTo(before.deadline().plusSeconds(5));
        assertThatThrownBy(() -> service.submit(owner, room.id(), 1, answer("a")))
                .isInstanceOf(LearningProblem.class).extracting("code").isEqualTo("ANSWER_DEADLINE_PASSED");
        now.set(now.get().plusSeconds(1));
        service.submit(owner, room.id(), 2, answer("a")); end(room);
        assertThat(service.leaderboard(owner, room.id()).leaderboard().get(0).correctTimeMillis()).isEqualTo(1000);
        assertThat(service.mistakes(owner, room.id()).mistakes().get(0).status()).isEqualTo("SKIPPED");
    }
    @Test void aQuestionEndsSoonAfterEverybodyAnsweredAndTimesStayFair() {
        var room = running(2); var opened = room.questionOpenedAt();
        now.set(opened.plusMillis(1000)); service.submit(owner, room.id(), 1, answer("a"));
        var waiting = service.get(owner, room.id());
        assertThat(waiting.answeredPlayers()).isEqualTo(1); assertThat(waiting.deadline()).isEqualTo(opened.plusSeconds(5));
        now.set(opened.plusMillis(1500)); var last = answer("a"); var receipt = service.submit(other, room.id(), 1, last);
        assertThat(service.get(owner, room.id()).deadline()).isEqualTo(opened.plusMillis(3500));
        // The same request again must not move the clock a second time.
        assertThat(service.submit(other, room.id(), 1, last)).isEqualTo(receipt);
        now.set(opened.plusMillis(3500)); var next = service.get(other, room.id());
        assertThat(next.currentQuestion().position()).isEqualTo(2); assertThat(next.answeredPlayers()).isZero(); assertThat(next.deadline()).isEqualTo(opened.plusMillis(8500));
        // Less than the pause is left, so the deadline stays.
        now.set(opened.plusMillis(7500)); service.submit(owner, room.id(), 2, answer("a")); service.submit(other, room.id(), 2, answer("b"));
        assertThat(service.get(owner, room.id()).deadline()).isEqualTo(opened.plusMillis(8500));
        now.set(opened.plusMillis(8500));
        assertThat(service.leaderboard(owner, room.id()).leaderboard().get(0).correctTimeMillis()).isEqualTo(5000);
    }
    private boolean tryJoin(UUID who, MatchDtos.Room room) {
        try { service.join(who, new MatchDtos.JoinRequest(room.code(), "Player")); return true; }
        catch (LearningProblem problem) { assertThat(problem.getCode()).isEqualTo("ROOM_FULL"); return false; }
    }
    private MatchDtos.Room running(int count) {
        var room = service.create(owner, create(count, 2)); service.join(other, new MatchDtos.JoinRequest(room.code(), "Friend"));
        service.ready(owner, room.id(), true); service.ready(other, room.id(), true); return service.start(owner, room.id());
    }
    private MatchDtos.CreateRequest create(int count, int capacity) {
        return new MatchDtos.CreateRequest(UUID.randomUUID(), "Host", new MatchDtos.Config(StudyArea.VOCABULARY, EnglishLevel.B2, count, 5, capacity));
    }
    private MatchDtos.SubmitRequest answer(String option) { return new MatchDtos.SubmitRequest(UUID.randomUUID(), option(option)); }
    private LearningDtos.Answer option(String value) { return new LearningDtos.Answer(value, null, null, null, null, null); }
    private void end(MatchDtos.Room room) { now.set(rooms.findById(room.id()).orElseThrow().getEndsAt()); service.finalizeIfDue(room.id()); }
}
