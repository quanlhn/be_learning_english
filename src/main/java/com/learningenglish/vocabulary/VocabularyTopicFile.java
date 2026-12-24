package com.learningenglish.vocabulary;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** topic_map.csv: the source calls the three tiers category, topic and sublist; here they are GROUP, TOPIC and CATEGORY. */
public record VocabularyTopicFile(List<Node> nodes) {
    private static final Map<String, String> TIERS = Map.of("category", "GROUP", "topic", "TOPIC", "sublist", "CATEGORY");
    public record Node(String tier, String key, String parentKey, String titleEn, String titleVi) { }
    public VocabularyTopicFile { nodes = List.copyOf(nodes); }

    public static VocabularyTopicFile read(Path path) throws IOException {
        List<Node> nodes = new ArrayList<>();
        Map<String, String> tiers = new HashMap<>();
        for (var record : VocabularyV1File.records(VocabularyV1File.bytes(path), List.of("level", "key", "parent", "name_en", "name_vi"))) {
            int line = record.number();
            var field = record.fields();
            String tier = TIERS.get(field.get("level"));
            VocabularyV1File.check(tier != null, line, "has an unknown level");
            // A group and a topic may share a name such as food-and-drink, so the tier is part of the key.
            String key = key(tier, VocabularyV1File.required(field, "key", 100, line));
            String parent = tier.equals("GROUP") ? null : key(tier.equals("TOPIC") ? "GROUP" : "TOPIC", VocabularyV1File.required(field, "parent", 100, line));
            VocabularyV1File.check(tiers.put(key, tier) == null, line, "repeats a key");
            nodes.add(new Node(tier, key, parent, VocabularyV1File.required(field, "name_en", 200, line), VocabularyV1File.required(field, "name_vi", 200, line)));
        }
        for (Node node : nodes) {
            if (node.parentKey() != null && !tiers.containsKey(node.parentKey())) { throw new IOException("Topic " + node.key() + " has no parent."); }
        }
        return new VocabularyTopicFile(nodes);
    }

    static String key(String tier, String key) { return tier.toLowerCase(java.util.Locale.ROOT) + ":" + key; }
}
