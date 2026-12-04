package chanedit;

import java.util.Locale;

/**
 * Name beautifying: tidy up whitespace and junk, unify Persian letters to Arabic,
 * and calm down SHOUTED Latin words. Nothing here deletes a channel; the result is
 * only proposed, and the user picks which names to apply.
 */
public final class Shape {

    private Shape() {}

    /** Whitespace/control cleanup plus letter unification. Safe on any name. */
    public static String clean(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c == 0x7F) continue;                       // control characters
            if (c == '\u200B' || c == '\u200C' || c == '\u200D' || c == '\uFEFF') continue; // zero width
            b.append(c);
        }
        String r = b.toString();
        // Persian/Farsi letter forms -> Arabic (same sound, the receiver table has only Arabic)
        r = r.replace('\u06CC', '\u064A').replace('\u06A9', '\u0643').replace('\u06BE', '\u0647');
        r = r.replace('\t', ' ').replace('\u00A0', ' ');
        r = r.replaceAll("\\s{2,}", " ").trim();
        // leading/trailing decoration the receiver shows as junk
        r = r.replaceAll("^[-_=*·•.,;:|/\\\\+~#]+", "").replaceAll("[-_=*·•.,;:|/\\\\+~#]+$", "").trim();
        // "!!!" -> "!" and " ," -> ","
        r = r.replaceAll("([,.!?;:])\\1{1,}", "$1");
        r = r.replaceAll("\\s+([,.!?;:])", "$1");
        return r.replaceAll("\\s{2,}", " ").trim();
    }

    /** ALL-CAPS Latin words longer than 3 letters become Title case; short tags (MBC, HD) stay. */
    public static String titleLatin(String s) {
        if (s == null) return null;
        String[] w = s.split(" ");
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < w.length; i++) {
            if (i > 0) out.append(' ');
            out.append(titleWord(w[i]));
        }
        return out.toString();
    }

    private static String titleWord(String w) {
        int letters = 0;
        boolean allUpper = true;
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if (c >= 'a' && c <= 'z') { allUpper = false; letters++; }
            else if (c >= 'A' && c <= 'Z') letters++;
        }
        if (!allUpper) return w;
        // the Arabic article is the one short word worth calming down: "AL JAZEERA" -> "Al Jazeera"
        if (w.equals("AL")) return "Al";
        if (w.equals("EL")) return "El";
        if (letters <= 3) return w;
        StringBuilder b = new StringBuilder(w.length());
        boolean first = true;
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if (c >= 'A' && c <= 'Z') {
                b.append(first ? c : Character.toLowerCase(c));
                first = false;
            } else {
                b.append(c);
            }
        }
        return b.toString();
    }

    /** clean + titleLatin. */
    public static String beautify(String s) {
        return titleLatin(clean(s));
    }

    /** True when beautify would change this name. */
    public static boolean changes(String s) {
        if (s == null) return false;
        String b = beautify(s);
        return !b.equals(s);
    }

    /** Normalised key used for duplicate detection (tatweel, case, spaces, punctuation). */
    public static String dupKey(String s) {
        if (s == null) return "";
        String n = Tatweel.strip(s).toLowerCase(Locale.ROOT);
        n = n.replaceAll("[\\p{Punct}\\s]+", " ").trim();
        return n;
    }
}
