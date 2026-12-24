package com.learningenglish.vocabulary;

import java.util.*;
import com.learningenglish.account.EnglishLevel;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Transactional(readOnly=true)
public class VocabularyLookupService {
    private final JdbcTemplate jdbc;
    public VocabularyLookupService(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminVocabularyWord")
    public record Word(UUID senseId,UUID entryId,String term,String meaning,String partOfSpeech,String ipa,String reviewStatus) { }
    public List<Word> search(String query,EnglishLevel level,int page) {
        String term="%"+query.strip().toLowerCase(Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_")+"%";
        String sql="SELECT s.id,e.id,e.headword,s.meaning_vi,s.part_of_speech,COALESCE((SELECT MIN(p.ipa) FROM vocabulary_pronunciation p WHERE p.entry_id=e.id),''),s.review_status "
                +"FROM vocabulary_sense s JOIN vocabulary_entry e ON e.id=s.entry_id WHERE (LOWER(e.headword) LIKE ? ESCAPE '!' OR LOWER(s.meaning_vi) LIKE ? ESCAPE '!') AND s.meaning_vi IS NOT NULL "
                +(level==null?"":"AND EXISTS(SELECT 1 FROM vocabulary_sense_context c WHERE c.sense_id=s.id AND c.english_level=?) ")
                +"ORDER BY e.lookup_text,s.part_of_speech,s.id LIMIT 20 OFFSET ?";
        List<Object> args=new ArrayList<>(List.of(term,term));if(level!=null) { args.add(level.name()); }args.add(page*20);
        return jdbc.query(sql,(rs,n)->new Word(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6),rs.getString(7)),args.toArray());
    }
    public List<Word> alternatives(UUID sense) {
        return jdbc.query("SELECT s.id,e.id,e.headword,s.meaning_vi,s.part_of_speech,'',s.review_status FROM vocabulary_sense s JOIN vocabulary_entry e ON e.id=s.entry_id "
                +"JOIN vocabulary_sense target ON target.id=? WHERE s.entry_id<>target.entry_id AND LOWER(s.meaning_vi)<>LOWER(target.meaning_vi) "
                +"AND s.part_of_speech=target.part_of_speech AND s.meaning_vi IS NOT NULL ORDER BY e.lookup_text,s.id LIMIT 20",
                (rs,n)->new Word(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6),rs.getString(7)),sense);
    }
}
