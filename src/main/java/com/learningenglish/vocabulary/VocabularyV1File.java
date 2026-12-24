package com.learningenglish.vocabulary;

import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** One CSV of docs/VOCABULARY-CSV-SPEC.md (format v1): one row per sense, one source per file. Read and checked before any write. */
public record VocabularyV1File(String name, String sha256, String sourceKey, String licenseCode, List<Row> rows) {
    static final List<String> HEADER = List.of("headword", "entry_type", "base_word", "part_of_speech", "sense_no", "ipa_uk", "ipa_us",
            "meaning_vi", "definition_en", "example_en", "example_vi", "pattern", "usage_labels", "synonyms", "antonyms",
            "english_level", "topic", "meaning_vi_origin", "source_key", "source_url", "license_code", "scraped_at");
    private static final Set<String> TYPES = Set.of("word", "phrasal_verb", "collocation", "idiom", "phrase", "proverb");
    /** The format leaves A1 and A2 blank; files that keep them are accepted so no known level is lost. */
    private static final Set<String> LEVELS = Set.of("A1", "A2", "B1", "B2", "C1", "C2");
    private static final int MAX_BYTES = 40 * 1024 * 1024;

    public VocabularyV1File { rows = List.copyOf(rows); }

    /** Absent optional values are null. */
    public record Row(String headword, String entryType, String baseWord, String partOfSpeech, int senseNo, String ipaUk, String ipaUs,
            String meaningVi, String definitionEn, String exampleEn, String exampleVi, String patterns, String usageLabels,
            String synonyms, String antonyms, String level, List<String> topics, String meaningOrigin, String sourceUrl) { }

    public static VocabularyV1File read(Path path) throws IOException {
        byte[] bytes = bytes(path);
        List<Row> rows = new ArrayList<>();
        Set<List<Object>> keys = new HashSet<>();
        String source = null, license = null;
        for (var record : records(bytes, HEADER)) {
            int line = record.number();
            Map<String, String> field = record.fields();
            Row row = row(field, line);
            check(keys.add(List.of(row.headword(), row.entryType(), row.partOfSpeech(), row.senseNo())), line, "repeats a sense number");
            check(source == null || source.equals(field.get("source_key")), line, "has another source_key");
            check(license == null || license.equals(field.get("license_code")), line, "has another license_code");
            source = required(field, "source_key", 160, line);
            license = required(field, "license_code", 80, line);
            rows.add(row);
        }
        if (rows.isEmpty()) { throw new IOException("Vocabulary CSV has no rows."); }
        return new VocabularyV1File(path.getFileName().toString(), VocabularyImportFiles.sha256(bytes), source, license, rows);
    }

    private static Row row(Map<String, String> field, int line) throws IOException {
        String type = field.get("entry_type"), level = optional(field, "english_level", 2, line);
        check(TYPES.contains(type), line, "has an unknown entry_type");
        check(level == null || LEVELS.contains(level), line, "has an unknown english_level");
        String meaning = optional(field, "meaning_vi", 60_000, line), definition = optional(field, "definition_en", 60_000, line);
        check(meaning != null || definition != null, line, "has neither meaning_vi nor definition_en");
        int senseNo;
        try { senseNo = Integer.parseInt(field.get("sense_no")); } catch (NumberFormatException invalid) { senseNo = 0; }
        check(senseNo > 0, line, "has an invalid sense_no");
        String topics = optional(field, "topic", 5_000, line);
        return new Row(required(field, "headword", 500, line), type, optional(field, "base_word", 500, line),
                required(field, "part_of_speech", 80, line), senseNo, optional(field, "ipa_uk", 500, line), optional(field, "ipa_us", 500, line),
                meaning, definition, optional(field, "example_en", 60_000, line), optional(field, "example_vi", 60_000, line),
                optional(field, "pattern", 60_000, line), optional(field, "usage_labels", 5_000, line), optional(field, "synonyms", 60_000, line),
                optional(field, "antonyms", 60_000, line), level, topics == null ? List.of() : Arrays.stream(topics.split("\\|")).distinct().toList(),
                optional(field, "meaning_vi_origin", 20, line), optional(field, "source_url", 1000, line));
    }

    record Record(int number, Map<String, String> fields) { }

    static byte[] bytes(Path path) throws IOException {
        if (!Files.isRegularFile(path) || Files.size(path) > MAX_BYTES) { throw new IOException("CSV must be a regular file of at most 40 MiB."); }
        return Files.readAllBytes(path);
    }

    /** Rows of a UTF-8 CSV with exactly this header; number is the CSV record, the header being 1. */
    static List<Record> records(byte[] bytes, List<String> header) throws IOException {
        String text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        List<List<String>> lines = new VocabularyCsvReader().read(new StringReader(text));
        if (lines.isEmpty() || !lines.get(0).equals(header)) { throw new IOException("CSV header must be: " + String.join(",", header)); }
        List<Record> result = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            check(lines.get(i).size() == header.size(), i + 1, "has " + lines.get(i).size() + " columns");
            Map<String, String> fields = new HashMap<>();
            for (int column = 0; column < header.size(); column++) {
                fields.put(header.get(column), VocabularyCsvNormalizer.clean(lines.get(i).get(column)));
            }
            result.add(new Record(i + 1, fields));
        }
        return result;
    }

    static String required(Map<String, String> field, String name, int length, int line) throws IOException {
        String value = optional(field, name, length, line);
        check(value != null, line, "has no " + name);
        return value;
    }
    static String optional(Map<String, String> field, String name, int length, int line) throws IOException {
        String value = field.get(name);
        check(value.length() <= length, line, "has a " + name + " longer than " + length);
        return value.isEmpty() ? null : value;
    }
    static void check(boolean valid, int line, String problem) throws IOException {
        if (!valid) { throw new IOException("CSV record " + line + " " + problem + "."); }
    }
}
