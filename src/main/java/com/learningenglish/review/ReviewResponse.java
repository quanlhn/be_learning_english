package com.learningenglish.review;

import java.util.UUID;
import jakarta.persistence.*;

@Entity
@Table(name = "review_response")
public class ReviewResponse {
    @Id private UUID id;
    @Column(name = "account_id", nullable = false) private UUID accountId;
    @Column(name = "session_id", nullable = false) private Long sessionId;
    @Column(nullable = false) private int position;
    @Column(name = "request_id", nullable = false) private UUID requestId;
    @Column(name = "result_json", nullable = false, columnDefinition = "text") private String resultJson;
    protected ReviewResponse() { }
    public ReviewResponse(UUID id, UUID owner, long session, int position, UUID request, String json) {
        this.id = id; accountId = owner; sessionId = session; this.position = position; requestId = request; resultJson = json;
    }
    public String getResultJson() { return resultJson; }
}
