CREATE TABLE shadowing_media (
    id UUID PRIMARY KEY, account_id UUID REFERENCES learner_account(id),
    content_type VARCHAR(80) NOT NULL, size_bytes INTEGER NOT NULL CHECK (size_bytes > 0),
    duration_ms INTEGER NOT NULL CHECK (duration_ms > 0), sha256 VARCHAR(64) NOT NULL,
    storage_provider VARCHAR(20) NOT NULL DEFAULT 'POSTGRES', payload BYTEA,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL, expires_at TIMESTAMP WITH TIME ZONE,
    deleted_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX ix_shadowing_media_expiry ON shadowing_media(expires_at, deleted_at);
CREATE TABLE shadowing_exercise_version (
    question_version_id UUID PRIMARY KEY REFERENCES learning_question_version(id),
    media_id UUID NOT NULL REFERENCES shadowing_media(id), locale VARCHAR(12) NOT NULL,
    reference_text TEXT NOT NULL, content_hash VARCHAR(64) NOT NULL,
    source_credit TEXT NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE shadowing_segment (
    id UUID PRIMARY KEY, question_version_id UUID NOT NULL REFERENCES shadowing_exercise_version(question_version_id),
    position INTEGER NOT NULL CHECK (position > 0), start_ms INTEGER NOT NULL CHECK (start_ms >= 0),
    end_ms INTEGER NOT NULL, reference_text TEXT NOT NULL, focus_note VARCHAR(400),
    CHECK (end_ms > start_ms), UNIQUE(question_version_id, position), UNIQUE(id, question_version_id)
);
CREATE TABLE shadowing_take (
    id UUID PRIMARY KEY, account_id UUID NOT NULL REFERENCES learner_account(id), request_id UUID NOT NULL,
    attempt_id BIGINT NOT NULL, question_position INTEGER NOT NULL CHECK (question_position > 0),
    question_version_id UUID NOT NULL, segment_id UUID NOT NULL,
    media_id UUID NOT NULL UNIQUE REFERENCES shadowing_media(id), mode VARCHAR(20) NOT NULL,
    playback_rate DECIMAL(3,2) NOT NULL CHECK (playback_rate IN (0.75,0.90,1.00)),
    reference_text TEXT NOT NULL, locale VARCHAR(12) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    FOREIGN KEY(attempt_id, account_id) REFERENCES learning_attempt(id, account_id),
    FOREIGN KEY(segment_id, question_version_id) REFERENCES shadowing_segment(id, question_version_id),
    CHECK (mode IN ('LISTEN_REPEAT','SHADOWING')), UNIQUE(account_id, request_id), UNIQUE(id, account_id)
);
CREATE INDEX ix_shadowing_take_owner ON shadowing_take(account_id, created_at, id);
CREATE TABLE speech_assessment_job (
    id UUID PRIMARY KEY, take_id UUID NOT NULL UNIQUE REFERENCES shadowing_take(id),
    status VARCHAR(20) NOT NULL, attempts INTEGER NOT NULL DEFAULT 0,
    lease_token UUID, lease_until TIMESTAMP WITH TIME ZONE,
    next_run_at TIMESTAMP WITH TIME ZONE NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL, error_code VARCHAR(60),
    CHECK(status IN ('QUEUED','PROCESSING','SUCCEEDED','FAILED','CANCELLED'))
);
CREATE INDEX ix_speech_job_due ON speech_assessment_job(status, next_run_at, lease_until);
CREATE TABLE speech_assessment (
    job_id UUID PRIMARY KEY REFERENCES speech_assessment_job(id),
    provider VARCHAR(30) NOT NULL, policy_version VARCHAR(40) NOT NULL,
    overall_score DECIMAL(6,2), accuracy_score DECIMAL(6,2), fluency_score DECIMAL(6,2),
    completeness_score DECIMAL(6,2), prosody_score DECIMAL(6,2),
    recognized_text TEXT NOT NULL, detail_json TEXT NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
