package com.learningenglish.review;

import java.time.Instant;
import java.util.UUID;
import com.learningenglish.account.StudyArea;
import com.learningenglish.account.EnglishLevel;
import jakarta.persistence.*;

@Entity
@Table(name = "review_session")
public class ReviewSession {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "account_id", nullable = false) private UUID accountId;
    @Column(name = "request_id", nullable = false) private UUID requestId;
    @Enumerated(EnumType.STRING) @Column(name = "filter_area", length = 20) private StudyArea filterArea;
    @Enumerated(EnumType.STRING) @Column(name = "filter_level", length = 2) private EnglishLevel filterLevel;
    @Column(name = "item_limit", nullable = false) private int itemLimit;
    @Column(name = "started_at", nullable = false) private Instant startedAt;
    @Column(name = "total_count", nullable = false) private int totalCount;
    @Column(name = "answered_count", nullable = false) private int answeredCount;
    @Column(nullable = false, length = 20) private String status;
    protected ReviewSession() { }
    public ReviewSession(UUID owner, ReviewDtos.StartRequest request, int total, Instant at) {
        accountId = owner; requestId = request.requestId(); filterArea = request.area(); filterLevel = request.level();
        itemLimit = request.limit(); totalCount = total; startedAt = at; status = "IN_PROGRESS";
    }
    public void advance() { answeredCount++; if (answeredCount == totalCount) { status = "COMPLETED"; } }
    public Long getId() { return id; }
    public UUID getAccountId() { return accountId; }
    public StudyArea getFilterArea() { return filterArea; }
    public EnglishLevel getFilterLevel() { return filterLevel; }
    public int getItemLimit() { return itemLimit; }
    public Instant getStartedAt() { return startedAt; }
    public int getTotalCount() { return totalCount; }
    public int getAnsweredCount() { return answeredCount; }
    public String getStatus() { return status; }
}
