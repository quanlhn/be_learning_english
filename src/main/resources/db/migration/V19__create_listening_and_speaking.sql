CREATE TABLE listening_set (
    id UUID PRIMARY KEY, account_id UUID NOT NULL REFERENCES learner_account(id), request_id UUID NOT NULL,
    title VARCHAR(120) NOT NULL, locale VARCHAR(12) NOT NULL CONSTRAINT ck_listening_set_locale CHECK (locale IN ('en-US','en-GB')),
    voice_name VARCHAR(160), playback_rate DECIMAL(3,2) NOT NULL CONSTRAINT ck_listening_set_rate CHECK (playback_rate IN (0.75,0.90,1.00)),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL, deleted_at TIMESTAMP WITH TIME ZONE,
    UNIQUE(account_id, request_id), UNIQUE(id, account_id)
);
CREATE INDEX ix_listening_set_owner ON listening_set(account_id, created_at, id);
CREATE TABLE listening_sentence (
    id UUID PRIMARY KEY, set_id UUID NOT NULL, account_id UUID NOT NULL,
    position INTEGER NOT NULL CHECK (position > 0), sentence_text VARCHAR(400) NOT NULL,
    FOREIGN KEY(set_id, account_id) REFERENCES listening_set(id, account_id),
    UNIQUE(set_id, position), UNIQUE(id, account_id)
);
CREATE TABLE sentence_practice (
    id UUID PRIMARY KEY, account_id UUID NOT NULL REFERENCES learner_account(id),
    segment_id UUID REFERENCES shadowing_segment(id), listening_sentence_id UUID,
    last_shadowed_at TIMESTAMP WITH TIME ZONE,
    dictation_correct INTEGER, dictation_total INTEGER, dictation_at TIMESTAMP WITH TIME ZONE,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    FOREIGN KEY(listening_sentence_id, account_id) REFERENCES listening_sentence(id, account_id),
    CONSTRAINT ck_sentence_practice_source CHECK ((segment_id IS NULL AND listening_sentence_id IS NOT NULL) OR (segment_id IS NOT NULL AND listening_sentence_id IS NULL)),
    CONSTRAINT ck_sentence_practice_dictation CHECK ((dictation_total IS NULL AND dictation_correct IS NULL AND dictation_at IS NULL)
        OR (dictation_total IS NOT NULL AND dictation_correct IS NOT NULL AND dictation_at IS NOT NULL
            AND dictation_total > 0 AND dictation_correct >= 0 AND dictation_correct <= dictation_total)),
    UNIQUE(account_id, segment_id), UNIQUE(account_id, listening_sentence_id)
);
CREATE TABLE speech_consent (
    account_id UUID NOT NULL REFERENCES learner_account(id),
    purpose VARCHAR(20) NOT NULL CONSTRAINT ck_speech_consent_purpose CHECK (purpose IN ('ASSESSMENT')), provider VARCHAR(20) NOT NULL,
    notice_version INTEGER NOT NULL, agreed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY(account_id, purpose, provider)
);
ALTER TABLE shadowing_take ALTER COLUMN attempt_id DROP NOT NULL;
ALTER TABLE shadowing_take ALTER COLUMN question_position DROP NOT NULL;
ALTER TABLE shadowing_take ALTER COLUMN question_version_id DROP NOT NULL;
ALTER TABLE shadowing_take ALTER COLUMN segment_id DROP NOT NULL;
ALTER TABLE shadowing_take ADD COLUMN listening_sentence_id UUID;
ALTER TABLE shadowing_take ADD CONSTRAINT fk_shadowing_take_sentence
    FOREIGN KEY(listening_sentence_id, account_id) REFERENCES listening_sentence(id, account_id);
ALTER TABLE shadowing_take ADD CONSTRAINT ck_shadowing_take_source CHECK (
    (listening_sentence_id IS NULL AND segment_id IS NOT NULL AND question_version_id IS NOT NULL
        AND ((attempt_id IS NULL AND question_position IS NULL) OR (attempt_id IS NOT NULL AND question_position IS NOT NULL)))
    OR (listening_sentence_id IS NOT NULL AND segment_id IS NULL AND question_version_id IS NULL
        AND attempt_id IS NULL AND question_position IS NULL));
