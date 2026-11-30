package chanedit;

import java.util.Locale;

/**
 * Keyword-based channel categoriser (Arabic + Latin keywords over the channel name,
 * tatweel stripped first). Heuristic by nature: ambiguous names land in VARIETY.
 */
public final class Categories {

    public enum Cat {
        QURAN("قرآن ودين"),
        NEWS("أخبار"),
        SPORTS("رياضة"),
        KIDS("أطفال"),
        MOVIES("أفلام"),
        SERIES("مسلسلات ودراما"),
        MUSIC("موسيقى"),
        VARIETY("منوعات");

        public final String arabic;
        Cat(String arabic) { this.arabic = arabic; }
    }

    /** Display/sort order used by category reordering. */
    public static final Cat[] ORDER = {
            Cat.QURAN, Cat.NEWS, Cat.SPORTS, Cat.KIDS, Cat.MOVIES, Cat.SERIES, Cat.MUSIC, Cat.VARIETY
    };

    public static final Cat[] DEFAULT_ORDER = ORDER.clone();

    /** Replaces the display/sort order in place. Ignored unless it lists every category exactly once. */
    public static boolean setOrder(Cat[] o) {
        if (o == null || o.length != ORDER.length) return false;
        java.util.Set<Cat> seen = new java.util.HashSet<>(java.util.Arrays.asList(o));
        if (seen.size() != ORDER.length) return false;
        System.arraycopy(o, 0, ORDER, 0, ORDER.length);
        return true;
    }

    public static String orderToString() {
        StringBuilder sb = new StringBuilder();
        for (Cat c : ORDER) { if (sb.length() > 0) sb.append(','); sb.append(c.name()); }
        return sb.toString();
    }

    public static boolean setOrderFromString(String s) {
        if (s == null || s.isEmpty()) return false;
        String[] parts = s.split(",");
        Cat[] o = new Cat[parts.length];
        try { for (int i = 0; i < parts.length; i++) o[i] = Cat.valueOf(parts[i].trim()); }
        catch (IllegalArgumentException e) { return false; }
        return setOrder(o);
    }

    public static int rank(Cat c) {
        for (int i = 0; i < ORDER.length; i++) if (ORDER[i] == c) return i;
        return ORDER.length;
    }

    private static final String[][] RULES = {
            // checked top to bottom; first hit wins
            {"KIDS", "أطفال", "اطفال", "كرتون", "cartoon", "kids", "kidz", "spacetoon", "سبيستون",
                    "nickelodeon", "disney", "baby tv", "بيبي", "طيور", "toys", "ماجد", "majid",
                    "boomerang", "jeem", "جيم", "بارني", "barney", "babyfirst", "cn arabia", "كوكي", "koky"},
            {"QURAN", "قرآن", "قران", "quran", "السنة", "سنة", "نبوية", "سنة نبوية", "sunnah", "حديث", "اقرأ", "إقرأ",
                    "iqraa", "الرحمة", "al rahma", "alrahma", "مكة", "mecca", "makkah", "طيبة", "تيبة",
                    "الشريعة", "الفتاوى", "فتاوى", "الرسالة", "الحكمة", "الدعوة", "aldawah", "الصفا",
                    "المعتصم", "السلام", "islam", "دين", "المدينة", "madina", "الناس", "al nas",
                    "وصال", "wesal", "الرحمن", "الإسراء", "القدس", "quds", "أزهري", "azhari", "مصر قرآن",
                    "المجد للقرآن", "majed quran", "تكبيرات"},
            {"SPORTS", "sport", "سبورت", "bein", "بي إن", "arena", "ارينا", "stadium", "كورة", "kora",
                    "wwe", "fight", "nba", "golf", "football", "soccer", "رياضة", "رياضيه", "dazn",
                    "eurosport", "الكأس", "alkass", "ssc", "رياضي", "abu's sport", "ad sports",
                    "dubai sports", "on sport", "أون سبورت", "تايم سبورت", "time sport"},
            {"NEWS", "news", "أخبار", "اخبار", "الحدث", "hadath", "cnn", "bbc", "sky news", "فرانس 24",
                    "france24", "france 24", "al arabiya", "العربية", "الجزيرة", "jazeera", "إخبارية",
                    "الإخبارية", "الاخباريه", "cnbc", "bloomberg", "euronews", "يورو نيوز", "dw",
                    "القاهرة الإخبارية", "extra news", "اكسترا", "الشرق للأخبار", "asharq", "الشرقية نيوز"},
            {"MOVIES", "cinema", "سينما", "film", "فيلم", "movie", "أفلام", "افلام", "aflam",
                    "box office", "amc", "star movie", "fox movie", "top movie", "سينما بلس"},
            {"SERIES", "drama", "دراما", "مسلسلات", "مسلسل", "series", "حكايات", "hekayat", "hikayat",
                    "شاهد", "shahid", "سيريز", "تليفزيوني"},
            {"MUSIC", "music", "موسيقى", "طرب", "mazzika", "مزيكا", "melody", "أغاني", "اغاني",
                    "songs", "أنغامي", "mtv", "hits", "كليب", "clip", "طربيات"},
    };

    public static Cat detect(String name) {
        if (name == null) return Cat.VARIETY;
        String n = Tatweel.strip(name).toLowerCase(Locale.ROOT);
        if (n.isEmpty()) return Cat.VARIETY;
        // documentaries count as variety, checked before news ("الجزيرة الوثائقية")
        if (n.contains("وثائق") || n.contains("documentary") || n.contains("وثائقية")) return Cat.VARIETY;
        for (String[] rule : RULES) {
            for (int i = 1; i < rule.length; i++) {
                if (n.contains(rule[i])) return Cat.valueOf(rule[0]);
            }
        }
        return Cat.VARIETY;
    }
}
