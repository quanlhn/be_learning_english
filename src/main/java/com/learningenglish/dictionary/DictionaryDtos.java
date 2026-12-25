package com.learningenglish.dictionary;

import java.util.List;
import java.util.UUID;
import io.swagger.v3.oas.annotations.media.Schema;

public final class DictionaryDtos {
    private DictionaryDtos() { }

    /** WORD covers single words and phrasal verbs. */
    public enum Kind {
        ALL("word", "phrasal_verb", "collocation", "idiom", "phrase", "proverb"), WORD("word", "phrasal_verb"), IDIOM("idiom", "proverb"), COLLOCATION("collocation", "phrase");
        final List<String> types;
        Kind(String... types) { this.types = List.of(types); }
    }

    /** One headword in the result list. type is that of its first sense; meaning is null until a sense is translated. */
    @Schema(name = "DictionaryItem")
    public record Item(UUID id, String headword, String type, List<String> partsOfSpeech, String ipa, String level, String meaning, String definition) { }

    /** byWord: nothing matches the whole phrase, so items are the entries of its single words. */
    @Schema(name = "DictionarySearch")
    public record Search(String query, List<Item> items, boolean byWord) {
        public Search(String query, List<Item> items) { this(query, items, false); }
    }

    @Schema(name = "DictionaryTopic")
    public record Topic(String title, String parentTitle) { }

    /** level is A1 to C2 as given by the source, or null. */
    @Schema(name = "DictionarySense")
    public record Sense(UUID id, String type, String partOfSpeech, String level, String ipaUk, String ipaUs, String meaning, String definition,
            String example, String exampleMeaning, List<String> patterns, List<String> labels, List<String> synonyms, List<String> antonyms,
            List<Topic> topics, String sourceUrl) { }

    @Schema(name = "DictionaryRelated")
    public record Related(UUID id, String headword, String type, String meaning) { }

    @Schema(name = "DictionaryEntry")
    public record Entry(UUID id, String headword, String ipaUk, String ipaUs, List<Sense> senses, List<Related> related) { }
}
