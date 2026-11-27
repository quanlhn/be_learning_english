CREATE TABLE telegram_guard (id INTEGER PRIMARY KEY CHECK (id = 1));
INSERT INTO telegram_guard(id) VALUES (1);
CREATE TABLE telegram_link (
    account_id UUID PRIMARY KEY REFERENCES learner_account(id), telegram_user_id BIGINT UNIQUE,
    chat_id BIGINT, username VARCHAR(64), generation UUID NOT NULL, linked_at TIMESTAMP WITH TIME ZONE,
    CHECK ((telegram_user_id IS NULL AND chat_id IS NULL) OR (telegram_user_id > 0 AND chat_id > 0))
);
CREATE TABLE telegram_link_token (
    token_hash VARCHAR(64) PRIMARY KEY, account_id UUID NOT NULL REFERENCES learner_account(id),
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL, consumed BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE TABLE telegram_schedule (
    account_id UUID PRIMARY KEY REFERENCES learner_account(id), days VARCHAR(100) NOT NULL,
    local_time VARCHAR(8) NOT NULL, zone_id VARCHAR(80) NOT NULL, area VARCHAR(20) NOT NULL CHECK(area IN ('VOCABULARY','GRAMMAR','PRONUNCIATION','READING','LISTENING')),
    english_level VARCHAR(2) NOT NULL CHECK(english_level IN ('B1','B2','C1','C2')), purpose VARCHAR(20) NOT NULL CHECK (purpose IN ('NEW_LEARNING','REVIEW')),
    question_count INTEGER NOT NULL CHECK (question_count IN (1,3,4,5)), enabled BOOLEAN NOT NULL,
    next_run_at TIMESTAMP WITH TIME ZONE, CHECK (NOT enabled OR next_run_at IS NOT NULL)
);
CREATE INDEX ix_telegram_schedule_due ON telegram_schedule(enabled, next_run_at);
CREATE TABLE telegram_delivery (
    id UUID PRIMARY KEY, account_id UUID NOT NULL REFERENCES learner_account(id), generation UUID NOT NULL,
    chat_id BIGINT NOT NULL, scheduled_at TIMESTAMP WITH TIME ZONE NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    purpose VARCHAR(20) NOT NULL CHECK(purpose IN ('NEW_LEARNING','REVIEW')),
    status VARCHAR(20) NOT NULL CHECK(status IN ('PREPARED','SENT','GRADED','SKIPPED','FAILED','UNCERTAIN','CANCELLED')),
    reason VARCHAR(64), questions_json TEXT NOT NULL, result_json TEXT,
    graded_at TIMESTAMP WITH TIME ZONE, UNIQUE (account_id, scheduled_at)
);
CREATE INDEX ix_telegram_delivery_owner ON telegram_delivery(account_id, created_at);
CREATE TABLE telegram_outgoing (
    id UUID PRIMARY KEY, account_id UUID REFERENCES learner_account(id), generation UUID,
    delivery_id UUID REFERENCES telegram_delivery(id), chat_id BIGINT NOT NULL,
    method VARCHAR(16) NOT NULL CHECK (method IN ('sendMessage','sendAudio')), content TEXT NOT NULL,
    status VARCHAR(20) NOT NULL CHECK(status IN ('PENDING','SENDING','SENT','FAILED','UNCERTAIN','CANCELLED')), optional BOOLEAN NOT NULL DEFAULT FALSE,
    available_at TIMESTAMP WITH TIME ZONE NOT NULL, claimed_at TIMESTAMP WITH TIME ZONE,
    attempts INTEGER NOT NULL DEFAULT 0, message_id BIGINT, reason VARCHAR(64),
    UNIQUE(chat_id, message_id)
);
CREATE INDEX ix_telegram_outgoing_due ON telegram_outgoing(status, available_at);
CREATE TABLE telegram_update_receipt (id BIGINT PRIMARY KEY CHECK(id >= 0), processed_at TIMESTAMP WITH TIME ZONE NOT NULL);
