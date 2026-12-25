package com.learningenglish.dictionary;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.Normalizer;
import java.util.*;
import java.util.stream.Collectors;
import com.learningenglish.dictionary.DictionaryDtos.*;
import com.learningenglish.shared.error.ResourceNotFoundException;
import com.learningenglish.shared.text.VietnameseText;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only lookup over the vocabulary catalog, shared by the web page and the Telegram bot. */
@Service
@Transactional(readOnly = true)
public class DictionaryService {
    public static final int MAX_RESULTS = 20;
    private static final int MAX_WORDS = 8, RELATED_PER_TYPE = 8;
    /** Imported senses come first; a word of the older lists has senses without a source. */
    private static final String SENSE_ORDER = " ORDER BY CASE WHEN s.source_id IS NULL THEN 1 ELSE 0 END,"
            + "CASE s.entry_type WHEN 'word' THEN 0 WHEN 'phrasal_verb' THEN 1 WHEN 'collocation' THEN 2 ELSE 3 END,s.part_of_speech,s.sense_no,s.id";
    private static final Set<String> SMALL_WORDS = Set.of("an", "the", "to", "of", "in", "on", "at", "for", "and", "or", "by", "with", "my", "your", "his", "her", "its", "our", "their");
    private static final List<String> TYPE_ORDER = List.of("word", "phrasal_verb", "collocation");
    private final JdbcTemplate jdbc;
    public DictionaryService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private record Row(UUID entry, String headword, Sense sense, boolean imported) { }

    /**
     * Best match first: the same headword, the plain form of an inflected word (went finds go), headwords that start with the query, a later word
     * that starts with it, any other match unless a plain form was found, then Vietnamese meanings that contain the query as whole words, then the same without accents when the query has none.
     * Within one group easier levels and shorter headwords lead.
     */
    public Search search(String text, Kind kind, int limit) {
        String query = normalize(text);
        if (query.isEmpty()) { return new Search("", List.of()); }
        String types = " AND s.entry_type IN (" + kind.types.stream().map(type -> "'" + type + "'").collect(Collectors.joining(",")) + ")";
        List<Object> arguments = new ArrayList<>(List.of(query, like(query) + "%", "% " + like(query) + "%"));
        StringBuilder where = new StringBuilder();
        if (query.length() == 1) { where.append("e.lookup_text LIKE ? ESCAPE '!'"); arguments.add(like(query) + "%"); }
        else {
            // One word may stand anywhere; several words must each begin a word, or "an sang" would find "sangria".
            String[] words = query.split(" ");
            String place = words.length == 1 ? "e.lookup_text" : "' '||REPLACE(e.lookup_text,'-',' ')", before = words.length == 1 ? "%" : "% ";
            for (String word : Arrays.stream(words).distinct().limit(MAX_WORDS).toList()) {
                where.append(where.isEmpty() ? "" : " AND ").append(place).append(" LIKE ? ESCAPE '!'"); arguments.add(before + like(words.length == 1 ? word : word.replace('-', ' ')) + "%");
            }
        }
        arguments.add(limit);
        Set<UUID> first = new LinkedHashSet<>(exact(List.of(query), types)), plain = new LinkedHashSet<>(exact(plainForms(query), types));
        first.addAll(plain);
        Set<UUID> ranked = new LinkedHashSet<>(first);
        ranked.addAll(ids("SELECT id FROM (SELECT e.id,e.lookup_text,e.headword,"
                + "CASE WHEN e.lookup_text=? THEN 0 WHEN e.lookup_text LIKE ? ESCAPE '!' THEN 1 WHEN e.lookup_text LIKE ? ESCAPE '!' THEN 2 ELSE 3 END AS place,"
                + "(SELECT MIN(COALESCE(s.english_level,'Z')) FROM vocabulary_sense s WHERE s.entry_id=e.id" + types + ") AS easiest "
                + "FROM vocabulary_entry e WHERE " + where + ") matches WHERE easiest IS NOT NULL " + (plain.isEmpty() ? "" : "AND place<3 ")
                + "ORDER BY place,easiest,LENGTH(lookup_text),lookup_text,headword LIMIT ?", arguments));
        List<UUID> found = new ArrayList<>(ranked.stream().limit(limit).toList());
        if (query.length() > 1) {
            byMeaning(query, "LOWER(s.meaning_vi)", types, limit, found);
            if (!VietnameseText.hasAccents(query)) {
                byMeaning(query, "TRANSLATE(LOWER(s.meaning_vi),'" + VietnameseText.ACCENTED + "','" + VietnameseText.PLAIN + "')", types, limit, found);
            }
        }
        boolean byWord = found.isEmpty() && query.indexOf(' ') > 0 && !VietnameseText.hasAccents(query);
        if (byWord) { found.addAll(eachWord(query, types).stream().limit(limit).toList()); }
        if (found.isEmpty()) { return new Search(query, List.of()); }
        Map<UUID, List<Row>> rows = rows("s.entry_id IN (" + marks(found.size()) + ")" + types, found.toArray()).stream()
                .collect(Collectors.groupingBy(Row::entry));
        return new Search(query, found.stream().map(id -> item(rows.get(id))).toList(), byWord);
    }

    /** Entries with exactly these headwords, in this order. */
    private List<UUID> exact(List<String> headwords, String types) {
        return headwords.stream().flatMap(word -> ids("SELECT e.id FROM vocabulary_entry e WHERE e.lookup_text=? AND EXISTS (SELECT 1 FROM vocabulary_sense s WHERE s.entry_id=e.id"
                + types + ") ORDER BY e.headword,e.id", List.of(word)).stream()).toList();
    }
    /** A phrase is usually inflected at its first word: broke the ice. */
    private static List<String> plainForms(String query) {
        int end = query.indexOf(' ');
        return end < 0 ? WordForms.bases(query) : WordForms.bases(query.substring(0, end)).stream().map(word -> word + query.substring(end)).toList();
    }
    /** The words of a phrase that is no entry itself; long words say more than short ones. */
    private Set<UUID> eachWord(String query, String types) {
        Set<UUID> found = new LinkedHashSet<>();
        Arrays.stream(query.split(" ")).distinct().filter(word -> word.length() > 1 && !SMALL_WORDS.contains(word)).limit(MAX_WORDS)
                .sorted(Comparator.comparingInt(String::length).reversed()).forEach(word -> {
                    found.addAll(exact(List.of(word), types));
                    found.addAll(exact(WordForms.bases(word), types));
                });
        return found;
    }

    /** Fills found up to the limit with words whose meaning, read through the SQL expression, contains the query as whole words. */
    private void byMeaning(String query, String text, String types, int limit, List<UUID> found) {
        if (found.size() >= limit) { return; }
        String meaning = "' '||REPLACE(REPLACE(REPLACE(REPLACE(" + text + ",',',' '),';',' '),'(',' '),')',' ')||' '";
        ids("SELECT id FROM (SELECT e.id,e.lookup_text,MIN(CASE WHEN " + text + "=? THEN 0 WHEN " + text + " LIKE ? ESCAPE '!' THEN 1 ELSE 2 END) AS place,"
                    + "MIN(COALESCE(s.english_level,'Z')) AS easiest FROM vocabulary_sense s JOIN vocabulary_entry e ON e.id=s.entry_id WHERE " + meaning + " LIKE ? ESCAPE '!'" + types
                    + " GROUP BY e.id,e.lookup_text) matches ORDER BY place,easiest,LENGTH(lookup_text),lookup_text,id LIMIT ?",
                    List.of(query, like(query) + "%", "% " + like(query) + " %", limit)).stream().filter(id -> !found.contains(id)).limit(limit - found.size()).toList().forEach(found::add);
    }

    public Entry entry(UUID id) { return find(id).orElseThrow(() -> new ResourceNotFoundException("Dictionary entry not found.")); }

    /** For callers inside a transaction of their own, which an exception from here would roll back. */
    public Optional<Entry> find(UUID id) {
        List<Row> rows = rows("s.entry_id=?", id);
        if (rows.isEmpty()) { return Optional.empty(); }
        // The older lists only repeat the meaning; they matter for words that have no translated dictionary sense.
        if (rows.stream().anyMatch(row -> row.imported() && row.sense().meaning() != null)) { rows = rows.stream().filter(Row::imported).toList(); }
        Map<UUID, List<Topic>> topics = new HashMap<>();
        jdbc.query("SELECT l.sense_id,t.title,p.title FROM vocabulary_sense_topic l JOIN vocabulary_sense s ON s.id=l.sense_id JOIN vocabulary_topic t ON t.id=l.topic_id "
                + "LEFT JOIN vocabulary_topic p ON p.id=t.parent_id WHERE s.entry_id=? ORDER BY t.sort_order,t.title",
                row -> { topics.computeIfAbsent(row.getObject(1, UUID.class), key -> new ArrayList<>()).add(new Topic(row.getString(2), row.getString(3))); }, id);
        List<Sense> senses = rows.stream().map(Row::sense).map(sense -> new Sense(sense.id(), sense.type(), sense.partOfSpeech(), sense.level(), sense.ipaUk(), sense.ipaUs(),
                sense.meaning(), sense.definition(), sense.example(), sense.exampleMeaning(), sense.patterns(), sense.labels(), sense.synonyms(), sense.antonyms(),
                topics.getOrDefault(sense.id(), List.of()), sense.sourceUrl())).toList();
        String headword = rows.get(0).headword();
        return Optional.of(new Entry(id, headword, first(senses, Sense::ipaUk), first(senses, Sense::ipaUs), senses, related(id, headword)));
    }

    /** Phrasal verbs, idioms and collocations that contain the headword as a whole word. */
    private List<Related> related(UUID id, String headword) {
        String word = normalize(headword);
        if (word.length() < 2) { return List.of(); }
        List<Related> all = jdbc.query("SELECT e.id,e.headword,s.entry_type,s.meaning_vi FROM vocabulary_entry e JOIN vocabulary_sense s ON s.entry_id=e.id "
                + "WHERE e.id<>? AND s.entry_type IN ('phrasal_verb','idiom','collocation') AND ' '||e.lookup_text||' ' LIKE ? ESCAPE '!' "
                + "ORDER BY CASE s.entry_type WHEN 'phrasal_verb' THEN 0 WHEN 'idiom' THEN 1 ELSE 2 END,LENGTH(e.lookup_text),e.lookup_text,"
                + "CASE WHEN s.meaning_vi IS NULL THEN 1 ELSE 0 END,s.sense_no,s.id",
                (row, index) -> new Related(row.getObject(1, UUID.class), row.getString(2), row.getString(3), row.getString(4)), id, "% " + like(word) + " %");
        Map<String, Integer> counts = new HashMap<>();
        Set<UUID> seen = new HashSet<>();
        return all.stream().filter(value -> seen.add(value.id()) && counts.merge(value.type(), 1, Integer::sum) <= RELATED_PER_TYPE).toList();
    }

    private Item item(List<Row> rows) {
        var translated = rows.stream().map(Row::sense).filter(sense -> sense.meaning() != null).toList();
        var senses = rows.stream().map(Row::sense).toList();
        Sense lead = translated.isEmpty() ? senses.get(0) : translated.get(0);
        String ipa = first(senses, Sense::ipaUk);
        return new Item(rows.get(0).entry(), rows.get(0).headword(), lead.type(),
                senses.stream().map(Sense::partOfSpeech).filter(part -> !part.equals("unknown")).distinct().toList(), ipa == null ? first(senses, Sense::ipaUs) : ipa,
                senses.stream().map(Sense::level).filter(Objects::nonNull).min(Comparator.naturalOrder()).orElse(null), lead.meaning(), lead.definition());
    }

    private List<Row> rows(String where, Object... arguments) {
        List<Row> found = jdbc.query("SELECT e.id AS entry_id,e.headword,s.*,(SELECT MIN(p.ipa) FROM vocabulary_pronunciation p WHERE p.entry_id=e.id) AS old_ipa "
                + "FROM vocabulary_sense s JOIN vocabulary_entry e ON e.id=s.entry_id WHERE " + where + SENSE_ORDER, (row, index) -> row(row), arguments);
        // The part of speech a learner meets first leads: "run" is a verb before it is a noun.
        Map<List<Object>, String> easiest = new HashMap<>();
        found.forEach(row -> easiest.merge(group(row), Objects.requireNonNullElse(row.sense().level(), "Z"), (one, other) -> one.compareTo(other) <= 0 ? one : other));
        return found.stream().sorted(Comparator.comparing((Row row) -> !row.imported()).thenComparing(row -> rank(row.sense().type()))
                .thenComparing(row -> easiest.get(group(row)))).toList();
    }
    private static int rank(String type) { int index = TYPE_ORDER.indexOf(type); return index < 0 ? TYPE_ORDER.size() : index; }
    private static List<Object> group(Row row) { return List.of(row.entry(), row.imported(), row.sense().type(), row.sense().partOfSpeech()); }
    private Row row(ResultSet row) throws SQLException {
        boolean imported = row.getObject("source_id") != null;
        return new Row(row.getObject("entry_id", UUID.class), row.getString("headword"), new Sense(row.getObject("id", UUID.class), row.getString("entry_type"), row.getString("part_of_speech"),
                row.getString("english_level"), imported ? row.getString("ipa_uk") : row.getString("old_ipa"), row.getString("ipa_us"), row.getString("meaning_vi"),
                row.getString("definition_en"), row.getString("example_en"), row.getString("example_vi"), list(row.getString("patterns")), list(row.getString("usage_labels")),
                list(row.getString("synonyms")), list(row.getString("antonyms")), List.of(), row.getString("source_url")), imported);
    }
    private List<UUID> ids(String sql, List<Object> arguments) { return jdbc.query(sql, (row, index) -> row.getObject(1, UUID.class), arguments.toArray()); }
    private static String first(List<Sense> senses, java.util.function.Function<Sense, String> value) { return senses.stream().map(value).filter(Objects::nonNull).findFirst().orElse(null); }
    private static List<String> list(String value) { return value == null || value.isBlank() ? List.of() : List.of(value.split("\\|")); }
    private static String marks(int count) { return String.join(",", Collections.nCopies(count, "?")); }
    static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFC).replace('’', '\'').replace('‘', '\'').replaceAll("(?U)[\\s\\p{Cntrl}]+", " ").strip().toLowerCase(Locale.ROOT);
    }
    private static String like(String value) { return value.replace("!", "!!").replace("%", "!%").replace("_", "!_"); }
}
