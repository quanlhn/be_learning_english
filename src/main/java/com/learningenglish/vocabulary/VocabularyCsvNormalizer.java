package com.learningenglish.vocabulary;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;

/** Explicit adapters for the supplied B1/B2/C1 file layouts; unknown layouts fail closed. */
public final class VocabularyCsvNormalizer {
    private static final Pattern POS_MARKER = Pattern.compile("\\((n|v|adj|adv|collocation|n\\s*&\\s*adj|n\\s*&\\s*v)\\)", Pattern.CASE_INSENSITIVE);
    private static final Map<String, String> PARTS = Map.of("n", "noun", "v", "verb", "adj", "adjective",
            "adv", "adverb", "collocation", "collocation");

    public record Row(String headword, String ipa, String meaningVi, String topic,
            String partOfSpeech, List<String> notes) { }

    public Row normalize(String level, List<String> original, int recordNumber) {
        if (!List.of("B1", "B2", "C1").contains(level)) { throw invalid(recordNumber); }
        if (original.isEmpty() || original.stream().allMatch(String::isBlank)) { return null; }
        var fields = new ArrayList<>(original.stream().map(VocabularyCsvNormalizer::clean).toList());
        var notes = new ArrayList<String>();
        // Unquoted commas inside a headword's parentheses split that headword into CSV fields.
        int balance = balance(fields.get(0));
        while (balance > 0 && fields.size() > 4) {
            String continuation = fields.remove(1);
            fields.set(0, fields.get(0) + ", " + continuation);
            balance += balance(continuation);
            if (!notes.contains("JOINED_HEADWORD_COMMAS")) { notes.add("JOINED_HEADWORD_COMMAS"); }
        }
        if (balance != 0) { throw invalid(recordNumber); }
        String headword, ipa, meaning, topic;
        var parts = new TreeSet<String>();
        if (level.equals("B1")) {
            if (fields.size() == 6 && fields.get(0).equals("(dark/light/pale)")) {
                headword = fields.get(0);
                ipa = String.join(" | ", fields.subList(1, 4));
                meaning = fields.get(4);
                topic = fields.get(5);
                notes.add("COMBINED_ALTERNATIVES_REQUIRE_REVIEW");
            } else if (fields.size() == 4 || (fields.size() == 5 && splitB1Topic(fields))) {
                headword = fields.get(0); ipa = fields.get(1); meaning = fields.get(2);
                topic = String.join(", ", fields.subList(3, fields.size()));
                if (fields.size() == 5) { notes.add("JOINED_TOPIC_COMMA"); }
            } else { throw invalid(recordNumber); }
        } else {
            if (fields.size() < 5 || fields.size() > 6) { throw invalid(recordNumber); }
            headword = fields.get(0); ipa = fields.get(1); meaning = fields.get(2); topic = fields.get(3);
            for (String part : fields.subList(4, fields.size())) {
                if (!part.isBlank()) { parts.add(parsePart(part, recordNumber)); }
            }
        }
        var matcher = POS_MARKER.matcher(headword);
        while (matcher.find()) {
            for (String part : matcher.group(1).toLowerCase(Locale.ROOT).split("\\s*&\\s*")) {
                parts.add(parsePart(part, recordNumber));
            }
        }
        if (!parts.isEmpty() && POS_MARKER.matcher(headword).find()) {
            headword = clean(POS_MARKER.matcher(headword).replaceAll(""));
            notes.add("EXTRACTED_POS_MARKER");
        }
        if (parts.isEmpty()) { notes.add("MISSING_PART_OF_SPEECH"); }
        if (parts.size() > 1) { notes.add("MULTIPLE_PARTS_OF_SPEECH_REQUIRE_REVIEW"); }
        if (ipa.isBlank()) { notes.add("MISSING_IPA"); }
        if (headword.contains("(") || headword.contains("/") || meaning.contains("(n)") || meaning.contains("(v)")) {
            notes.add("USAGE_OR_COMBINED_MEANINGS_REQUIRE_REVIEW");
        }
        if (headword.isBlank() || meaning.isBlank() || topic.isBlank()
                || headword.length() > 500 || ipa.length() > 500 || topic.length() > 200 || meaning.length() > 65536) {
            throw invalid(recordNumber);
        }
        return new Row(headword, ipa, meaning, topic, parts.isEmpty() ? "unknown" : String.join(",", parts), List.copyOf(notes));
    }

    public static String clean(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFC).replaceAll("(?U)\\s+", " ").strip();
    }

    public static String lookup(String value) { return clean(value).toLowerCase(Locale.ROOT); }

    private boolean splitB1Topic(List<String> fields) {
        return (fields.get(3).equals("sức khỏe") && fields.get(4).equals("thuốc và bài tập"))
                || (fields.get(3).equals("cảm xúc") && fields.get(4).equals("ý kiến và kinh nghiệm cá nhân"));
    }

    private String parsePart(String part, int record) {
        String result = PARTS.get(part.toLowerCase(Locale.ROOT));
        if (result == null) { throw invalid(record); }
        return result;
    }

    private int balance(String value) {
        int result = 0;
        for (char c : value.toCharArray()) { if (c == '(') { result++; } else if (c == ')') { result--; } }
        return result;
    }

    private IllegalArgumentException invalid(int record) {
        return new IllegalArgumentException("Unsupported vocabulary layout at CSV record " + record + ". Review the source file.");
    }
}
