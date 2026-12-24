package com.learningenglish.learning;

/** What a vocabulary lesson teaches; lessons of other skills have none. */
public enum LessonKind {
    WORD, IDIOM, COLLOCATION;

    /** Older packs only say so through their topic. */
    public static LessonKind ofTopic(String topicKey) {
        return "idioms".equals(topicKey) ? IDIOM : "collocations".equals(topicKey) ? COLLOCATION : WORD;
    }
}
