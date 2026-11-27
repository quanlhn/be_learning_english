CREATE TABLE account_access_token (
    token_hash VARCHAR(64) PRIMARY KEY,
    account_id UUID NOT NULL REFERENCES learner_account(id),
    issued_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    CHECK (expires_at > issued_at)
);
CREATE INDEX ix_access_token_owner ON account_access_token(account_id);
