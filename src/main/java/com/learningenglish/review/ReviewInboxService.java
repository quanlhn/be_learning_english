package com.learningenglish.review;

import java.time.Instant;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

import com.learningenglish.account.AccountService;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReviewInboxService {
    private final ReviewItemRepository repository;
    private final AccountService accounts;
    private final ReviewHistoryRepository history;
    private final com.learningenglish.shared.json.SnapshotJson json;
    private final Clock clock;
    private final ReviewSchedulePolicy telegramSchedule;
    private final com.learningenglish.learning.QuestionBank bank;

    public ReviewInboxService(ReviewItemRepository repository, AccountService accounts, ReviewHistoryRepository history,
            com.learningenglish.shared.json.SnapshotJson json, Clock clock, ReviewSchedulePolicy telegramSchedule,
            com.learningenglish.learning.QuestionBank bank) {
        this.repository = repository;
        this.accounts = accounts;
        this.history = history; this.json = json; this.clock = clock;
        this.telegramSchedule = telegramSchedule;
        this.bank = bank;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordMistake(UUID accountId, MistakeSource source) {
        // Reentrant owner lock also enforces uniqueness for future trusted source integrations.
        accounts.lockProfileForLearningWrite(accountId);
        if (history.existsByAccountIdAndSourceAndSourceEventId(accountId, source.source(), source.submissionId())) { return; }
        ReviewItem item = repository.findByAccountIdAndKnowledgeKey(accountId, source.knowledgeKey()).orElse(null);
        if (item == null) { item = repository.saveAndFlush(new ReviewItem(accountId, source)); }
        else { item.record(source); }
        history.save(new ReviewHistory(accountId, item.getId(), source.source(), source.submissionId(), source.questionVersionId(),
                source.lessonId(), source.occurredAt(), ReviewOutcome.WRONG, false, source.occurredAt(),
                json.write(new EventPayload(source.answer(), source.feedback()))));
    }

    public Inbox list(UUID accountId, int page, int size) {
        Instant at = clock.instant();
        var items = repository.findByAccountIdOrderByDueAtAscIdAsc(accountId, PageRequest.of(page, size));
        return new Inbox(items.map(item -> new Item(item.getId(), item.getKnowledgeKey(), item.getKnowledgeTitle(),
                item.getArea(), item.getLevel(), item.getLessonId(), item.getQuestionVersionId(), item.getLastSubmissionId(),
                item.getFirstWrongAt(), item.getLastWrongAt(), item.getDueAt(), item.getWrongCount(), item.getLastSource().name(),
                !item.getDueAt().isAfter(at), item.getCorrectStreak()))
                .getContent(), page, size, items.getTotalElements(), items.getTotalPages());
    }

    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewInboxItem")
    public record Item(UUID id, String knowledgeKey, String knowledgeTitle, StudyArea area, EnglishLevel level,
            UUID lessonId, UUID questionVersionId, UUID lastSubmissionId, Instant firstWrongAt,
            Instant lastWrongAt, Instant dueAt, int wrongCount, String source, boolean due, int correctStreak) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewInboxInbox")
    public record Inbox(List<Item> items, int page, int size, long totalElements, int totalPages) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewInboxEventPayload")
    public record EventPayload(com.learningenglish.learning.LearningDtos.Answer answer,
            com.learningenglish.learning.LearningDtos.Feedback feedback) { }

    public DueSummary summary(UUID owner) {
        Instant now = clock.instant();
        long total = repository.countByAccountId(owner);
        long due = repository.countByAccountIdAndDueAtLessThanEqual(owner, now);
        return new DueSummary(total, due, repository.nextDue(owner, now), total == 0 ? "NO_HISTORY" : due == 0 ? "NOT_DUE" : "DUE", now);
    }
    public HistoryPage history(UUID owner, UUID itemId, int page, int size) {
        repository.findByIdAndAccountId(itemId, owner)
                .orElseThrow(() -> new com.learningenglish.shared.error.ResourceNotFoundException("Review item not found."));
        var values = history.findByAccountIdAndReviewItemIdOrderByOccurredAtAscIdAsc(owner, itemId, PageRequest.of(page, size));
        return new HistoryPage(values.map(value -> {
            var payload = json.tree(value.getPayloadJson());
            return new History(value.getId(), value.getSource(), value.getQuestionVersionId(), value.getLessonId(),
                    value.getOccurredAt(), value.getOutcome(), value.isHintUsed(), value.getNextDueAt(),
                    payload.get("answer"), payload.get("feedback"), bank.prompt(value.getQuestionVersionId()).orElse(null));
        }).getContent(), page, size, values.getTotalElements());
    }
    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewInboxDueSummary")
    public record DueSummary(long totalItems, long dueItems, Instant nextDueAt, String state, Instant serverTime) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewInboxHistory")
    public record History(UUID id, ReviewSource source, UUID questionVersionId, UUID lessonId, Instant occurredAt,
            ReviewOutcome outcome, boolean hintUsed, Instant nextDueAt, com.fasterxml.jackson.databind.JsonNode answer,
            com.fasterxml.jackson.databind.JsonNode feedback, com.learningenglish.learning.QuestionDefinition.Prompt prompt) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewInboxHistoryPage")
    public record HistoryPage(List<History> items, int page, int size, long totalElements) { }

    /** Trusted bot boundary; the caller holds its account lock while pinning or grading. */
    public java.util.List<DueItem> dueItems(UUID owner, StudyArea area, EnglishLevel level, int limit) {
        return repository.due(owner,clock.instant(),area,level,PageRequest.of(0,limit)).stream()
                .map(item->new DueItem(item.getId(),item.getKnowledgeKey(),item.getArea(),item.getLevel(),item.getQuestionVersionId(),item.getLessonId())).toList();
    }
    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewInboxDueItem")
    public record DueItem(UUID id,String knowledgeKey,StudyArea area,EnglishLevel level,UUID versionId,UUID lessonId) { }

    @Transactional(propagation=Propagation.MANDATORY)
    public Instant recordTelegramResult(UUID owner, UUID assignedItem, MistakeSource source, boolean correct) {
        accounts.lockProfileForLearningWrite(owner);
        if(history.existsByAccountIdAndSourceAndSourceEventId(owner,ReviewSource.TELEGRAM,source.submissionId())) {
            return repository.findByAccountIdAndKnowledgeKey(owner,source.knowledgeKey()).map(ReviewItem::getDueAt).orElse(null);
        }
        ReviewItem item=repository.findByAccountIdAndKnowledgeKey(owner,source.knowledgeKey()).orElse(null);
        if(assignedItem!=null && (item==null || !item.getId().equals(assignedItem))) {
            throw new IllegalStateException("Assigned review item is unavailable.");
        }
        if(item==null && correct) { return null; }
        if(item==null) { item=repository.saveAndFlush(new ReviewItem(owner,source)); }
        else if(!correct) { item.record(source); }
        ReviewOutcome outcome=correct?ReviewOutcome.INDEPENDENT_CORRECT:ReviewOutcome.WRONG;
        if(correct || assignedItem!=null) {
            var next=telegramSchedule.next(source.occurredAt(),item.getCorrectStreak(),outcome);
            item.reschedule(next.dueAt(),next.streak());
        }
        history.save(new ReviewHistory(owner,item.getId(),ReviewSource.TELEGRAM,source.submissionId(),source.questionVersionId(),
                source.lessonId(),source.occurredAt(),outcome,false,item.getDueAt(),json.write(new EventPayload(source.answer(),source.feedback()))));
        return item.getDueAt();
    }
}
