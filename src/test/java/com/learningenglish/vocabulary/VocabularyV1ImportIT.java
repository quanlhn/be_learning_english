package com.learningenglish.vocabulary;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import static org.assertj.core.api.Assertions.*;

class VocabularyV1ImportIT {
    @TempDir Path directory;
    private JdbcTemplate jdbc;
    private VocabularyV1ImportService service;

    @BeforeEach void setup() {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:vocab-v1-" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").load().migrate();
        jdbc = new JdbcTemplate(ds);
        service = new VocabularyV1ImportService(jdbc, new DataSourceTransactionManager(ds), new ObjectMapper());
    }

    static final String TOPICS = """
            "level","key","parent","name_en","name_vi"
            "category","animals_1","","Animals","Động vật"
            "topic","animals","animals_1","Animals","Động vật"
            "sublist","animals/birds","animals","Birds","Các loài chim"
            "sublist","animals/pets","animals","Pets","Thú cưng"
            """;
    static String row(String word, String type, String part, int number, String meaning, String definition, String level, String topic, String source) {
        return String.join(",", List.of(word, type, "", part, "" + number, "/x/", "/y/", meaning, definition, "An example.", "", "a|b", "", "", "", level, topic, "", source, "", "UNVERIFIED", "2026-12-24")
                .stream().map(value -> '"' + value + '"').toList()) + "\n";
    }
    static VocabularyV1File file(Path directory, String name, String... rows) throws IOException {
        Path path = directory.resolve(name);
        Files.writeString(path, String.join(",", VocabularyV1File.HEADER) + "\n" + String.join("", rows));
        return VocabularyV1File.read(path);
    }
    static VocabularyTopicFile topics(Path directory) throws IOException { return VocabularyTopicFile.read(Files.writeString(directory.resolve("topic_map.csv"), TOPICS)); }

    private VocabularyV1File oxford(String meaning, String topic) throws IOException {
        return file(directory, "vocab-v1__oxford.csv", row("parrot", "word", "noun", 1, meaning, "a tropical bird", "A2", topic, "oxford-topics"),
                row("parrot", "word", "verb", 1, "", "to repeat words", "", "", "oxford-topics"),
                row("lock away", "phrasal_verb", "verb", 1, "cất", "to put in a locked place", "B2", "", "oxford-topics"),
                row("lock away", "phrasal_verb", "verb", 2, "giam", "to put in a locked place", "B2", "", "oxford-topics"));
    }

    @Test void keepsEveryRowItsLevelAndItsCategoryAndReplaysWithoutChanges() throws Exception {
        var first = service.importAll(topics(directory), List.of(oxford("con vẹt", "Các loài chim|Thú cưng")), Map.of()).get(0);
        assertThat(List.of(first.rows(), first.inserted(), first.updated(), first.topicLinks(), first.untranslated())).containsExactly(4, 4, 0, 2, 1);
        assertThat(count("vocabulary_sense")).isEqualTo(4);
        assertThat(jdbc.queryForList("SELECT t.topic_key FROM vocabulary_sense_topic l JOIN vocabulary_topic t ON t.id=l.topic_id WHERE l.assigned=FALSE ORDER BY 1", String.class))
                .containsExactly("category:animals/birds", "category:animals/pets");
        assertThat(jdbc.queryForObject("SELECT english_level FROM vocabulary_sense WHERE part_of_speech='noun'", String.class)).isEqualTo("A2");
        var again = service.importAll(topics(directory), List.of(oxford("con vẹt", "Các loài chim|Thú cưng")), Map.of()).get(0);
        assertThat(List.of(again.inserted(), again.updated(), again.missing())).containsExactly(0, 0, 0);
        assertThat(count("vocabulary_topic")).isEqualTo(4);
        assertThat(count("vocabulary_import_batch")).isEqualTo(1);
    }

    @Test void correctedTranslationAndTopicUpdateTheSameSense() throws Exception {
        service.importAll(topics(directory), List.of(oxford("con vet", "Các loài chim")), Map.of());
        var ids = jdbc.queryForList("SELECT id FROM vocabulary_sense ORDER BY id");
        var result = service.importAll(topics(directory), List.of(oxford("con vẹt", "Thú cưng")), Map.of()).get(0);
        assertThat(List.of(result.inserted(), result.updated())).containsExactly(0, 1);
        assertThat(jdbc.queryForList("SELECT id FROM vocabulary_sense ORDER BY id")).isEqualTo(ids);
        assertThat(jdbc.queryForList("SELECT t.topic_key FROM vocabulary_sense_topic l JOIN vocabulary_topic t ON t.id=l.topic_id", String.class)).containsExactly("category:animals/pets");
    }

    @Test void collocationsWithoutDefinitionKeepTheirIdentityWhenRetranslated() throws Exception {
        service.importAll(topics(directory), List.of(file(directory, "a.csv", row("make sense", "collocation", "phrase", 1, "cũ", "", "", "", "acl"))), Map.of());
        var result = service.importAll(topics(directory), List.of(file(directory, "a.csv", row("make sense", "collocation", "phrase", 1, "có lý", "", "", "", "acl"))), Map.of()).get(0);
        assertThat(List.of(result.inserted(), result.updated())).containsExactly(0, 1);
        assertThat(jdbc.queryForList("SELECT meaning_vi FROM vocabulary_sense", String.class)).containsExactly("có lý");
    }

    @Test void idiomTopicsComeFromTheSourceFirstThenFromOurAssignment() throws Exception {
        var idioms = file(directory, "i.csv", row("a bird brain", "idiom", "idiom", 1, "ngốc", "", "", "Động vật", "idiom-lists"),
                row("feel blue", "idiom", "idiom", 1, "buồn", "", "", "Màu sắc", "idiom-lists"), row("cat nap", "idiom", "idiom", 1, "chợp mắt", "", "", "", "idiom-lists"));
        service.importAll(topics(directory), List.of(idioms), Map.of("cat nap", "animals", "feel blue", "animals"));
        assertThat(jdbc.queryForList("SELECT e.headword||'='||t.topic_key||'='||l.assigned FROM vocabulary_sense_topic l JOIN vocabulary_topic t ON t.id=l.topic_id "
                + "JOIN vocabulary_sense s ON s.id=l.sense_id JOIN vocabulary_entry e ON e.id=s.entry_id ORDER BY e.headword", String.class))
                .containsExactly("a bird brain=topic:animals=FALSE", "cat nap=topic:animals=TRUE", "feel blue=theme:màu sắc=FALSE");
    }

    @Test void anUnknownCategoryLeavesNothingBehind() throws Exception {
        var bad = oxford("con vẹt", "Không có");
        assertThatThrownBy(() -> service.importAll(topics(directory), List.of(bad), Map.of())).hasMessageContaining("Unknown category");
        assertThat(count("vocabulary_topic") + count("vocabulary_entry") + count("vocabulary_sense")).isZero();
    }

    @Test void invalidRowsNameTheirRecord() {
        assertThatThrownBy(() -> file(directory, "x.csv", row("a", "word", "noun", 1, "", "", "", "", "s"))).isInstanceOf(IOException.class).hasMessageContaining("record 2");
        assertThatThrownBy(() -> file(directory, "x.csv", row("a", "word", "noun", 1, "b", "", "D1", "", "s"))).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> file(directory, "x.csv", row("a", "word", "noun", 1, "b", "", "", "", "s"), row("a", "word", "noun", 1, "c", "", "", "", "s"))).isInstanceOf(IOException.class);
    }

    @Test void aTierAlwaysNeedsAKeyAndTheRightParent() {
        for (String values : List.of("NULL,'k',NULL", "'GROUP',NULL,NULL", "'CATEGORY','k',NULL")) {
            assertThatThrownBy(() -> jdbc.update("INSERT INTO vocabulary_topic(id,title,normalized_title,content_hash,tier,topic_key,parent_id) VALUES (?,'t','t','" + UUID.randomUUID().toString().replace("-", "").repeat(2) + "'," + values + ")", UUID.randomUUID()))
                    .as(values).isInstanceOf(DataIntegrityViolationException.class);
        }
    }

    private int count(String table) { return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class); }
}
