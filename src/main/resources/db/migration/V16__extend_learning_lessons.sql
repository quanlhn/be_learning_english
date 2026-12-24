-- lesson_key identifies imported lessons, so running the same pack again updates them instead of duplicating.
ALTER TABLE learning_lesson ADD COLUMN lesson_key VARCHAR(120);
ALTER TABLE learning_lesson ADD COLUMN content_hash VARCHAR(64);
ALTER TABLE learning_lesson ADD COLUMN theory_json TEXT;
ALTER TABLE learning_lesson ADD COLUMN topic_position INTEGER NOT NULL DEFAULT 1000;
ALTER TABLE learning_lesson ADD COLUMN lesson_position INTEGER NOT NULL DEFAULT 1000;
ALTER TABLE learning_lesson ADD COLUMN estimated_minutes INTEGER;
ALTER TABLE learning_lesson ADD CONSTRAINT uq_learning_lesson_key UNIQUE (lesson_key);

-- Retired versions stay readable for past attempts and reviews but are never picked for new practice.
ALTER TABLE learning_question_version ADD COLUMN retired BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE learning_lesson_note (
    account_id UUID NOT NULL REFERENCES learner_account(id),
    lesson_id UUID NOT NULL REFERENCES learning_lesson(id),
    body VARCHAR(5000) NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (account_id, lesson_id)
);

-- One row per word, recording or text already turned into a lesson; later packs check it before choosing sources.
CREATE TABLE learning_content_source (
    source_kind VARCHAR(20) NOT NULL CHECK (source_kind IN ('WORD','AUDIO','TEXT')),
    source_key VARCHAR(160) NOT NULL,
    lesson_id UUID NOT NULL REFERENCES learning_lesson(id),
    title VARCHAR(300) NOT NULL,
    credit VARCHAR(2000),
    source_url VARCHAR(1000),
    used_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (source_kind, source_key, lesson_id)
);
CREATE INDEX ix_content_source_lesson ON learning_content_source(lesson_id);
