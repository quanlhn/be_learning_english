# Local/test learning content

[learning-content.sql](learning-content.sql) contains two SRS-based technical examples (Vocabulary B2 and Reading C1). They are examples of the content format, not a pedagogically reviewed curriculum. Nothing imports this file at startup or includes it in the application JAR.

After Flyway V3 has run on a **dedicated local/test scratch database**, inspect the SQL and execute it once using your existing DB tool. It contains no credentials and performs no deletion. Reapplying it fails its fixed unique IDs instead of overwriting existing question history. Do not run it on production or an unrelated database.

Source JSON structure: `QuestionDefinition.java`; allowed interaction types and payloads: [.ai/tasks/LEARNING-001/API.md](../.ai/tasks/LEARNING-001/API.md). Production content must have explicit review/approval, real media URLs when required, stable knowledge keys and immutable version IDs/revisions. Create new question versions when changing a key or explanation; update only the lesson's current references. Existing attempts keep their assigned version IDs.

Real Listening/Pronunciation audio is an input from content authors. The backend does not synthesize audio, upload personal recordings or perform speech recognition. Test fixtures use placeholder media paths solely to verify metadata/transcript and scoring contracts. Angular owns audio retry and local microphone recording/playback; it submits only COMPLETED/SKIPPED for self-recording activities.
