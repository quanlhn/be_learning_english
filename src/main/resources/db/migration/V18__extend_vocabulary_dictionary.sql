-- Dictionary data (CSV format v1), its topic tree, and lessons that can be found by topic and category.
-- Only adds columns, tables and indexes. The one relaxed rule: a sense may wait for its Vietnamese meaning.

-- Topic tree: GROUP (18) > TOPIC (77) > CATEGORY (480). Rows from the older CSV files keep NULL here.
ALTER TABLE vocabulary_topic ADD COLUMN topic_key VARCHAR(120);
ALTER TABLE vocabulary_topic ADD COLUMN tier VARCHAR(10);
ALTER TABLE vocabulary_topic ADD COLUMN parent_id UUID;
ALTER TABLE vocabulary_topic ADD COLUMN title_en VARCHAR(200);
ALTER TABLE vocabulary_topic ADD COLUMN sort_order INTEGER;
ALTER TABLE vocabulary_topic ADD CONSTRAINT uq_vocabulary_topic_key UNIQUE (topic_key);
ALTER TABLE vocabulary_topic ADD CONSTRAINT fk_vocabulary_topic_parent FOREIGN KEY (parent_id) REFERENCES vocabulary_topic(id);
-- THEME holds topic names of the idiom lists that are not in the tree.
ALTER TABLE vocabulary_topic ADD CONSTRAINT ck_vocabulary_topic_tier
    CHECK ((tier IS NULL AND topic_key IS NULL AND parent_id IS NULL)
        OR (tier IS NOT NULL AND topic_key IS NOT NULL
            AND ((tier IN ('GROUP','THEME') AND parent_id IS NULL) OR (tier IN ('TOPIC','CATEGORY') AND parent_id IS NOT NULL))));
CREATE INDEX ix_vocabulary_topic_parent ON vocabulary_topic(parent_id);

-- One dictionary sense. source_id is NULL for senses of the older CSV files.
ALTER TABLE vocabulary_sense ALTER COLUMN meaning_vi DROP NOT NULL;
ALTER TABLE vocabulary_sense ADD COLUMN source_id UUID;
ALTER TABLE vocabulary_sense ADD CONSTRAINT fk_vocabulary_sense_source FOREIGN KEY (source_id) REFERENCES vocabulary_source(id);
ALTER TABLE vocabulary_sense ADD COLUMN entry_type VARCHAR(20) NOT NULL DEFAULT 'word';
UPDATE vocabulary_sense SET entry_type='collocation' WHERE part_of_speech='collocation';
ALTER TABLE vocabulary_sense ADD CONSTRAINT ck_vocabulary_sense_type
    CHECK (entry_type IN ('word','phrasal_verb','collocation','idiom','phrase','proverb'));
ALTER TABLE vocabulary_sense ADD COLUMN sense_no INTEGER;
ALTER TABLE vocabulary_sense ADD COLUMN base_word VARCHAR(500);
ALTER TABLE vocabulary_sense ADD COLUMN definition_en TEXT;
ALTER TABLE vocabulary_sense ADD COLUMN example_en TEXT;
ALTER TABLE vocabulary_sense ADD COLUMN example_vi TEXT;
ALTER TABLE vocabulary_sense ADD COLUMN ipa_uk VARCHAR(500);
ALTER TABLE vocabulary_sense ADD COLUMN ipa_us VARCHAR(500);
-- Lists use | between values, as in the CSV format.
ALTER TABLE vocabulary_sense ADD COLUMN patterns TEXT;
ALTER TABLE vocabulary_sense ADD COLUMN usage_labels TEXT;
ALTER TABLE vocabulary_sense ADD COLUMN synonyms TEXT;
ALTER TABLE vocabulary_sense ADD COLUMN antonyms TEXT;
-- The level given by the source, A1 and A2 included. NULL means the source gives none.
ALTER TABLE vocabulary_sense ADD COLUMN english_level VARCHAR(2);
ALTER TABLE vocabulary_sense ADD CONSTRAINT ck_vocabulary_sense_level
    CHECK (english_level IS NULL OR english_level IN ('A1','A2','B1','B2','C1','C2'));
ALTER TABLE vocabulary_sense ADD COLUMN meaning_vi_origin VARCHAR(20);
ALTER TABLE vocabulary_sense ADD COLUMN source_url VARCHAR(1000);
ALTER TABLE vocabulary_sense ADD CONSTRAINT ck_vocabulary_sense_content
    CHECK (meaning_vi IS NOT NULL OR definition_en IS NOT NULL);

CREATE TABLE vocabulary_sense_topic (
    sense_id UUID NOT NULL REFERENCES vocabulary_sense(id),
    topic_id UUID NOT NULL REFERENCES vocabulary_topic(id),
    -- TRUE when we chose the topic because the source names none.
    assigned BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (sense_id, topic_id)
);
CREATE INDEX ix_vocabulary_sense_topic_topic ON vocabulary_sense_topic(topic_id);

-- A vocabulary lesson teaches words, idioms or collocations and sits under a topic and its group.
-- topic_key/topic_title stay the smallest unit (the category); lessons of other skills keep NULL.
ALTER TABLE learning_lesson ADD COLUMN lesson_kind VARCHAR(20);
ALTER TABLE learning_lesson ADD CONSTRAINT ck_learning_lesson_kind
    CHECK (lesson_kind IS NULL OR lesson_kind IN ('WORD','IDIOM','COLLOCATION'));
ALTER TABLE learning_lesson ADD COLUMN parent_topic_key VARCHAR(80);
ALTER TABLE learning_lesson ADD COLUMN parent_topic_title VARCHAR(160);
ALTER TABLE learning_lesson ADD COLUMN topic_group_title VARCHAR(160);
UPDATE learning_lesson SET lesson_kind = CASE topic_key WHEN 'idioms' THEN 'IDIOM' WHEN 'collocations' THEN 'COLLOCATION' ELSE 'WORD' END
    WHERE area='VOCABULARY';
CREATE INDEX ix_learning_lesson_browse ON learning_lesson(lesson_kind, parent_topic_key, topic_key, english_level);

-- Tens of thousands of new questions: picking by skill and level, or by knowledge, must not scan them all.
CREATE INDEX ix_question_version_pick ON learning_question_version(area, english_level, retired, id);
CREATE INDEX ix_question_version_knowledge ON learning_question_version(knowledge_key);
-- The lesson pack importer finds each question by its key.
CREATE INDEX ix_authoring_question_key ON authoring_question(question_key);
