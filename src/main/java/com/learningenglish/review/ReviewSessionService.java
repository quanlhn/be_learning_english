package com.learningenglish.review;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.learningenglish.account.AccountService;
import com.learningenglish.learning.LearningProblem;
import com.learningenglish.learning.QuestionBank;
import com.learningenglish.shared.error.ResourceNotFoundException;
import com.learningenglish.shared.json.SnapshotJson;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReviewSessionService {
    private final ReviewItemRepository items;
    private final ReviewSessionRepository sessions;
    private final ReviewSessionEntryRepository entries;
    private final ReviewResponseRepository responses;
    private final ReviewHistoryRepository history;
    private final AccountService accounts;
    private final QuestionBank bank;
    private final ReviewSchedulePolicy policy;
    private final SnapshotJson json;
    private final Clock clock;
    public ReviewSessionService(ReviewItemRepository items, ReviewSessionRepository sessions, ReviewSessionEntryRepository entries,
            ReviewResponseRepository responses, ReviewHistoryRepository history, AccountService accounts, QuestionBank bank,
            ReviewSchedulePolicy policy, SnapshotJson json, Clock clock) {
        this.items = items; this.sessions = sessions; this.entries = entries; this.responses = responses;
        this.history = history; this.accounts = accounts; this.bank = bank; this.policy = policy; this.json = json; this.clock = clock;
    }
    @Transactional
    public ReviewDtos.Session start(UUID owner, ReviewDtos.StartRequest request) {
        lock(owner);
        var previous = sessions.findByAccountIdAndRequestId(owner, request.requestId()).orElse(null);
        if (previous != null) {
            if (previous.getItemLimit() != request.limit() || previous.getFilterArea() != request.area()
                    || previous.getFilterLevel() != request.level()) { throw conflict("REQUEST_ID_REUSED", "This start ID has different filters."); }
            return view(previous);
        }
        var due = items.due(owner, clock.instant(), request.area(), request.level(), PageRequest.of(0, request.limit()));
        if (due.isEmpty()) { throw conflict("NO_DUE_ITEMS", "No matching review item is due. Return to learning or check the next due time."); }
        var selected = due.stream().map(item -> bank.variant(item.getKnowledgeKey(), item.getArea(), item.getLevel(), item.getQuestionVersionId())).toList();
        var session = sessions.saveAndFlush(new ReviewSession(owner, request, due.size(), clock.instant()));
        for (int i = 0; i < due.size(); i++) { entries.save(new ReviewSessionEntry(session.getId(), i + 1, due.get(i), selected.get(i).id())); }
        entries.flush();
        return view(session);
    }
    public ReviewDtos.Session get(UUID owner, long id) { return view(owned(owner, id)); }
    public ReviewDtos.Session resume(UUID owner) {
        return view(sessions.findFirstByAccountIdAndStatusOrderByIdDesc(owner, "IN_PROGRESS")
                .orElseThrow(() -> new ResourceNotFoundException("No unfinished review session.")));
    }
    @Transactional
    public ReviewDtos.Hint hint(UUID owner, long id, int position) {
        lock(owner);
        ReviewSession session = owned(owner, id);
        current(session, position);
        var entry = entry(id, position);
        String hint = bank.get(entry.getQuestionVersionId()).definition().hint();
        if (hint == null || hint.isBlank()) { throw conflict("HINT_UNAVAILABLE", "No reviewed hint is available for this question."); }
        entry.useHint();
        return new ReviewDtos.Hint(position, hint, true);
    }
    @Transactional
    public ReviewDtos.Result submit(UUID owner, long id, int position, ReviewDtos.SubmitRequest request) {
        lock(owner);
        ReviewSession session = owned(owner, id);
        var old = responses.findByAccountIdAndRequestId(owner, request.requestId()).orElse(null);
        if (old != null) {
            var result = json.read(old.getResultJson(), ReviewDtos.Result.class);
            if (result.sessionId() != id || result.position() != position || !result.answer().equals(request.answer())) {
                throw conflict("REQUEST_ID_REUSED", "This request ID belongs to another response.");
            }
            return result;
        }
        current(session, position);
        var entry = entry(id, position);
        var evaluation = bank.evaluate(entry.getQuestionVersionId(), request.answer());
        if (!evaluation.grade().graded()) { throw conflict("CONTENT_UNAVAILABLE", "A review question must have a reviewed grading rule."); }
        var item = items.findByIdAndAccountId(entry.getReviewItemId(), owner).orElseThrow();
        Instant now = clock.instant();
        boolean correct = Boolean.TRUE.equals(evaluation.grade().correct());
        ReviewOutcome outcome = !correct ? ReviewOutcome.WRONG : entry.isHintUsed()
                ? ReviewOutcome.ASSISTED_CORRECT : ReviewOutcome.INDEPENDENT_CORRECT;
        var schedule = policy.next(now, item.getCorrectStreak(), outcome);
        UUID responseId = UUID.randomUUID();
        if (!correct) {
            var question = evaluation.question();
            item.record(new MistakeSource(question.knowledgeKey(), question.knowledgeTitle(), question.area(), question.level(),
                    entry.getLessonId(), question.id(), responseId, now, ReviewSource.REVIEW, request.answer(), evaluation.feedback()));
        }
        item.reschedule(schedule.dueAt(), schedule.streak());
        session.advance();
        var result = new ReviewDtos.Result(request.requestId(), id, position, item.getId(), entry.getQuestionVersionId(), entry.getLessonId(),
                request.answer(), now, correct, entry.isHintUsed(), outcome, evaluation.feedback(), schedule.dueAt(),
                session.getAnsweredCount(), session.getStatus());
        String snapshot = json.write(result);
        responses.save(new ReviewResponse(responseId, owner, id, position, request.requestId(), snapshot));
        history.save(new ReviewHistory(owner, item.getId(), ReviewSource.REVIEW, responseId, entry.getQuestionVersionId(),
                entry.getLessonId(), now, outcome, entry.isHintUsed(), schedule.dueAt(), snapshot));
        return result;
    }
    public ReviewDtos.Summary result(UUID owner, long id) {
        var session = owned(owner, id);
        if (!session.getStatus().equals("COMPLETED")) { throw conflict("SESSION_NOT_FINISHED", "Finish the review session first."); }
        List<ReviewDtos.Result> values = answers(id);
        return new ReviewDtos.Summary(id, values.size(), count(values, ReviewOutcome.INDEPENDENT_CORRECT),
                count(values, ReviewOutcome.ASSISTED_CORRECT), count(values, ReviewOutcome.WRONG), values,
                values.stream().map(v -> new ReviewDtos.AnsweredPrompt(v.position(), bank.prompt(v.questionVersionId()).orElse(null))).toList());
    }
    private long count(List<ReviewDtos.Result> values, ReviewOutcome outcome) { return values.stream().filter(v -> v.outcome() == outcome).count(); }
    private void lock(UUID owner) {
        if (!accounts.lockProfileForLearningWrite(owner).levelConfigured()) { throw conflict("LEVEL_REQUIRED", "Choose a default level first."); }
    }
    private ReviewSession owned(UUID owner, long id) {
        return sessions.findByIdAndAccountId(id, owner).orElseThrow(() -> new ResourceNotFoundException("Review session not found."));
    }
    private ReviewSessionEntry entry(long id, int position) {
        return entries.findBySessionIdAndPosition(id, position).orElseThrow(() -> new ResourceNotFoundException("Review question not found."));
    }
    private void current(ReviewSession session, int position) {
        if (!session.getStatus().equals("IN_PROGRESS") || position != session.getAnsweredCount() + 1) {
            throw conflict("QUESTION_NOT_CURRENT", "Use the current unanswered review question.");
        }
    }
    private List<ReviewDtos.Result> answers(long id) {
        return responses.findBySessionIdOrderByPositionAsc(id).stream().map(r -> json.read(r.getResultJson(), ReviewDtos.Result.class)).toList();
    }
    private ReviewDtos.Session view(ReviewSession session) {
        ReviewDtos.Question current = null;
        if (session.getStatus().equals("IN_PROGRESS")) {
            var e = entry(session.getId(), session.getAnsweredCount() + 1);
            var q = bank.get(e.getQuestionVersionId());
            String hint = q.definition().hint();
            current = new ReviewDtos.Question(e.getPosition(), e.getReviewItemId(), q.id(), e.getLessonId(), q.definition().type(),
                    q.definition().prompt(), hint != null && !hint.isBlank(), e.isHintUsed(), e.isHintUsed() ? hint : null);
        }
        return new ReviewDtos.Session(session.getId(), session.getStartedAt(), session.getTotalCount(), session.getAnsweredCount(),
                session.getStatus(), current, answers(session.getId()));
    }
    private LearningProblem conflict(String code, String detail) { return LearningProblem.conflict(code, detail); }
}
