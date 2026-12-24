# Learning module rebuild result

2026-12-23. Working tree only; no commit, push or deploy. Local PostgreSQL only.

- V16: lesson theory, order, minutes and key; retired question versions; learner notes; `learning_content_source`.
- API: topics with progress, recommendations with a reason, lesson theory and sources, lesson note, bulk approve/publish (100 per call, one result per item), ids for "select all", used sources.
- Grading: curly apostrophes count as straight ones; identical tiles in a sentence-order question are interchangeable (five questions could be marked wrong before).
- [Lesson pack](../../../data/lesson-pack-v1/README.md): 136 lessons / 1,146 questions. Grammar 37, Pronunciation 33, Reading 32, Listening 34. Uses 34 recordings, 23 texts, 219 words.
- Local import: all 136 published, 0 failed. 120 older C1 lessons hidden, not deleted. Vocabulary lessons unchanged.

Verification: standard suite 91 unit + 132 integration, reference suite 93 + 138, no failures. `LessonPackIT` imports the whole pack and grades every correct answer.

Limits: content was written by Claude and published without a human review, as the user asked. Generated speech was not listened to. No C2 lessons for Grammar and Pronunciation. Vocabulary, collocation and idiom lessons wait for the dictionary download.
