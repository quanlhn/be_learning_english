CREATE TABLE learner_account (
    id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    default_level VARCHAR(2),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_learner_account_email UNIQUE (email),
    CONSTRAINT ck_account_email_normalized CHECK (email = LOWER(TRIM(email))),
    CONSTRAINT ck_account_default_level CHECK (default_level IN ('B1', 'B2', 'C1', 'C2'))
);

CREATE TABLE account_study_level (
    account_id UUID NOT NULL REFERENCES learner_account (id),
    study_area VARCHAR(20) NOT NULL,
    english_level VARCHAR(2) NOT NULL,
    PRIMARY KEY (account_id, study_area),
    CONSTRAINT ck_account_study_area CHECK (study_area IN ('VOCABULARY', 'GRAMMAR', 'PRONUNCIATION', 'READING', 'LISTENING')),
    CONSTRAINT ck_account_study_level CHECK (english_level IN ('B1', 'B2', 'C1', 'C2'))
);
