package com.learningenglish.dictionary;

import java.util.*;
import com.learningenglish.dictionary.DictionaryDtos.*;
import com.learningenglish.shared.error.ResourceNotFoundException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={"app.shadowing.worker-enabled=false","app.telegram.worker-enabled=false","app.matches.scheduling-enabled=false"})
@ActiveProfiles("test") @Transactional
class DictionaryIT {
    @Autowired JdbcTemplate jdbc;
    @Autowired DictionaryService dictionary;
    private UUID source;

    @BeforeEach void setup() {
        source = UUID.randomUUID();
        jdbc.update("INSERT INTO vocabulary_source(id,source_key,license_code) VALUES (?,?,'TEST')", source, "dictionary-" + source);
    }
    private UUID sense(String word, String type, String part, String level, String meaning, String definition) {
        return sense(word, type, part, level, meaning, definition, source);
    }
    private UUID sense(String word, String type, String part, String level, String meaning, String definition, UUID from) {
        var known = jdbc.queryForList("SELECT id FROM vocabulary_entry WHERE headword=?", UUID.class, word);
        UUID entry = known.isEmpty() ? UUID.randomUUID() : known.get(0);
        if (known.isEmpty()) {
            jdbc.update("INSERT INTO vocabulary_entry(id,language_code,headword,normalized_headword,lookup_text,content_hash) VALUES (?,'en',?,?,?,?)", entry, word, word, word.toLowerCase(), hash());
        }
        jdbc.update("INSERT INTO vocabulary_sense(id,entry_id,part_of_speech,meaning_vi,content_hash,source_id,entry_type,english_level,definition_en,synonyms) VALUES (?,?,?,?,?,?,?,?,?,'one|two')",
                UUID.randomUUID(), entry, part, meaning, hash(), from, type, level, definition);
        return entry;
    }
    private static String hash() { return UUID.randomUUID().toString().replace("-", "").repeat(2); }
    private List<String> words(String query, Kind kind) { return dictionary.search(query, kind, 20).items().stream().map(Item::headword).toList(); }

    @Test void bestMatchesComeFirst() {
        for (String word : List.of("zbarrel", "zbar", "zbarn", "crowzbar", "raise the zbar")) { sense(word, word.contains(" ") ? "idiom" : "word", "noun", "B1", "nghĩa", "d"); }
        assertThat(words("zbar", Kind.ALL)).containsExactly("zbar", "zbarn", "zbarrel", "raise the zbar", "crowzbar");
        assertThat(words("  ZBAR ", Kind.IDIOM)).containsExactly("raise the zbar");
        assertThat(words("zbar raise", Kind.ALL)).containsExactly("raise the zbar");
        assertThat(dictionary.search("zbar", Kind.ALL, 2).items()).hasSize(2);
        assertThat(words("%", Kind.ALL)).isEmpty();
        assertThat(words("   ", Kind.ALL)).isEmpty();
    }

    @Test void inflectedWordsFindTheirPlainForm() {
        assertThat(WordForms.bases("went")).containsExactly("go"); assertThat(WordForms.bases("children")).containsExactly("child");
        assertThat(WordForms.bases("cities")).startsWith("city"); assertThat(WordForms.bases("stopped")).startsWith("stop"); assertThat(WordForms.bases("hoping")).startsWith("hope");
        assertThat(WordForms.bases("singing")).startsWith("sing"); assertThat(WordForms.bases("make")).isEmpty(); assertThat(WordForms.bases("glass")).isEmpty();
        sense("zgop", "word", "verb", "A1", "nghĩa", "d"); sense("zgopping", "word", "noun", "B1", "nghĩa", "d"); sense("azgopped", "word", "noun", "B1", "nghĩa", "d"); sense("zgop the ice", "idiom", "idiom", "B2", "nghĩa", "d");
        assertThat(words("zgopped", Kind.ALL)).containsExactly("zgop");
        assertThat(words("zgopping", Kind.ALL)).containsExactly("zgopping", "zgop");
        assertThat(words("zgopped", Kind.IDIOM)).isEmpty();
        assertThat(words("zgops the ice", Kind.ALL)).containsExactly("zgop the ice");
    }

    @Test void aPhraseWithoutAnEntryOffersItsWords() {
        sense("zmake", "word", "verb", "A1", "làm", "d"); sense("zdecision", "word", "noun", "B1", "quyết định", "d");
        var found = dictionary.search("zmakes a zdecision", Kind.ALL, 20);
        assertThat(found.byWord()).isTrue(); assertThat(found.items()).extracting(Item::headword).containsExactly("zdecision", "zmake");
        assertThat(dictionary.search("zdecision", Kind.ALL, 20).byWord()).isFalse(); assertThat(dictionary.search("zzz qqq", Kind.ALL, 20).items()).isEmpty();
    }

    @Test void easierWordsLeadAmongEqualMatches() {
        sense("zqa", "word", "noun", "C1", "a", "d"); sense("zqbb", "word", "noun", "A1", "b", "d"); sense("zqc", "word", "noun", null, "c", "d");
        assertThat(words("zq", Kind.ALL)).containsExactly("zqbb", "zqa", "zqc");
    }

    @Test void vietnameseMeaningsMatchWholeWordsAfterHeadwords() {
        sense("zumbrella", "word", "noun", "A2", "cái ôzz, dù", "d"); sense("zother", "word", "noun", "A2", "ôzzx", "d");
        assertThat(words("cái ôzz", Kind.ALL)).containsExactly("zumbrella");
        assertThat(words("ôzz", Kind.ALL)).containsExactly("zumbrella");
    }

    @Test void meaningsAreFoundWithoutAccentsAfterExactOnes() {
        sense("zkitten", "word", "noun", "B1", "con mèzz (nhỏ)", "d"); sense("zduck", "word", "noun", "A1", "con đềzz", "d"); sense("zplain", "word", "noun", "C1", "con mezz", "d");
        assertThat(words("con mezz", Kind.ALL)).containsExactly("zplain", "zkitten");
        assertThat(words("con mèzz", Kind.ALL)).containsExactly("zkitten");
        assertThat(words("con dezz", Kind.ALL)).containsExactly("zduck");
        assertThat(words("con\u0000mèzz", Kind.ALL)).containsExactly("zkitten");
    }

    @Test void severalWordsMustEachBeginAWord() {
        sense("zsangria", "word", "noun", "C1", "rượu", "d"); sense("zmother-in-zlaw", "word", "noun", "B1", "mẹ vợ", "d");
        assertThat(words("an zsang", Kind.ALL)).isEmpty();
        assertThat(words("zmother in zlaw", Kind.ALL)).containsExactly("zmother-in-zlaw");
    }

    @Test void theEasiestPartOfSpeechLeads() {
        UUID id = sense("zrun", "word", "noun", "B1", "chuyến chạy", "d"); sense("zrun", "word", "verb", "C1", "điều hành", "d2"); sense("zrun", "word", "verb", "A1", "chạy", "d3");
        assertThat(dictionary.entry(id).senses()).extracting(Sense::partOfSpeech).containsExactly("verb", "verb", "noun");
        assertThat(words("zrun", Kind.ALL)).containsExactly("zrun");
        assertThat(dictionary.find(UUID.randomUUID())).isEmpty();
    }

    @Test void entryShowsImportedSensesAndRelatedExpressionsOnly() {
        UUID id = sense("zcat", "word", "noun", "A1", "con mèo", "a small animal");
        sense("zcat", "word", "noun", null, "mèo (cũ)", null, null);
        sense("let the zcat out", "idiom", "idiom", null, "lộ bí mật", "d"); sense("zcatalogue", "word", "noun", "B1", "danh mục", "d");
        var entry = dictionary.entry(id);
        assertThat(entry.senses()).extracting(Sense::meaning).containsExactly("con mèo");
        assertThat(entry.senses().get(0).synonyms()).containsExactly("one", "two");
        assertThat(entry.related()).extracting(Related::headword).containsExactly("let the zcat out");
        assertThatThrownBy(() -> dictionary.entry(UUID.randomUUID())).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test void anUntranslatedSenseKeepsTheOlderMeaning() {
        UUID id = sense("zdog", "word", "noun", "A1", null, "an animal");
        sense("zdog", "word", "noun", null, "con chó", null, null);
        assertThat(dictionary.entry(id).senses()).hasSize(2);
        assertThat(dictionary.search("zdog", Kind.ALL, 20).items().get(0).meaning()).isEqualTo("con chó");
    }
}
