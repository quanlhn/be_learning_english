-- Collocation details for a vocabulary_entry. Meanings, when available, stay in vocabulary_sense.
CREATE TABLE vocabulary_collocation (
    entry_id UUID PRIMARY KEY REFERENCES vocabulary_entry(id),
    source_id UUID NOT NULL REFERENCES vocabulary_source(id),
    source_no INTEGER NOT NULL CHECK (source_no > 0),
    word_1 VARCHAR(100) NOT NULL,
    pos_1 VARCHAR(20) NOT NULL,
    word_2 VARCHAR(100) NOT NULL,
    pos_2 VARCHAR(20) NOT NULL,
    phrase_pos VARCHAR(20) NOT NULL,
    pattern VARCHAR(500),
    UNIQUE(source_id, source_no)
);
CREATE INDEX ix_collocation_word_1 ON vocabulary_collocation(word_1);
CREATE INDEX ix_collocation_word_2 ON vocabulary_collocation(word_2);
