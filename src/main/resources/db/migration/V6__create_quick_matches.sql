CREATE TABLE match_room (
    id UUID PRIMARY KEY, code VARCHAR(16) NOT NULL UNIQUE, host_id UUID NOT NULL REFERENCES learner_account(id),
    request_id UUID NOT NULL, request_json TEXT NOT NULL,
    area VARCHAR(20) NOT NULL CHECK (area IN ('VOCABULARY','GRAMMAR','PRONUNCIATION','READING','LISTENING')),
    english_level VARCHAR(2) NOT NULL CHECK (english_level IN ('B1','B2','C1','C2')),
    question_count INTEGER NOT NULL CHECK (question_count BETWEEN 1 AND 20),
    seconds_per_question INTEGER NOT NULL CHECK (seconds_per_question BETWEEN 5 AND 120),
    max_players INTEGER NOT NULL CHECK (max_players BETWEEN 2 AND 8),
    status VARCHAR(16) NOT NULL CHECK (status IN ('WAITING','RUNNING','FINISHED')),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL, started_at TIMESTAMP WITH TIME ZONE,
    ends_at TIMESTAMP WITH TIME ZONE, finished_at TIMESTAMP WITH TIME ZONE,
    UNIQUE (host_id, request_id)
);
CREATE INDEX ix_match_due ON match_room(status, ends_at);
CREATE TABLE match_room_question (
    room_id UUID NOT NULL REFERENCES match_room(id), position INTEGER NOT NULL CHECK (position >= 0),
    question_version_id UUID NOT NULL REFERENCES learning_question_version(id),
    PRIMARY KEY (room_id, position), UNIQUE (room_id, question_version_id)
);
CREATE TABLE match_player (
    id UUID PRIMARY KEY, room_id UUID NOT NULL REFERENCES match_room(id), account_id UUID NOT NULL REFERENCES learner_account(id),
    display_name VARCHAR(60) NOT NULL, ready BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (room_id, account_id)
);
CREATE TABLE match_answer (
    id UUID PRIMARY KEY, room_id UUID NOT NULL, account_id UUID NOT NULL,
    position INTEGER NOT NULL CHECK (position > 0), request_id UUID NOT NULL,
    question_version_id UUID NOT NULL REFERENCES learning_question_version(id), correct BOOLEAN NOT NULL,
    elapsed_millis BIGINT NOT NULL CHECK (elapsed_millis >= 0), submitted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    answer_json TEXT NOT NULL, receipt_json TEXT NOT NULL,
    FOREIGN KEY (room_id, account_id) REFERENCES match_player(room_id, account_id),
    UNIQUE (room_id, account_id, position), UNIQUE (room_id, account_id, request_id)
);
