package com.learningenglish.vocabulary;

import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Reads and validates a cleaned collocation CSV (with header) before a database transaction is opened. */
public record VocabularyCollocationFile(String name, String sourceKey, String licenseCode, List<Row> rows) {
    static final List<String> COLUMNS = List.of("source_no", "headword", "word_1", "pos_1", "word_2", "pos_2",
            "phrase_pos", "pattern", "source_key", "license_code");
    private static final Set<String> WORD_POS = Set.of("noun", "verb", "past_participle", "adjective", "adverb");
    private static final Set<String> PHRASE_POS = Set.of("noun", "verb", "adjective", "adverb");
    private static final long MAX_BYTES = 20L * 1024 * 1024;

    /** pattern is null when the source gives no variant or following preposition. */
    public record Row(int sourceNo, String headword, String word1, String pos1, String word2, String pos2,
            String phrasePos, String pattern) { }

    public VocabularyCollocationFile { rows = List.copyOf(rows); }

    public static VocabularyCollocationFile read(Path path) throws IOException {
        if (!Files.isRegularFile(path) || Files.size(path) > MAX_BYTES) {
            throw new IOException("Collocation CSV must be a regular file of at most 20 MiB.");
        }
        String text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(Files.readAllBytes(path))).toString();
        var records = new VocabularyCsvReader().read(new StringReader(text));
        if (records.size() < 2 || !records.get(0).equals(COLUMNS)) {
            throw new IOException("Collocation CSV needs data and exactly this header: " + String.join(",", COLUMNS));
        }
        var rows = new ArrayList<Row>();
        var numbers = new HashSet<Integer>();
        var headwords = new HashSet<String>();
        String source = null, license = null;
        for (int i = 1; i < records.size(); i++) {
            var fields = records.get(i);
            int record = i + 1;
            require(fields.size() == COLUMNS.size(), record, "expected " + COLUMNS.size() + " fields");
            for (String field : fields) {
                require(field.equals(VocabularyCsvNormalizer.clean(field)), record, "text is not NFC or has extra whitespace");
            }
            require(fields.get(0).matches("[1-9]\\d{0,8}"), record, "source_no must be a positive integer");
            var row = new Row(Integer.parseInt(fields.get(0)), fields.get(1), fields.get(2), fields.get(3), fields.get(4),
                    fields.get(5), fields.get(6), fields.get(7).isEmpty() ? null : fields.get(7));
            length(row.headword(), 500, record, "headword");
            length(row.word1(), 100, record, "word_1");
            length(row.word2(), 100, record, "word_2");
            require(!row.headword().matches(".*[()/].*"), record, "headword must not contain ( ) or /");
            require(WORD_POS.contains(row.pos1()) && WORD_POS.contains(row.pos2()), record, "unknown pos_1 or pos_2");
            require(PHRASE_POS.contains(row.phrasePos()), record, "unknown phrase_pos");
            if (row.pattern() != null) { length(row.pattern(), 500, record, "pattern"); }
            require(numbers.add(row.sourceNo()), record, "duplicate source_no");
            require(headwords.add(row.headword()), record, "duplicate headword");
            if (source == null) {
                source = fields.get(8);
                license = fields.get(9);
                require(source.matches("[a-z0-9-]{1,160}"), record, "source_key must match [a-z0-9-]+");
                length(license, 80, record, "license_code");
            }
            require(source.equals(fields.get(8)) && license.equals(fields.get(9)), record, "one file must have one source_key and license_code");
            rows.add(row);
        }
        return new VocabularyCollocationFile(path.getFileName().toString(), source, license, rows);
    }

    private static void length(String value, int maximum, int record, String column) throws IOException {
        require(!value.isEmpty() && value.length() <= maximum, record, column + " must have 1-" + maximum + " characters");
    }

    private static void require(boolean valid, int record, String reason) throws IOException {
        if (!valid) { throw new IOException("Invalid collocation CSV record " + record + ": " + reason + "."); }
    }
}
