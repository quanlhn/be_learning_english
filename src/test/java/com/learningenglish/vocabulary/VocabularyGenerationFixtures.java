package com.learningenglish.vocabulary;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

final class VocabularyGenerationFixtures {
    private VocabularyGenerationFixtures() { }
    static UUID seed(JdbcTemplate jdbc) {
        UUID topic = UUID.randomUUID();
        jdbc.update("INSERT INTO vocabulary_topic(id,title,normalized_title,content_hash) VALUES (?,'Clothing',?,?)", topic, topic.toString(), topic.toString());
        String[] words = {"backpack", "belt", "bracelet", "button", "cap", "coat", "dress", "glove"};
        String[] meanings = {"Ba lô", "Thắt lưng", "Vòng tay", "Nút áo", "Mũ lưỡi trai", "Áo khoác", "Váy", "Găng tay"};
        for (int i = 0; i < words.length; i++) {
            UUID entry = UUID.randomUUID(), sense = UUID.randomUUID();
            jdbc.update("INSERT INTO vocabulary_entry(id,language_code,headword,normalized_headword,lookup_text,content_hash) VALUES (?,'en',?,?,?,?)",
                    entry, words[i], words[i], words[i], entry.toString());
            jdbc.update("INSERT INTO vocabulary_sense(id,entry_id,part_of_speech,meaning_vi,content_hash,review_status) VALUES (?,?,'noun',?,?,'DRAFT')", sense, entry, meanings[i], sense.toString());
            jdbc.update("INSERT INTO vocabulary_sense_context(id,sense_id,topic_id,english_level) VALUES (?,?,?,'B1')", UUID.randomUUID(), sense, topic);
        }
        return topic;
    }
}
