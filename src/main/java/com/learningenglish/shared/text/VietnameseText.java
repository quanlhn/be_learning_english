package com.learningenglish.shared.text;

import java.text.Normalizer;

/** Lets text typed without accents find accented Vietnamese: "con meo" finds "con mèo". */
public final class VietnameseText {
    /** Lower-case accented letters and, at the same place, their plain letters; the two arguments of SQL TRANSLATE. */
    public static final String ACCENTED = "àáảãạăằắẳẵặâầấẩẫậèéẻẽẹêềếểễệìíỉĩịòóỏõọôồốổỗộơờớởỡợùúủũụưừứửữựỳýỷỹỵđ";
    public static final String PLAIN = fold(ACCENTED);
    private VietnameseText() { }
    public static String fold(String lower) { return Normalizer.normalize(lower, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replace('đ', 'd'); }
    public static boolean hasAccents(String lower) { return !fold(lower).equals(Normalizer.normalize(lower, Normalizer.Form.NFD)); }
}
