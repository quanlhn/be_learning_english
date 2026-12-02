ALTER TABLE learning_question_version ADD COLUMN learner_visible BOOLEAN NOT NULL DEFAULT TRUE;
CREATE TABLE authoring_question_family(question_key VARCHAR(120) PRIMARY KEY);
CREATE TABLE authoring_question (
    id UUID PRIMARY KEY, question_key VARCHAR(120) NOT NULL REFERENCES authoring_question_family(question_key), area VARCHAR(20) NOT NULL,
    english_level VARCHAR(2) NOT NULL, template_key VARCHAR(80) NOT NULL, title VARCHAR(160) NOT NULL,
    status VARCHAR(20) NOT NULL CHECK(status IN ('DRAFT','PENDING_REVIEW','APPROVED','REJECTED')),
    version INTEGER NOT NULL DEFAULT 0, body_json TEXT NOT NULL,
    created_by UUID NOT NULL REFERENCES learner_account(id), updated_by UUID NOT NULL REFERENCES learner_account(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL, updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    review_note VARCHAR(2000), reviewed_by UUID REFERENCES learner_account(id), reviewed_at TIMESTAMP WITH TIME ZONE,
    published_version_id UUID REFERENCES learning_question_version(id)
);
CREATE INDEX ix_authoring_question_filter ON authoring_question(area,status,english_level,updated_at);
CREATE TABLE authoring_event (
    id UUID PRIMARY KEY, draft_id UUID NOT NULL REFERENCES authoring_question(id), actor_id UUID NOT NULL REFERENCES learner_account(id),
    action VARCHAR(30) NOT NULL, version INTEGER NOT NULL, note VARCHAR(2000), created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE authoring_media (
    id UUID PRIMARY KEY REFERENCES shadowing_media(id), uploaded_by UUID NOT NULL REFERENCES learner_account(id),
    title VARCHAR(160) NOT NULL, source_credit VARCHAR(2000) NOT NULL, published BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE authoring_lesson (
    id UUID PRIMARY KEY, title VARCHAR(160) NOT NULL, area VARCHAR(20) NOT NULL, english_level VARCHAR(2) NOT NULL,
    version INTEGER NOT NULL DEFAULT 0, body_json TEXT NOT NULL, status VARCHAR(20) NOT NULL CHECK(status IN ('DRAFT','PUBLISHED')),
    created_by UUID NOT NULL REFERENCES learner_account(id), updated_by UUID NOT NULL REFERENCES learner_account(id),
    published_lesson_id UUID REFERENCES learning_lesson(id), created_at TIMESTAMP WITH TIME ZONE NOT NULL, updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
