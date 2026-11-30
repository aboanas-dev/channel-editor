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
}
