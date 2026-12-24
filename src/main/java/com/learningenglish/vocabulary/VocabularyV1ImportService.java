package com.learningenglish.vocabulary;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Writes dictionary senses of format v1 and their topic tree. A sense is identified by its source, headword, type, part of speech and
 * definition, or its number when it has no definition. The Vietnamese meaning is not part of it, so a corrected translation, level or
 * topic updates the same row when the file is imported again.
 */
public class VocabularyV1ImportService {
    static final String VERSION = "vocab-v1";
    private static final int BATCH = 1000;
    private static final String CONTENT = "part_of_speech,meaning_vi,entry_type,sense_no,base_word,definition_en,example_en,example_vi,ipa_uk,ipa_us,"
            + "patterns,usage_labels,synonyms,antonyms,english_level,meaning_vi_origin,source_url";
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final ObjectMapper mapper;

    public VocabularyV1ImportService(JdbcTemplate jdbc, PlatformTransactionManager transactions, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(transactions);
        this.mapper = mapper;
    }

    /** @param missing senses of this source that are in the database but no longer in the file; they are kept */
    public record FileResult(String file, int rows, int inserted, int updated, int topicLinks, int untranslated, int missing) { }

    /** @param assigned topic keys (TOPIC tier) per headword for senses whose source names no topic */
    public List<FileResult> importAll(VocabularyTopicFile topics, List<VocabularyV1File> files, Map<String, String> assigned) {
        return transaction.execute(status -> {
            jdbc.queryForObject("SELECT id FROM vocabulary_import_guard WHERE id=1 FOR UPDATE", Integer.class);
            topics(topics);
            var tree = new Tree(topics);
            return files.stream().map(file -> file(file, tree, assigned)).toList();
        });
    }

    private void topics(VocabularyTopicFile file) {
        int order = 0;
        // Parents come first; the file may list them in any order.
        for (String tier : List.of("GROUP", "TOPIC", "CATEGORY")) {
            for (var node : file.nodes()) {
                if (node.tier().equals(tier)) { topic(node.key(), tier, node.parentKey(), node.titleEn(), node.titleVi(), order++); }
            }
        }
    }

    private UUID topic(String key, String tier, String parentKey, String titleEn, String titleVi, int order) {
        UUID id = topicId(key);
        UUID parent = parentKey == null ? null : topicId(parentKey);
        String normalized = VocabularyCsvNormalizer.lookup(titleVi);
        if (jdbc.update("UPDATE vocabulary_topic SET title=?,normalized_title=?,parent_id=?,title_en=?,sort_order=? WHERE id=?",
                titleVi, normalized, parent, titleEn, order, id) == 0) {
            jdbc.update("INSERT INTO vocabulary_topic(id,title,normalized_title,content_hash,topic_key,tier,parent_id,title_en,sort_order) VALUES (?,?,?,?,?,?,?,?,?)",
                    id, titleVi, normalized, hash("topic-v1", key), key, tier, parent, titleEn, order);
        }
        return id;
    }

    /** Finds a topic by the Vietnamese name used in the CSV. */
    private final class Tree {
        private final Map<String, UUID> categories = new HashMap<>(), topics = new HashMap<>(), groups = new HashMap<>(), themes = new HashMap<>();
        private final Set<String> keys = new HashSet<>();
        Tree(VocabularyTopicFile file) {
            for (var node : file.nodes()) {
                var tier = switch (node.tier()) { case "CATEGORY" -> categories; case "TOPIC" -> topics; default -> groups; };
                if (tier.put(VocabularyCsvNormalizer.lookup(node.titleVi()), topicId(node.key())) != null) {
                    throw new IllegalStateException("Two topics are named " + node.titleVi() + ".");
                }
                keys.add(node.key());
            }
        }
        /** Most specific tier first for a file that names categories; the idiom lists name whole topics. */
        UUID find(String name, boolean namesCategories) {
            String key = VocabularyCsvNormalizer.lookup(name);
            for (var tier : namesCategories ? List.of(categories) : List.of(topics, groups, categories)) {
                if (tier.containsKey(key)) { return tier.get(key); }
            }
            if (namesCategories) { throw new IllegalStateException("Unknown category: " + name); }
            return themes.computeIfAbsent(key, ignored -> topic("theme:" + key, "THEME", null, null, name, 10_000));
        }
        UUID assigned(String key) {
            if (!keys.contains("topic:" + key)) { throw new IllegalStateException("Unknown assigned topic: " + key); }
            return topicId("topic:" + key);
        }
    }

    private FileResult file(VocabularyV1File file, Tree tree, Map<String, String> assigned) {
        UUID source = id("source", file.sourceKey());
        if (count("vocabulary_source", source) == 0) {
            jdbc.update("INSERT INTO vocabulary_source(id,source_key,license_code) VALUES (?,?,?)", source, file.sourceKey(), file.licenseCode());
        }
        Map<UUID, String> headwords = new LinkedHashMap<>();
        file.rows().forEach(row -> headwords.putIfAbsent(entryId(row.headword()), row.headword()));
        Set<UUID> entries = ids("SELECT id FROM vocabulary_entry");
        jdbc.batchUpdate("INSERT INTO vocabulary_entry(id,language_code,headword,normalized_headword,lookup_text,content_hash) VALUES (?,'en',?,?,?,?)",
                headwords.entrySet().stream().filter(entry -> !entries.contains(entry.getKey())).toList(), BATCH, (statement, entry) -> {
                    statement.setObject(1, entry.getKey());
                    statement.setString(2, entry.getValue());
                    statement.setString(3, entry.getValue());
                    statement.setString(4, VocabularyCsvNormalizer.lookup(entry.getValue()));
                    statement.setString(5, hash("en", entry.getValue()));
                });

        Set<UUID> known = ids("SELECT id FROM vocabulary_sense WHERE source_id=?", source);
        Map<UUID, Object[]> added = new LinkedHashMap<>(), changed = new LinkedHashMap<>();
        Map<UUID, Set<UUID>> links = new LinkedHashMap<>(), guesses = new LinkedHashMap<>();
        Map<List<String>, Integer> repeats = new HashMap<>();
        boolean namesCategories = file.sourceKey().equals("oxford-topics");
        for (var row : file.rows()) {
            // A source may list the same definition twice for one word; both rows are kept.
            String definition = row.definitionEn();
            int repeat = definition == null ? row.senseNo() : repeats.merge(List.of(row.headword(), row.entryType(), row.partOfSpeech(), definition), 1, Integer::sum);
            UUID entry = entryId(row.headword());
            UUID sense = id("sense-v1", file.sourceKey(), row.headword(), row.entryType(), row.partOfSpeech(),
                    definition == null ? "number" : "definition", definition == null ? "" : definition, String.valueOf(repeat));
            Object[] content = { row.partOfSpeech(), row.meaningVi(), row.entryType(), row.senseNo(), row.baseWord(), row.definitionEn(), row.exampleEn(),
                    row.exampleVi(), row.ipaUk(), row.ipaUs(), row.patterns(), row.usageLabels(), row.synonyms(), row.antonyms(), row.level(),
                    row.meaningOrigin(), row.sourceUrl() };
            var target = known.contains(sense) ? changed : added;
            Object[] keys = target == added ? new Object[] { sense, entry, source, hash(sense.toString()) } : new Object[] { sense };
            target.put(sense, target == added ? join(keys, content) : join(content, keys));
            var own = links.computeIfAbsent(sense, key -> new LinkedHashSet<>());
            row.topics().forEach(name -> own.add(tree.find(name, namesCategories)));
            String guess = own.isEmpty() ? assigned.get(row.headword()) : null;
            if (guess != null) { guesses.computeIfAbsent(sense, key -> new LinkedHashSet<>()).add(tree.assigned(guess)); }
        }
        jdbc.batchUpdate("INSERT INTO vocabulary_sense(id,entry_id,source_id,content_hash," + CONTENT + ") VALUES (?" + ",?".repeat(20) + ")", List.copyOf(added.values()));
        String columns = CONTENT.replace(",", "=?,") + "=?";
        String differs = Arrays.stream(CONTENT.split(",")).map(column -> column + " IS DISTINCT FROM ?").collect(Collectors.joining(" OR "));
        int updated = Arrays.stream(jdbc.batchUpdate("UPDATE vocabulary_sense SET " + columns + " WHERE id=? AND (" + differs + ")",
                changed.values().stream().map(values -> join(values, Arrays.copyOf(values, values.length - 1))).toList())).sum();

        jdbc.update("DELETE FROM vocabulary_sense_topic WHERE sense_id IN (SELECT id FROM vocabulary_sense WHERE source_id=?)", source);
        List<Object[]> rows = new ArrayList<>();
        links.forEach((sense, topics) -> topics.forEach(topic -> rows.add(new Object[] { sense, topic, false })));
        guesses.forEach((sense, topics) -> topics.forEach(topic -> rows.add(new Object[] { sense, topic, true })));
        jdbc.batchUpdate("INSERT INTO vocabulary_sense_topic(sense_id,topic_id,assigned) VALUES (?,?,?)", rows);

        UUID batch = id("batch", file.name(), file.sha256(), VERSION);
        if (count("vocabulary_import_batch", batch) == 0) {
            jdbc.update("INSERT INTO vocabulary_import_batch(id,source_id,file_name,file_sha256,importer_version,record_count,nonblank_count,imported_at) VALUES (?,?,?,?,?,?,?,?)",
                    batch, source, file.name(), file.sha256(), VERSION, file.rows().size(), file.rows().size(), Timestamp.from(Instant.now()));
        }
        known.removeAll(links.keySet());
        return new FileResult(file.name(), file.rows().size(), added.size(), updated, rows.size(),
                (int) file.rows().stream().filter(row -> row.meaningVi() == null).count(), known.size());
    }

    private static Object[] join(Object[] first, Object[] second) {
        Object[] all = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, all, first.length, second.length);
        return all;
    }
    private Set<UUID> ids(String sql, Object... arguments) {
        Set<UUID> result = new HashSet<>();
        jdbc.query(sql, row -> { result.add(row.getObject(1, UUID.class)); }, arguments);
        return result;
    }
    private int count(String table, UUID id) { return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE id=?", Integer.class, id); }
    /** Same identity as VocabularyImportService, so one headword stays one entry across all importers. */
    private UUID entryId(String headword) { return id("entry", "en", headword); }
    private UUID topicId(String key) { return id("topic-v1", key); }
    private UUID id(String... values) { return UUID.nameUUIDFromBytes(serialized(values)); }
    private String hash(String... values) { return VocabularyImportFiles.sha256(serialized(values)); }
    private byte[] serialized(String[] values) {
        try { return mapper.writeValueAsString(values).getBytes(StandardCharsets.UTF_8); }
        catch (JsonProcessingException impossible) { throw new IllegalStateException("Cannot encode vocabulary identity.", impossible); }
    }
}
