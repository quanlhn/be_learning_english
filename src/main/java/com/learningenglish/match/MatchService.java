package com.learningenglish.match;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.learningenglish.account.AccountService;
import com.learningenglish.learning.LearningProblem;
import com.learningenglish.learning.QuestionBank;
import com.learningenglish.review.MistakeSource;
import com.learningenglish.review.ReviewInboxService;
import com.learningenglish.review.ReviewSource;
import com.learningenglish.shared.error.ResourceNotFoundException;
import com.learningenglish.shared.json.SnapshotJson;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MatchService {
    static final Duration ALL_ANSWERED_PAUSE = Duration.ofSeconds(2);
    private final MatchRoomRepository rooms;
    private final MatchPlayerRepository players;
    private final MatchAnswerRepository answers;
    private final AccountService accounts;
    private final QuestionBank bank;
    private final ReviewInboxService review;
    private final MatchRanking ranking;
    private final SnapshotJson json;
    private final Clock clock;
    public MatchService(MatchRoomRepository rooms, MatchPlayerRepository players, MatchAnswerRepository answers,
            AccountService accounts, QuestionBank bank, ReviewInboxService review, MatchRanking ranking, SnapshotJson json, Clock clock) {
        this.rooms = rooms; this.players = players; this.answers = answers; this.accounts = accounts;
        this.bank = bank; this.review = review; this.ranking = ranking; this.json = json; this.clock = clock;
    }
    @Transactional
    public MatchDtos.Room create(UUID owner, MatchDtos.CreateRequest request) {
        configured(accounts.lockProfileForLearningWrite(owner));
        var old = rooms.findByHostIdAndRequestId(owner, request.requestId()).orElse(null);
        if (old != null) {
            if (!json.read(old.getRequestJson(), MatchDtos.CreateRequest.class).equals(request)) {
                throw conflict("REQUEST_ID_REUSED", "This room request ID has different settings.");
            }
            // Do not lock/reconcile an existing room while holding the creation owner lock.
            return view(old, owner);
        }
        var room = rooms.saveAndFlush(new MatchRoom(owner, request, json.write(request), clock.instant()));
        players.saveAndFlush(new MatchPlayer(room.getId(), owner, request.displayName()));
        return view(room, owner);
    }
    @Transactional
    public MatchDtos.Room join(UUID owner, MatchDtos.JoinRequest request) {
        var room = rooms.lockedByCode(request.code()).orElseThrow(() -> new ResourceNotFoundException("Room invitation code is invalid."));
        if (players.findByRoomIdAndAccountId(room.getId(), owner).isPresent()) {
            reconcile(room); return view(room, owner);
        }
        configured(accounts.getProfile(owner));
        waiting(room);
        if (players.findByRoomIdOrderByIdAsc(room.getId()).size() >= room.getMaxPlayers()) {
            throw conflict("ROOM_FULL", "The room has no available places.");
        }
        players.saveAndFlush(new MatchPlayer(room.getId(), owner, request.displayName()));
        return view(room, owner);
    }
    @Transactional
    public MatchDtos.Room get(UUID owner, UUID id) {
        var room = locked(id); member(room, owner); reconcile(room); return view(room, owner);
    }
    @Transactional
    public MatchDtos.Room configure(UUID owner, UUID id, MatchDtos.Config config) {
        var room = locked(id); host(room, owner); waiting(room);
        var joined = players.findByRoomIdOrderByIdAsc(id);
        if (config.maxPlayers() < joined.size()) { throw conflict("ROOM_CAPACITY", "Capacity cannot be lower than the joined player count."); }
        if (!room.config().equals(config)) { room.configure(config); joined.forEach(player -> player.setReady(false)); }
        return view(room, owner);
    }
    @Transactional
    public MatchDtos.Room ready(UUID owner, UUID id, boolean ready) {
        var room = locked(id); var player = member(room, owner); waiting(room); player.setReady(ready); return view(room, owner);
    }
    /** Only before the match starts: scores and mistakes of a started room must keep every player. */
    @Transactional
    public void leave(UUID owner, UUID id) {
        var room = locked(id); var player = member(room, owner); waiting(room);
        players.delete(player); players.flush();
        var remaining = players.findByRoomIdOrderByIdAsc(id);
        if (remaining.isEmpty()) { rooms.delete(room); return; }
        if (room.getHostId().equals(owner)) { room.transferHost(remaining.get(0).getAccountId()); }
    }
    @Transactional
    public MatchDtos.Room start(UUID owner, UUID id) {
        var room = locked(id); host(room, owner);
        if (!room.getStatus().equals("WAITING")) { reconcile(room); return view(room, owner); }
        var joined = players.findByRoomIdOrderByIdAsc(id);
        if (joined.size() < 2 || joined.stream().anyMatch(player -> !player.isReady())) {
            throw conflict("PLAYERS_NOT_READY", "At least two players and every joined player must be ready.");
        }
        var selected = bank.matchQuestions(room.getArea(), room.getLevel(), room.getQuestionCount());
        room.start(selected.stream().map(QuestionBank.ReviewedQuestion::id).toList(), clock.instant());
        return view(room, owner);
    }
    @Transactional
    public MatchDtos.Receipt submit(UUID owner, UUID id, int position, MatchDtos.SubmitRequest request) {
        var room = locked(id); member(room, owner);
        var existing = answers.findByRoomIdAndAccountIdAndRequestId(id, owner, request.requestId()).orElse(null);
        if (existing != null) {
            var original = json.read(existing.getAnswerJson(), MatchDtos.StoredAnswer.class);
            if (existing.getPosition() != position || !original.answer().equals(request.answer())) {
                throw conflict("REQUEST_ID_REUSED", "This request ID belongs to a different answer.");
            }
            return json.read(existing.getReceiptJson(), MatchDtos.Receipt.class);
        }
        Instant now = clock.instant();
        if (!room.getStatus().equals("RUNNING")) { throw conflict("MATCH_NOT_RUNNING", "The room is not accepting answers."); }
        if (!now.isBefore(room.getEndsAt())) { throw conflict("ANSWER_DEADLINE_PASSED", "The answer deadline has passed."); }
        int current = position(room, now);
        if (position < current) { throw conflict("ANSWER_DEADLINE_PASSED", "The answer deadline has passed."); }
        if (position != current) { throw conflict("QUESTION_NOT_CURRENT", "This is not the current shared question."); }
        if (answers.findByRoomIdAndAccountIdAndPosition(id, owner, position).isPresent()) {
            throw conflict("QUESTION_ALREADY_ANSWERED", "A valid answer is already saved for this question.");
        }
        UUID version = room.getQuestionVersionIds().get(position - 1);
        var evaluated = bank.evaluate(version, request.answer());
        if (!evaluated.grade().graded()) { throw conflict("CONTENT_UNAVAILABLE", "Match content must be scored."); }
        var receipt = new MatchDtos.Receipt(request.requestId(), id, position, now, true);
        long elapsed = Math.max(0, Duration.between(opened(room, position), now).toMillis());
        answers.saveAndFlush(new MatchAnswer(id, owner, position, request.requestId(), version,
                Boolean.TRUE.equals(evaluated.grade().correct()), elapsed, now,
                json.write(new MatchDtos.StoredAnswer(request.answer(), evaluated.feedback())), json.write(receipt)));
        // Nobody is left to wait for: the next question opens, or the match ends, after a short pause. The room lock is held.
        if (answers.countByRoomIdAndPosition(id, position) >= players.findByRoomIdOrderByIdAsc(id).size()) {
            Duration unused = Duration.between(now.plus(ALL_ANSWERED_PAUSE), opened(room, position).plusSeconds(room.getSecondsPerQuestion()));
            if (!unused.isNegative()) { room.skip(unused); }
        }
        return receipt;
    }
    @Transactional
    public MatchDtos.Leaderboard leaderboard(UUID owner, UUID id) {
        var room = locked(id); member(room, owner); reconcile(room); finished(room);
        return new MatchDtos.Leaderboard(id, ranked(room).stream().map(MatchRanking.Ranked::row).toList());
    }
    @Transactional
    public MatchDtos.MyResult mistakes(UUID owner, UUID id) {
        var room = locked(id); var player = member(room, owner); reconcile(room); finished(room);
        var score = ranked(room).stream().filter(value -> value.playerId().equals(player.getId())).findFirst().orElseThrow().row();
        var own = answers.findByRoomIdOrderByPositionAsc(id).stream().filter(value -> value.getAccountId().equals(owner)).toList();
        java.util.ArrayList<MatchDtos.Mistake> errors = new java.util.ArrayList<>();
        for (int p = 1; p <= room.getQuestionCount(); p++) {
            int question = p;
            var saved = own.stream().filter(value -> value.getPosition() == question).findFirst().orElse(null);
            if (saved == null || !saved.isCorrect()) {
                var content = bank.get(room.getQuestionVersionIds().get(p - 1));
                var snapshot = saved == null ? null : json.read(saved.getAnswerJson(), MatchDtos.StoredAnswer.class);
                errors.add(new MatchDtos.Mistake(p, content.id(), content.definition().type(), content.definition().prompt(),
                        saved == null ? "SKIPPED" : "WRONG", snapshot == null ? null : snapshot.answer(),
                        snapshot == null ? bank.feedback(content.definition()) : snapshot.feedback()));
            }
        }
        return new MatchDtos.MyResult(id, score.rank(), score.score(), score.correctTimeMillis(), List.copyOf(errors));
    }
    @Transactional
    public void finalizeIfDue(UUID id) { rooms.locked(id).ifPresent(this::reconcile); }

    private void reconcile(MatchRoom room) {
        if (!room.getStatus().equals("RUNNING") || clock.instant().isBefore(room.getEndsAt())) { return; }
        var joined = players.findByRoomIdOrderByIdAsc(room.getId());
        joined.stream().map(MatchPlayer::getAccountId).sorted().forEach(accounts::lockProfileForLearningWrite);
        for (MatchAnswer answer : answers.findByRoomIdOrderByPositionAsc(room.getId())) {
            if (!answer.isCorrect()) {
                var question = bank.get(answer.getQuestionVersionId());
                var saved = json.read(answer.getAnswerJson(), MatchDtos.StoredAnswer.class);
                review.recordMistake(answer.getAccountId(), new MistakeSource(question.knowledgeKey(), question.knowledgeTitle(),
                        question.area(), question.level(), null, question.id(), answer.getId(), answer.getSubmittedAt(),
                        ReviewSource.QUICK_MATCH, saved.answer(), saved.feedback()));
            }
        }
        room.finish();
    }
    private List<MatchRanking.Ranked> ranked(MatchRoom room) {
        var saved = answers.findByRoomIdOrderByPositionAsc(room.getId());
        return ranking.rank(players.findByRoomIdOrderByIdAsc(room.getId()).stream().map(player -> {
            var correct = saved.stream().filter(answer -> answer.getAccountId().equals(player.getAccountId()) && answer.isCorrect()).toList();
            return new MatchRanking.Score(player.getId(), player.getDisplayName(), correct.size(), correct.stream().mapToLong(MatchAnswer::getElapsedMillis).sum());
        }).toList());
    }
    private MatchDtos.Room view(MatchRoom room, UUID owner) {
        Instant now = clock.instant();
        var self = member(room, owner);
        MatchDtos.Question current = null;
        MatchDtos.Receipt receipt = null;
        Instant open = null, deadline = null;
        Integer answered = null;
        if (room.getStatus().equals("RUNNING") && now.isBefore(room.getEndsAt())) {
            int p = position(room, now);
            var content = bank.get(room.getQuestionVersionIds().get(p - 1));
            current = new MatchDtos.Question(p, content.id(), content.definition().type(), content.definition().prompt());
            open = opened(room, p); deadline = open.plusSeconds(room.getSecondsPerQuestion());
            answered = (int) answers.countByRoomIdAndPosition(room.getId(), p);
            receipt = answers.findByRoomIdAndAccountIdAndPosition(room.getId(), owner, p)
                    .map(value -> json.read(value.getReceiptJson(), MatchDtos.Receipt.class)).orElse(null);
        }
        return new MatchDtos.Room(room.getId(), room.getCode(), room.getStatus(), room.config(),
                players.findByRoomIdOrderByIdAsc(room.getId()).stream().map(player -> new MatchDtos.Player(player.getId(),
                        player.getDisplayName(), player.isReady(), player.getAccountId().equals(room.getHostId()))).toList(),
                self.getId(), owner.equals(room.getHostId()), now, open, deadline, current, receipt, answered);
    }
    private int position(MatchRoom room, Instant now) {
        return (int) Math.max(0, Duration.between(room.getStartedAt(), now).getSeconds() / room.getSecondsPerQuestion()) + 1;
    }
    private Instant opened(MatchRoom room, int position) { return room.getStartedAt().plusSeconds((long) (position - 1) * room.getSecondsPerQuestion()); }
    private MatchRoom locked(UUID id) { return rooms.locked(id).orElseThrow(() -> new ResourceNotFoundException("Room not found.")); }
    private MatchPlayer member(MatchRoom room, UUID owner) { return players.findByRoomIdAndAccountId(room.getId(), owner)
            .orElseThrow(() -> new ResourceNotFoundException("Room not found.")); }
    private void host(MatchRoom room, UUID owner) {
        member(room, owner);
        if (!room.getHostId().equals(owner)) { throw new LearningProblem(HttpStatus.FORBIDDEN, "HOST_REQUIRED", "Only the room host may perform this action.", null); }
    }
    private void waiting(MatchRoom room) { if (!room.getStatus().equals("WAITING")) { throw conflict("ROOM_STARTED", "The room has already started."); } }
    private void finished(MatchRoom room) { if (!room.getStatus().equals("FINISHED")) { throw conflict("MATCH_NOT_FINISHED", "Results are available after the final deadline."); } }
    private void configured(com.learningenglish.account.AccountResponse profile) {
        if (!profile.levelConfigured()) { throw conflict("LEVEL_REQUIRED", "Choose a default learning level first."); }
    }
    private LearningProblem conflict(String code, String detail) { return LearningProblem.conflict(code, detail); }
}
