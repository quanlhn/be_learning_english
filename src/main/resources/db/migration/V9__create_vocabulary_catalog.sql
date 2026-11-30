-- Vocabulary is curated independently from immutable published learning questions.
CREATE TABLE vocabulary_import_guard (id INTEGER PRIMARY KEY CHECK (id = 1));
INSERT INTO vocabulary_import_guard(id) VALUES (1);

CREATE TABLE vocabulary_source (
    id UUID PRIMARY KEY,
    source_key VARCHAR(160) NOT NULL UNIQUE,
    source_url TEXT,
    license_code VARCHAR(80) NOT NULL DEFAULT 'UNVERIFIED'
);
CREATE TABLE vocabulary_import_batch (
    id UUID PRIMARY KEY,
    source_id UUID NOT NULL REFERENCES vocabulary_source(id),
    file_name VARCHAR(160) NOT NULL,
    file_sha256 VARCHAR(64) NOT NULL,
    importer_version VARCHAR(40) NOT NULL,
    record_count INTEGER NOT NULL CHECK (record_count >= 0),
    nonblank_count INTEGER NOT NULL CHECK (nonblank_count >= 0 AND nonblank_count <= record_count),
    imported_at TIMESTAMP WITH TIME ZONE NOT NULL,
    UNIQUE(source_id, file_sha256, importer_version)
);
CREATE TABLE vocabulary_entry (
    id UUID PRIMARY KEY,
    language_code VARCHAR(10) NOT NULL CHECK (language_code = 'en'),
    headword VARCHAR(500) NOT NULL,
    normalized_headword VARCHAR(500) NOT NULL,
    lookup_text VARCHAR(500) NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    UNIQUE(language_code, content_hash)
);
CREATE INDEX ix_vocabulary_lookup ON vocabulary_entry(lookup_text);
CREATE TABLE vocabulary_sense (
    id UUID PRIMARY KEY,
    entry_id UUID NOT NULL REFERENCES vocabulary_entry(id),
    part_of_speech VARCHAR(80) NOT NULL,
    meaning_vi TEXT NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    review_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT' CHECK (review_status IN ('DRAFT','APPROVED')),
    UNIQUE(entry_id, content_hash)
);
CREATE TABLE vocabulary_pronunciation (
    id UUID PRIMARY KEY,
    entry_id UUID NOT NULL REFERENCES vocabulary_entry(id),
    ipa VARCHAR(500) NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    UNIQUE(entry_id, content_hash)
);
CREATE TABLE vocabulary_topic (
    id UUID PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    normalized_title VARCHAR(200) NOT NULL,
    content_hash VARCHAR(64) NOT NULL UNIQUE
);
CREATE TABLE vocabulary_sense_context (
    id UUID PRIMARY KEY,
    sense_id UUID NOT NULL REFERENCES vocabulary_sense(id),
    topic_id UUID NOT NULL REFERENCES vocabulary_topic(id),
    english_level VARCHAR(2) NOT NULL CHECK (english_level IN ('B1','B2','C1','C2')),
    UNIQUE(sense_id, topic_id, english_level)
);
CREATE INDEX ix_vocabulary_level_topic ON vocabulary_sense_context(english_level, topic_id);
CREATE TABLE vocabulary_import_record (
    batch_id UUID NOT NULL REFERENCES vocabulary_import_batch(id),
    record_number INTEGER NOT NULL CHECK (record_number > 0),
    raw_fields_json TEXT NOT NULL,
    normalization_notes_json TEXT NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('IMPORTED','BLANK')),
    context_id UUID REFERENCES vocabulary_sense_context(id),
    pronunciation_id UUID REFERENCES vocabulary_pronunciation(id),
    PRIMARY KEY(batch_id, record_number),
    CHECK ((status = 'BLANK' AND context_id IS NULL AND pronunciation_id IS NULL)
        OR (status = 'IMPORTED' AND context_id IS NOT NULL))
);
CREATE INDEX ix_vocabulary_record_context ON vocabulary_import_record(context_id);
