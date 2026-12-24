package com.learningenglish.vocabulary;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Operator-only write boundary. No network/file I/O or learning-content publication in the transaction. */
@Service
public class VocabularyImportService {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final ObjectMapper mapper;

    public VocabularyImportService(JdbcTemplate jdbc, PlatformTransactionManager transactions, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(transactions);
        this.mapper = mapper;
    }

    public record BatchResult(String file, UUID batchId, int records, int nonblank, boolean replayed) { }
    public record ImportResult(List<BatchResult> batches) {
        public ImportResult { batches = List.copyOf(batches); }
    }

    public ImportResult importFiles(List<VocabularyImportFiles.File> files) {
        if (files == null || files.isEmpty()) { throw new IllegalArgumentException("No vocabulary files supplied."); }
        return transaction.execute(status -> {
            // Only this feature takes this guard; no account/room/Telegram lock is acquired.
            jdbc.queryForObject("SELECT id FROM vocabulary_import_guard WHERE id=1 FOR UPDATE", Integer.class);
            var results = new ArrayList<BatchResult>();
            for (var file : files) { results.add(importFile(file)); }
            return new ImportResult(results);
        });
    }

    private BatchResult importFile(VocabularyImportFiles.File file) {
        UUID source = id("source", file.name());
        if (!exists("vocabulary_source", source)) {
            jdbc.update("INSERT INTO vocabulary_source(id,source_key,license_code) VALUES (?,?,'UNVERIFIED')",
                    source, "project-csv:" + file.name());
        }
        UUID batch = id("batch", file.name(), file.sha256(), VocabularyImportFiles.VERSION);
        if (exists("vocabulary_import_batch", batch)) {
            Integer actual = jdbc.queryForObject("SELECT COUNT(*) FROM vocabulary_import_record WHERE batch_id=?", Integer.class, batch);
            if (actual == null || actual != file.records().size()) { throw new IllegalStateException("Incomplete vocabulary import batch."); }
            return new BatchResult(file.name(), batch, file.records().size(), file.nonblankCount(), true);
        }
        jdbc.update("INSERT INTO vocabulary_import_batch(id,source_id,file_name,file_sha256,importer_version,record_count,nonblank_count,imported_at) VALUES (?,?,?,?,?,?,?,?)",
                batch, source, file.name(), file.sha256(), VocabularyImportFiles.VERSION,
                file.records().size(), file.nonblankCount(), Timestamp.from(Instant.now()));
        for (var record : file.records()) {
            var row = record.row();
            UUID context = null, pronunciation = null;
            if (row != null) {
                UUID entry = entry(row.headword());
                UUID sense = sense(entry, row);
                UUID topic = topic(row.topic());
                context = id("context", sense.toString(), topic.toString(), file.level());
                if (!exists("vocabulary_sense_context", context)) {
                    jdbc.update("INSERT INTO vocabulary_sense_context(id,sense_id,topic_id,english_level) VALUES (?,?,?,?)",
                            context, sense, topic, file.level());
                }
                if (!row.ipa().isBlank()) { pronunciation = pronunciation(entry, row.ipa()); }
            }
            jdbc.update("INSERT INTO vocabulary_import_record(batch_id,record_number,raw_fields_json,normalization_notes_json,status,context_id,pronunciation_id) VALUES (?,?,?,?,?,?,?)",
                    batch, record.number(), record.rawJson(), record.notesJson(), row == null ? "BLANK" : "IMPORTED", context, pronunciation);
        }
        return new BatchResult(file.name(), batch, file.records().size(), file.nonblankCount(), false);
    }

    public record CollocationResult(int inserted, int unchanged) { }

    /** Adds entries and collocation details without senses. Replays write nothing; changed content fails and rolls back. */
    public CollocationResult importCollocations(VocabularyCollocationFile file) {
        return transaction.execute(status -> {
            jdbc.queryForObject("SELECT id FROM vocabulary_import_guard WHERE id=1 FOR UPDATE", Integer.class);
            UUID source = id("source", file.sourceKey());
            if (!exists("vocabulary_source", source)) {
                jdbc.update("INSERT INTO vocabulary_source(id,source_key,license_code) VALUES (?,?,?)",
                        source, file.sourceKey(), file.licenseCode());
            }
            int inserted = 0;
            for (var row : file.rows()) {
                UUID entry = entry(row.headword());
                var stored = jdbc.query("SELECT source_id,source_no,word_1,pos_1,word_2,pos_2,phrase_pos,pattern FROM vocabulary_collocation WHERE entry_id=?",
                        (rs, index) -> {
                            requireEqual(source.toString(), rs.getObject(1, UUID.class).toString());
                            return new VocabularyCollocationFile.Row(rs.getInt(2), row.headword(), rs.getString(3), rs.getString(4),
                                    rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8));
                        }, entry);
                if (stored.isEmpty()) {
                    jdbc.update("INSERT INTO vocabulary_collocation(entry_id,source_id,source_no,word_1,pos_1,word_2,pos_2,phrase_pos,pattern) VALUES (?,?,?,?,?,?,?,?,?)",
                            entry, source, row.sourceNo(), row.word1(), row.pos1(), row.word2(), row.pos2(), row.phrasePos(), row.pattern());
                    inserted++;
                } else { requireEqual(row.toString(), stored.get(0).toString()); }
            }
            return new CollocationResult(inserted, file.rows().size() - inserted);
        });
    }

    private UUID entry(String headword) {
        // Identity retains case (e.g. Polish/polish); lookup_text is the separate case-folded search value.
        String normalized = VocabularyCsvNormalizer.clean(headword);
        String hash = hash("en", normalized);
        UUID id = id("entry", "en", normalized);
        if (!exists("vocabulary_entry", id)) {
            jdbc.update("INSERT INTO vocabulary_entry(id,language_code,headword,normalized_headword,lookup_text,content_hash) VALUES (?,'en',?,?,?,?)",
                    id, headword, normalized, VocabularyCsvNormalizer.lookup(normalized), hash);
        } else {
            requireEqual(normalized, jdbc.queryForObject("SELECT normalized_headword FROM vocabulary_entry WHERE id=?", String.class, id));
        }
        return id;
    }

    private UUID sense(UUID entry, VocabularyCsvNormalizer.Row row) {
        String meaning = VocabularyCsvNormalizer.clean(row.meaningVi());
        String hash = hash(row.partOfSpeech(), meaning);
        UUID id = id("sense", entry.toString(), row.partOfSpeech(), meaning);
        if (!exists("vocabulary_sense", id)) {
            jdbc.update("INSERT INTO vocabulary_sense(id,entry_id,part_of_speech,meaning_vi,content_hash,review_status) VALUES (?,?,?,?,?,'DRAFT')",
                    id, entry, row.partOfSpeech(), meaning, hash);
        } else {
            requireEqual(meaning, jdbc.queryForObject("SELECT meaning_vi FROM vocabulary_sense WHERE id=?", String.class, id));
        }
        return id;
    }

    private UUID topic(String title) {
        String normalized = VocabularyCsvNormalizer.lookup(title);
        UUID id = id("topic", normalized);
        if (!exists("vocabulary_topic", id)) {
            jdbc.update("INSERT INTO vocabulary_topic(id,title,normalized_title,content_hash) VALUES (?,?,?,?)",
                    id, title, normalized, hash(normalized));
        } else {
            requireEqual(normalized, jdbc.queryForObject("SELECT normalized_title FROM vocabulary_topic WHERE id=?", String.class, id));
        }
        return id;
    }

    private UUID pronunciation(UUID entry, String ipa) {
        UUID id = id("pronunciation", entry.toString(), ipa);
        if (!exists("vocabulary_pronunciation", id)) {
            jdbc.update("INSERT INTO vocabulary_pronunciation(id,entry_id,ipa,content_hash) VALUES (?,?,?,?)", id, entry, ipa, hash(ipa));
        } else {
            requireEqual(ipa, jdbc.queryForObject("SELECT ipa FROM vocabulary_pronunciation WHERE id=?", String.class, id));
        }
        return id;
    }

    private boolean exists(String table, UUID id) {
        // table names are fixed internal literals, never CSV/request input.
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT COUNT(*) > 0 FROM " + table + " WHERE id=?", Boolean.class, id));
    }

    private UUID id(String... values) { return UUID.nameUUIDFromBytes(serialized(values)); }
    private String hash(String... values) { return VocabularyImportFiles.sha256(serialized(values)); }

    private byte[] serialized(String[] values) {
        try { return mapper.writeValueAsString(values).getBytes(StandardCharsets.UTF_8); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Cannot encode vocabulary identity.", exception); }
    }

    private void requireEqual(String expected, String actual) {
        if (!expected.equals(actual)) { throw new IllegalStateException("Vocabulary identity conflicts with stored content; inspect database privately."); }
    }
}
