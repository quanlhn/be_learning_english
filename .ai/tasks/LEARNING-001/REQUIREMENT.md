# LEARNING-001 — flow 02 traceability

Verified 2026-11-19 against [SRS v1.1](../../../SRS-Website-Hoc-Tieng-Anh.docx), paragraphs 51–110 in `.ai/generated/srs-extracted.txt`.

| SRS | Backend implementation/evidence |
|---|---|
| FR-02.01/02 | Five account StudyArea values, effective/explicit level, topic/page filters, objectives/examples and per-owner lesson state; catalog integration tests |
| FR-02.03; AC-02.01 | Atomic answer/feedback/transcript + per-owner/knowledge review inbox; wrong Listening B2 test and retry/upsert tests |
| Scenario 1–3; AC-02.02 | Version-pinned attempts, start/current/history/continue/result endpoints; resume at question 3 with two exact answers saved |
| FR-02.04–06; AC-02.03 | WORD_ASSEMBLY/SINGLE_CHOICE/TEXT_INPUT; tile identity/permutation/input completeness; draft GET and incomplete POST create no rows; persisted original selection/feedback |
| FR-02.07–09; AC-02.04 | SENTENCE_ORDER approved permutations and ERROR_CORRECTION segment+replacement; both SRS orders pass, unapproved order fails and enters Grammar review |
| FR-02.10/11; AC-02.05 | SINGLE_CHOICE supports phoneme/syllable IDs; SELF_RECORDING COMPLETED/SKIPPED, ungraded; two scored + one activity -> 1/2, separate activity status |
| FR-02.12/13; AC-02.06 | READING_EVIDENCE checks choice + sentence separately, returns answerCorrect/evidenceCorrect and approved evidence IDs after submit |
| FR-02.14 | Listening media reference in prompt, transcript/explanation only in saved feedback after valid submit |
| ALT-02.01/02 | Empty catalog; failed media GET and draft reads do not change progress; browser handles audio retry/local mic; invalid/incomplete input rejected without a grade; retry uses same request UUID |
| SYS-02 | Own-account attempts/results/answers/inbox; no other owner IDs accepted; immutable question versions pinned at start and verified after lesson revision changes |
| SYS-03 | Saved immutable result snapshot by owner/request UUID; same payload replay, conflict for reuse; unique constraints + owner/attempt locks tested with concurrent requests |

[QuestionGraderTest](../../../src/test/java/com/learningenglish/learning/QuestionGraderTest.java), [QuestionCodecTest](../../../src/test/java/com/learningenglish/learning/QuestionCodecTest.java), [LearningFlowIT](../../../src/test/java/com/learningenglish/learning/LearningFlowIT.java), [LearningAtomicityIT](../../../src/test/java/com/learningenglish/learning/LearningAtomicityIT.java). [API/client boundary](API.md), [result](RESULT.md).

Angular interaction/rendering, real media sourcing/hosting, local browser recordings, production curriculum/approval UI and full flow 03 review grading/scheduling are outside this backend task. Minimal review inbox exists specifically to satisfy flow 02's wrong-answer integration.
