package com.learningenglish.vocabulary;

import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;

/** Reads and validates all local files before a database transaction is opened. */
public final class VocabularyImportFiles {
    public static final String VERSION = "csv-v1";
    private final ObjectMapper mapper;

    public VocabularyImportFiles(ObjectMapper mapper) { this.mapper = mapper; }

    public record Record(int number, String rawJson, String notesJson, VocabularyCsvNormalizer.Row row) { }
    public record File(String name, String level, String sha256, List<Record> records) {
        public File { records = List.copyOf(records); }
        public int nonblankCount() { return (int) records.stream().filter(record -> record.row() != null).count(); }
    }

    public List<File> readDirectory(Path directory) throws IOException {
        var result = new ArrayList<File>();
        for (String level : List.of("B1", "B2", "C1")) {
            result.add(read(directory.resolve("english_" + level.toLowerCase(java.util.Locale.ROOT) + ".csv"), level));
        }
        return List.copyOf(result);
    }

    public File read(Path path, String level) throws IOException {
        if (!Files.isRegularFile(path) || Files.size(path) > 20 * 1024 * 1024) {
            throw new IOException("Vocabulary CSV must be a regular file of at most 20 MiB.");
        }
        byte[] bytes;
        try (var input = Files.newInputStream(path)) { bytes = input.readNBytes(20 * 1024 * 1024 + 1); }
        if (bytes.length > 20 * 1024 * 1024) { throw new IOException("Vocabulary CSV exceeds 20 MiB."); }
        String text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        String name = path.getFileName().toString();
        if (name.length() > 120) { throw new IOException("Vocabulary CSV file name is too long."); }
        var rows = new VocabularyCsvReader().read(new StringReader(text));
        var normalizer = new VocabularyCsvNormalizer();
        var records = new ArrayList<Record>();
        for (int i = 0; i < rows.size(); i++) {
            VocabularyCsvNormalizer.Row row;
            try { row = normalizer.normalize(level, rows.get(i), i + 1); }
            catch (IllegalArgumentException invalid) {
                throw new IOException(name + ": " + invalid.getMessage(), invalid);
            }
            records.add(new Record(i + 1, mapper.writeValueAsString(rows.get(i)),
                    mapper.writeValueAsString(row == null ? List.of("BLANK_RECORD") : row.notes()), row));
        }
        return new File(name, level, sha256(bytes), records);
    }

    public static String sha256(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
