package com.learningenglish.vocabulary;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.assertj.core.api.Assertions.*;

class VocabularyImportFilesTest {
    @TempDir Path directory;
    private final VocabularyImportFiles files = new VocabularyImportFiles(new ObjectMapper());

    @Test void hashesOriginalBytesAndReadsAllFilesBeforeAnyImport() throws Exception {
        Path first = directory.resolve("english_b1.csv");
        byte[] bytes = "word,/ipa/,nghĩa,topic\n".getBytes(StandardCharsets.UTF_8);
        Files.write(first, bytes);
        var prepared = files.read(first, "B1");
        assertThat(prepared.sha256()).isEqualTo(VocabularyImportFiles.sha256(bytes));
        assertThat(prepared.nonblankCount()).isEqualTo(1);
        assertThatThrownBy(() -> files.readDirectory(directory)).isInstanceOf(IOException.class);
    }

    @Test void rejectsInvalidUtf8AndUnknownLayoutWithoutReplacingCharactersOrDroppingData() throws Exception {
        Path path = directory.resolve("english_b1.csv");
        Files.write(path, new byte[] { (byte) 0xC3, (byte) 0x28 });
        assertThatThrownBy(() -> files.read(path, "B1")).isInstanceOf(IOException.class);
        Files.writeString(path, "word,/ipa/,nghĩa,topic,surprise\n", StandardCharsets.UTF_8);
        assertThatThrownBy(() -> files.read(path, "B1")).isInstanceOf(IOException.class).hasMessageContaining("record 1");
    }
}
