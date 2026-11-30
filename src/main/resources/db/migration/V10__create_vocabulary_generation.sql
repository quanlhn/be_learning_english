CREATE TABLE vocabulary_generation_run (
    id UUID PRIMARY KEY,
    specification_json TEXT NOT NULL,
    generator_version VARCHAR(40) NOT NULL,
    plan_json TEXT NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('DRAFT','PUBLISHED')),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE,
    reviewed_hash VARCHAR(64),
    CHECK ((status='DRAFT' AND published_at IS NULL AND reviewed_hash IS NULL)
        OR (status='PUBLISHED' AND published_at IS NOT NULL AND reviewed_hash=content_hash))
);
CREATE TABLE vocabulary_generated_lesson (
    generation_id UUID NOT NULL REFERENCES vocabulary_generation_run(id),
    lesson_id UUID NOT NULL UNIQUE REFERENCES learning_lesson(id),
    lesson_number INTEGER NOT NULL CHECK (lesson_number >= 0),
    PRIMARY KEY(generation_id, lesson_id),
    UNIQUE(generation_id, lesson_number)
);
CREATE TABLE vocabulary_question_origin (
    generation_id UUID NOT NULL,
    lesson_id UUID NOT NULL,
    position INTEGER NOT NULL CHECK (position >= 0 AND position < 50),
    context_id UUID NOT NULL REFERENCES vocabulary_sense_context(id),
    draft_question_version_id UUID NOT NULL UNIQUE REFERENCES learning_question_version(id),
    published_question_version_id UUID UNIQUE REFERENCES learning_question_version(id),
    PRIMARY KEY(generation_id, lesson_id, position),
    UNIQUE(generation_id, context_id),
    FOREIGN KEY(generation_id, lesson_id) REFERENCES vocabulary_generated_lesson(generation_id, lesson_id)
);
