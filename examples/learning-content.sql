-- SRS-derived LOCAL/TEST examples, not a production curriculum.
-- Apply manually only after V3, using your existing database tool and a dedicated scratch database.
-- This file is not on the application classpath and is never executed automatically.
-- Treat question-version rows as immutable: publish a new UUID/revision instead of editing an assigned version.
BEGIN;

INSERT INTO learning_question_version
    (id, question_key, revision, area, english_level, knowledge_key, knowledge_title, approved, definition_json)
VALUES (
    '10000000-0000-0000-0000-000000000001', 'example-make-a-decision', 1, 'VOCABULARY', 'B2',
    'collocation.make-a-decision', 'Cụm make a decision', TRUE,
    '{"type":"TEXT_INPUT","prompt":{"instruction":"Điền từ phù hợp vào chỗ trống.","text":"We need to ___ a decision today.","context":null,"options":[],"tiles":[],"sentences":[],"errorSegments":[],"audioUrl":null},"rules":{"acceptedText":["make"],"correctOptionIds":[],"acceptedOrders":[],"correctEvidenceIds":[],"errorSegmentId":null,"caseSensitive":false,"ignoreTerminalPunctuation":true},"explanation":"Dùng cụm make a decision, không dùng do a decision.","example":"We need to make a decision today.","transcript":null}'
);
INSERT INTO learning_lesson
    (id, title, objective, example, topic_key, topic_title, area, english_level, published)
VALUES ('20000000-0000-0000-0000-000000000001', 'Cụm từ ra quyết định', 'Luyện cụm make a decision.',
    'We made a decision yesterday.', 'decisions', 'Ra quyết định', 'VOCABULARY', 'B2', TRUE);
INSERT INTO learning_lesson_question (lesson_id, position, question_version_id)
VALUES ('20000000-0000-0000-0000-000000000001', 0, '10000000-0000-0000-0000-000000000001');

INSERT INTO learning_question_version
    (id, question_key, revision, area, english_level, knowledge_key, knowledge_title, approved, definition_json)
VALUES (
    '10000000-0000-0000-0000-000000000002', 'example-reading-evidence', 1, 'READING', 'C1',
    'reading.identify-evidence', 'Chọn căn cứ trong đoạn đọc', TRUE,
    '{"type":"READING_EVIDENCE","prompt":{"instruction":"Chọn đáp án và câu làm căn cứ.","text":"How does Mai travel to work?","context":null,"options":[{"id":"a","text":"By train"},{"id":"b","text":"By car"}],"tiles":[],"sentences":[{"id":"s1","text":"Mai takes the train to work."},{"id":"s2","text":"She enjoys reading."}],"errorSegments":[],"audioUrl":null},"rules":{"acceptedText":[],"correctOptionIds":["a"],"acceptedOrders":[],"correctEvidenceIds":["s1"],"errorSegmentId":null,"caseSensitive":false,"ignoreTerminalPunctuation":false},"explanation":"Câu đầu tiên cho biết Mai đi làm bằng tàu.","example":"Mai takes the train to work.","transcript":null}'
);
INSERT INTO learning_lesson
    (id, title, objective, example, topic_key, topic_title, area, english_level, published)
VALUES ('20000000-0000-0000-0000-000000000002', 'Chọn bằng chứng', 'Tìm câu trong đoạn làm căn cứ cho đáp án.',
    'The first sentence supports the answer.', 'transport', 'Đi lại', 'READING', 'C1', TRUE);
INSERT INTO learning_lesson_question (lesson_id, position, question_version_id)
VALUES ('20000000-0000-0000-0000-000000000002', 0, '10000000-0000-0000-0000-000000000002');

COMMIT;
