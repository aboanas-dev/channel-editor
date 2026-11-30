package chanedit;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stretches Arabic channel names with tatweel/kashida (U+0640) to a uniform
 * display length, mimicking the style used in ready-made Sunplus channel lists:
 *  - plain names: kashida distributed inside the words ("الجزيرة" -> "الجزيــــــرة")
 *  - numbered names: the word is split and the number centred between tatweels
 *    ("سبورت 1" -> "سـبـــــــ 1 ـــــورت", exactly the style found in real lists)
 *  - HD/SD suffixes are kept at the end ("السعوديــــة سنــــــة HD")
 */
public final class Tatweel {

    public static final char TATWEEL = 'ـ';
    public static final int DEFAULT_TARGET = 32;
    /** Max Arabic chars that fit the 42-byte Sunplus name field (1 table byte + 1 terminator). */
    public static final int MAX_CHARS = 40;

    private Tatweel() {}

    private static final Pattern NUMBER = Pattern.compile("^(.*?)\\s*(\\d+)\\s*$");
    private static final Pattern SUFFIX = Pattern.compile("^(.*?)\\s*(HD|SD|4K|FHD|UHD)\\s*$",
            Pattern.CASE_INSENSITIVE);

    // letters that do NOT connect to the following letter (no kashida after them)
    private static final String NON_CONNECTING = "اأإآدذرزوؤةىءٱ";

    public static boolean hasArabic(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x0600 && c <= 0x06FF && c != TATWEEL) return true;
        }
        return false;
    }

    public static String strip(String s) {
        return s.replace(String.valueOf(TATWEEL), "").replaceAll(" +", " ").trim();
    }

    public static String stretch(String name) {
        return stretch(name, DEFAULT_TARGET);
    }

    /** Stretch to target display length (clamped to MAX_CHARS). Never shortens a name. */
    public static String stretch(String name, int target) {
        if (name == null) return null;
        if (!hasArabic(name)) return name;
        target = Math.min(target, MAX_CHARS);

        String suffix = "";
        String body = strip(name);
        Matcher sm = SUFFIX.matcher(body);
        if (sm.matches() && hasArabic(sm.group(1))) {
            body = sm.group(1).trim();
            suffix = " " + sm.group(2).toUpperCase();
        }

        if (body.length() >= target) return body + suffix;
        return stretchWords(body, target) + suffix;
    }

    /** Max tatweel per run, per name; at most 2 runs and 1 run per word. */
    static final int MAX_RUN = 3, MAX_RUN_SHORT = 2, MAX_TOTAL = 5, MAX_RUNS = 2;
    // letters whose join looks good when elongated
    private static final String GOOD_LEFT = "عغسشصضلمكفقحخجهطظ";

    /**
     * Restrained kashida: at most 2 runs per name (1 per word), each 1-3
     * tatweels, only after letters that look good elongated, never in 1-2 letter
     * words, never after the last letter, never inside the لا ligature or after the
     * lam of the article. A number or other words are left as is. The name is
     * never pushed past the target, and stays untouched when nothing fits well.
     */
    static String stretchWords(String body, int target) {
        int pad = Math.min(target - body.length(), MAX_TOTAL);
        if (pad <= 0) return body;
        String[] words = body.split(" ");
        int[] pos = new int[words.length];
        List<Integer> elig = new ArrayList<>();
        for (int w = 0; w < words.length; w++) {
            pos[w] = chooseJoinPoint(words[w]);
            if (pos[w] > 0) elig.add(w);
        }
        if (elig.isEmpty()) return body;
        // longest words first (stable), keep at most MAX_RUNS
        elig.sort((x, y) -> words[y].length() - words[x].length());
        while (elig.size() > MAX_RUNS) elig.remove(elig.size() - 1);
        int[] share = new int[words.length];
        int left = pad;
        for (int round = 0; left > 0 && round < MAX_RUN; round++) {
            boolean any = false;
            for (int w : elig) {
                int cap = words[w].length() <= 4 ? MAX_RUN_SHORT : MAX_RUN;
                if (left > 0 && share[w] < cap) { share[w]++; left--; any = true; }
            }
            if (!any) break;
        }
        StringBuilder out = new StringBuilder(target + 8);
        for (int w = 0; w < words.length; w++) {
            if (w > 0) out.append(' ');
            String word = words[w];
            if (share[w] == 0) { out.append(word); continue; }
            out.append(word, 0, pos[w]).append(rep(share[w])).append(word.substring(pos[w]));
        }
        return out.toString();
    }

    /** Best join point inside a plain word (nearest the middle among good ones); -1 when none. */
    private static int chooseJoinPoint(String word) {
        int len = word.length();
        if (len < 3) return -1;
        int best = -1;
        double bestScore = 1e9;
        for (int i = 1; i < len; i++) {
            char left = word.charAt(i - 1);
            char right = word.charAt(i);
            if (!isArabicLetter(left) || !isArabicLetter(right)) continue;
            if (GOOD_LEFT.indexOf(left) < 0) continue;
            if (left == 'ل' && "اأإآ".indexOf(right) >= 0) continue; // keep the lam-alef ligature
            if (left == 'ل' && i == 2 && word.charAt(0) == 'ا') continue; // article lam
            double score = Math.abs(i - len / 2.0);
            if (score < bestScore) { bestScore = score; best = i; }
        }
        return best;
    }

    private static boolean isArabicLetter(char c) {
        return c >= 0x0621 && c <= 0x064A;
    }

    private static String rep(int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) sb.append(TATWEEL);
        return sb.toString();
    }
}
