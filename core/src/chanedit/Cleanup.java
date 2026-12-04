package chanedit;

import java.util.Locale;

/** Heuristics for spotting test/placeholder/junk channels in a receiver list. */
public final class Cleanup {

    private Cleanup() {}

    public static boolean looksLikeTestChannel(String name) {
        if (name == null) return true;
        String n = name.trim().toLowerCase(Locale.ROOT);
        if (n.isEmpty()) return true;
        if (n.matches(".*\\btest\\b.*")) return true;                       // "test", "test 1", "test channel"
        if (n.matches("(ch|chan|channel|svc|service|prog|program)[ _.-]*\\d{2,}")) return true; // "CH 12", "Service 080"
        // single-digit variants kept: "Channel 9" and "CHANNEL8" may be real names
        // note: "TV8"/"TV1000"/"Radio 1" are real channel names, so bare tv/radio+digits is NOT flagged
        if (n.matches("\\d{3,}")) return true;                              // pure number names "1234"
        if (n.matches("(.)\\1{3,}")) return true;                           // "aaaaa", "----"
        if (n.matches("[^\\p{L}\\p{N}]{2,}")) return true;                  // junk punctuation "###"
        if (n.equals("no name") || n.equals("noname") || n.equals("unknown")) return true;
        return false;
    }

    public static boolean isDuplicateName(String name, java.util.Set<String> seen) {
        String key = name.trim().toLowerCase(Locale.ROOT);
        return !key.isEmpty() && !seen.add(key);
    }

    /**
     * Adult channels. Latin terms are matched as whole words only; the Arabic terms are
     * matched as whole tokens, so innocent names that merely contain the letters are not
     * caught (the other app's regex matches inside words and can hit real channels).
     */
    private static final java.util.regex.Pattern ADULT_LATIN = java.util.regex.Pattern.compile(
            "(?iu)(^|[^a-z])(xxx|porn|porno|adult|erotic|playboy|hustler|penthouse|brazzers|dorcel|redlight|sexy|sex)([^a-z]|$)");
    private static final String[] ADULT_AR = {"سكس", "جنس", "جنسي", "اباحي", "اباحية", "إباحي", "إباحية", "للكبار", "الكبار"};

    public static boolean looksLikeAdultChannel(String name) {
        if (name == null || name.trim().isEmpty()) return false;
        String n = Tatweel.strip(name).toLowerCase(Locale.ROOT);
        if (ADULT_LATIN.matcher(n).find()) return true;
        for (String a : ADULT_AR) {
            int from = 0;
            while (true) {
                int i = n.indexOf(a, from);
                if (i < 0) break;
                boolean startOk = i == 0 || !isArabicLetter(n.charAt(i - 1));
                int end = i + a.length();
                boolean endOk = end >= n.length() || !isArabicLetter(n.charAt(end));
                if (startOk && endOk) return true;
                from = i + 1;
            }
        }
        return false;
    }

    private static boolean isArabicLetter(char c) {
        return (c >= 0x0621 && c <= 0x064A) || (c >= 0x0660 && c <= 0x0669);
    }
}
