package chanedit;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Unified facade over the supported receiver formats.
 * Detects the format, exposes a common channel view, and applies the
 * edit operations (rename/arabize/delete) the app offers.
 */
public final class Editor {

    public interface ChannelView {
        String getName();
        void setName(String name);
        String getKind();   // "TV" / "Radio"
        boolean isScrambled();
        boolean isFavourite();
        /** Favourite-group bitmask (Sunplus), or -1 when the format does not expose it. */
        int getFavGroup();
        void setFavGroup(int mask);
        /** HD flag: the record when the format has one, otherwise sniffed from the name. */
        default boolean isHd() {
            String n = getName();
            if (n == null) return false;
            String u = n.toUpperCase(java.util.Locale.ROOT);
            return u.contains("HD") || u.contains("FHD") || u.contains("UHD") || u.contains("4K");
        }
    }

    private SunplusDk sunplus;
    private SdxFile sdx;
    private ChlFile chl;
    private SqliteFile sql;
    /** Set by the app: opens SQLite files with the platform engine. */
    public static SqliteFile.Factory sqliteFactory;
    private String formatName;

    public String getFormatName() { return formatName; }

    public static Editor open(byte[] data) {
        Editor e = new Editor();
        if (SunplusDk.looksLike(data)) {
            e.sunplus = SunplusDk.parse(data);
            e.formatName = "Sunplus DK (" + e.sunplus.typeName() + ")";
        } else if (SqliteFile.looksLike(data)) {
            e.sql = SqliteFile.parse(data, sqliteFactory);
            e.formatName = "SQLite (program_table)";
        } else if (ChlFile.looksLike(data)) {
            e.chl = ChlFile.parse(data);
            e.formatName = "CHL (JSON list)";
        } else if (SdxFile.looksLike(data)) {
            e.sdx = SdxFile.parse(data);
            e.formatName = "GTMedia/GX SDX";
        } else {
            throw new IllegalArgumentException("Unsupported file: no Sunplus db15 magic and no SDX JSON stream found");
        }
        return e;
    }

    /** True when favourite flags are readable for this format (Sunplus). */
    public boolean supportsFavourites() { return sunplus != null; }

    private List<SqliteFile.Prog> sqlAll() {
        List<SqliteFile.Prog> l = new ArrayList<>(sql.tv);
        l.addAll(sql.radio);
        return l;
    }

    private List<ChlFile.Ch> chlAll() {
        List<ChlFile.Ch> l = new ArrayList<>(chl.tv);
        l.addAll(chl.radio);
        return l;
    }

    public int channelCount() {
        if (sunplus != null) return sunplus.channels.size();
        if (chl != null) return chl.tv.size() + chl.radio.size();
        if (sql != null) return sql.tv.size() + sql.radio.size();
        return sdx.tvPrograms.size() + sdx.radioPrograms.size();
    }

    public List<ChannelView> channels() {
        List<ChannelView> out = new ArrayList<>();
        if (sunplus != null) {
            for (final SunplusDk.Channel c : sunplus.channels) {
                out.add(new ChannelView() {
                    public String getName() { return c.name; }
                    public void setName(String n) { c.setName(n); }
                    public String getKind() { return c.isRadio() ? "Radio" : "TV"; }
                    public boolean isScrambled() { return c.scrambled; }
                    public boolean isFavourite() { return c.favGroup != 0; }
                    public int getFavGroup() { return c.favGroup; }
                    public void setFavGroup(int m) { c.setFavGroup(m); }
                    public boolean isHd() { return c.isHd(); }
                });
            }
        } else if (sql != null) {
            for (final SqliteFile.Prog c : sqlAll()) {
                out.add(new ChannelView() {
                    public String getName() { return c.name.trim(); }
                    public void setName(String n) { c.setName(n); }
                    public String getKind() { return c.radio ? "Radio" : "TV"; }
                    public boolean isScrambled() { return c.locked; }
                    public boolean isFavourite() { return c.fav; }
                    public int getFavGroup() { return -1; }
                    public void setFavGroup(int m) { }
                });
            }
        } else if (chl != null) {
            for (final ChlFile.Ch c : chlAll()) {
                out.add(new ChannelView() {
                    public String getName() { return c.name.trim(); }
                    public void setName(String n) { c.setName(n); }
                    public String getKind() { return c.radio ? "Radio" : "TV"; }
                    public boolean isScrambled() { return c.scrambled() || c.locked(); }
                    public boolean isFavourite() { return chl.isFavourite(c); }
                    public int getFavGroup() { return -1; }
                    public void setFavGroup(int m) { }
                });
            }
        } else {
            for (final java.util.Map<String, Object> p : sdx.tvPrograms) {
                out.add(sdxView(p, "TV"));
            }
            for (final java.util.Map<String, Object> p : sdx.radioPrograms) {
                out.add(sdxView(p, "Radio"));
            }
        }
        return out;
    }

    private ChannelView sdxView(final java.util.Map<String, Object> p, final String kind) {
        return new ChannelView() {
            public String getName() { return sdx.name(p); }
            public void setName(String n) { sdx.setName(p, n); }
            public String getKind() { return kind; }
            public boolean isScrambled() { return sdx.isLocked(p); }
            public boolean isFavourite() { return false; }
            public int getFavGroup() { return -1; }
            public void setFavGroup(int m) { }
        };
    }

    /** Satellite names in file order (for browse-by-satellite). */
    public java.util.List<String> satelliteNames() {
        java.util.List<String> out = new ArrayList<>();
        if (sunplus != null) {
            for (SunplusDk.Satellite s : sunplus.satellites) out.add(s.name);
        } else if (sql != null) {
            for (SqliteFile.Sat s : sql.sats) out.add(s.name.trim());
        } else if (chl != null) {
            out.addAll(chl.satNames);
        } else {
            for (java.util.Map<String, Object> s : sdx.satellites) {
                out.add(Json.str(s, "SatName", "").trim());
            }
        }
        return out;
    }

    public static final int SAT_NAME_MAX = 18;

    /** Renames satellite i. Names are cut to SAT_NAME_MAX chars (the field holds 20 bytes). */
    public String setSatelliteName(int i, String name) {
        String n = name == null ? "" : name.trim();
        if (Tatweel.hasArabic(n)) n = Tatweel.strip(n).trim();
        if (n.length() > SAT_NAME_MAX) n = n.substring(0, SAT_NAME_MAX).trim();
        // kashida to the 18-char limit, never after the last letter
        if (Tatweel.hasArabic(n)) n = Tatweel.stretch(n, SAT_NAME_MAX);
        if (n.length() > SAT_NAME_MAX) n = Tatweel.strip(n);
        if (sunplus != null) {
            sunplus.satellites.get(i).setName(n);
            return sunplus.satellites.get(i).name;
        }
        if (sql != null) { sql.setSatelliteName(i, n); return n; }
        if (chl != null) { chl.setSatelliteName(i, n); return n; }
        sdx.satellites.get(i).put("SatName", n);
        return n;
    }

    /** Arabizes Latin satellite names (Nilesat 7W -> نايل سات 7غ). Returns how many changed. */
    public int arabizeSatellites() {
        int changed = 0;
        java.util.List<String> names = satelliteNames();
        for (int i = 0; i < names.size(); i++) {
            String ar = SatNames.arabize(names.get(i));
            if (ar != null) { setSatelliteName(i, ar); changed++; }
        }
        return changed;
    }

    /** Satellite index for the channel at the given flat index, or -1 when unknown. */
    public int satelliteOfChannel(int flatIndex) {
        if (sunplus != null) {
            SunplusDk.Channel c = sunplus.channels.get(flatIndex);
            if (c.transponderIndex >= 0 && c.transponderIndex < sunplus.transponders.size()) {
                return sunplus.transponders.get(c.transponderIndex).satelliteIndex;
            }
            return -1;
        }
        if (sql != null) return sql.satelliteIndexOf(sqlAll().get(flatIndex));
        if (chl != null) return chl.satelliteOf(chlAll().get(flatIndex));
        int tv = sdx.tvPrograms.size();
        java.util.Map<String, Object> p = flatIndex < tv
                ? sdx.tvPrograms.get(flatIndex) : sdx.radioPrograms.get(flatIndex - tv);
        int tpIndex = Json.num(Json.obj(Json.obj(p, "stProgNo"), "unShort"), "sHi16", -1);
        for (java.util.Map<String, Object> t : sdx.transponders) {
            if (Json.num(Json.obj(t, "stFlag"), "TPIndex", -1) == tpIndex) {
                return Json.num(Json.obj(t, "stFlag"), "SatIndex", -1);
            }
        }
        return -1;
    }

    /**
     * Stable-sort channels by category (Quran/News/Sports/Kids/Movies/Series/Music/Variety).
     * TV and radio blocks stay separate (the file layout stores all TV before all radio),
     * and each channel's favourite-group byte rides along untouched.
     */
    public void sortByCategory() {
        if (sunplus != null) {
            sunplus.channels.sort((a, b) -> {
                if (a.kind != b.kind) return a.kind - b.kind; // TV block before radio block
                return Integer.compare(Categories.rank(Categories.detect(a.name)),
                        Categories.rank(Categories.detect(b.name)));
            });
            // List.sort is stable: original order kept inside each category
        } else if (sql != null) {
            java.util.Comparator<SqliteFile.Prog> cmp = (a, b) -> Integer.compare(Categories.rank(Categories.detect(a.name.trim())),
                    Categories.rank(Categories.detect(b.name.trim())));
            sql.tv.sort(cmp);
            sql.radio.sort(cmp);
            sql.markReordered();
        } else if (chl != null) {
            java.util.Comparator<ChlFile.Ch> cmp = (a, b) -> Integer.compare(Categories.rank(Categories.detect(a.name.trim())),
                    Categories.rank(Categories.detect(b.name.trim())));
            chl.tv.sort(cmp);
            chl.radio.sort(cmp);
        } else {
            sdx.tvPrograms.sort((a, b) -> Integer.compare(
                    Categories.rank(Categories.detect(sdx.name(a))),
                    Categories.rank(Categories.detect(sdx.name(b)))));
            sdx.radioPrograms.sort((a, b) -> Integer.compare(
                    Categories.rank(Categories.detect(sdx.name(a))),
                    Categories.rank(Categories.detect(sdx.name(b)))));
        }
    }

    /**
     * Manual ordering: moves the channel at flat index {@code from} so it takes the place of
     * the one at {@code to} (others shift by one). TV and radio stay in their own blocks:
     * returns false and changes nothing when the two are of different kinds or out of range.
     */
    public boolean moveChannel(int from, int to) {
        if (from == to || from < 0 || to < 0 || from >= channelCount() || to >= channelCount()) return false;
        if (sunplus != null) {
            if (sunplus.channels.get(from).kind != sunplus.channels.get(to).kind) return false;
            sunplus.channels.add(to, sunplus.channels.remove(from));
            return true;
        }
        if (sql != null) {
            int ntv = sql.tv.size();
            if ((from < ntv) != (to < ntv)) return false;
            if (from < ntv) sql.move(false, from, to); else sql.move(true, from - ntv, to - ntv);
            return true;
        }
        if (chl != null) {
            int ntv = chl.tv.size();
            if ((from < ntv) != (to < ntv)) return false;
            if (from < ntv) chl.move(false, from, to); else chl.move(true, from - ntv, to - ntv);
            return true;
        }
        int tv = sdx.tvPrograms.size();
        if ((from < tv) != (to < tv)) return false;
        List<java.util.Map<String, Object>> l = from < tv ? sdx.tvPrograms : sdx.radioPrograms;
        int off = from < tv ? 0 : tv;
        l.add(to - off, l.remove(from - off));
        return true;
    }

    /** Deletes the channel at the given flat index (TV channels first, then radio). */
    public void deleteChannel(int index) {
        if (sunplus != null) {
            sunplus.channels.remove(index);
        } else if (sql != null) {
            sql.delete(sqlAll().get(index));
        } else if (chl != null) {
            chl.delete(chlAll().get(index));
        } else {
            int tv = sdx.tvPrograms.size();
            if (index < tv) sdx.tvPrograms.remove(index);
            else sdx.radioPrograms.remove(index - tv);
        }
    }

    /** Deletes channels whose names look like tests/placeholders. Returns how many were removed. */
    public int deleteTestChannels() {
        int removed = 0;
        if (sql != null) {
            for (SqliteFile.Prog c : sqlAll()) if (Cleanup.looksLikeTestChannel(c.name)) { sql.delete(c); removed++; }
            return removed;
        }
        if (chl != null) {
            for (ChlFile.Ch c : chlAll()) if (Cleanup.looksLikeTestChannel(c.name)) { chl.delete(c); removed++; }
            return removed;
        }
        if (sunplus != null) {
            for (Iterator<SunplusDk.Channel> it = sunplus.channels.iterator(); it.hasNext();) {
                if (Cleanup.looksLikeTestChannel(it.next().name)) { it.remove(); removed++; }
            }
        } else {
            for (Iterator<java.util.Map<String, Object>> it = sdx.tvPrograms.iterator(); it.hasNext();) {
                if (Cleanup.looksLikeTestChannel(sdx.name(it.next()))) { it.remove(); removed++; }
            }
            for (Iterator<java.util.Map<String, Object>> it = sdx.radioPrograms.iterator(); it.hasNext();) {
                if (Cleanup.looksLikeTestChannel(sdx.name(it.next()))) { it.remove(); removed++; }
            }
        }
        return removed;
    }


    // ---------------- previews (nothing changes until applied) ----------------

    /** A proposed rename of one channel (flat index). */
    public static final class Change {
        public final int index;
        public final String oldName, newName;
        /** false = rule-based guess (shown unticked by default). */
        public final boolean confident;
        public Change(int i, String o, String n) { this(i, o, n, true); }
        public Change(int i, String o, String n, boolean c) { index = i; oldName = o; newName = n; confident = c; }
    }

    /** What arabizeNames(includeTransliteration) would rename, without changing anything. */
    public List<Change> previewArabize(boolean includeTransliteration) {
        List<Change> out = new ArrayList<>();
        List<ChannelView> all = channels();
        for (int i = 0; i < all.size(); i++) {
            String old = all.get(i).getName();
            Arabizer.Result r = Arabizer.arabize(old);
            if (r.arabic != null && (r.method == Arabizer.Method.DICTIONARY || r.method == Arabizer.Method.WORDS
                    || (includeTransliteration && r.method == Arabizer.Method.TRANSLITERATION))) {
                out.add(new Change(i, old, Tatweel.stretch(r.arabic), r.confident));
            }
        }
        return out;
    }

    /** What stretchArabicNames would change. */
    public List<Change> previewStretch() {
        List<Change> out = new ArrayList<>();
        List<ChannelView> all = channels();
        for (int i = 0; i < all.size(); i++) {
            String n = all.get(i).getName();
            if (Tatweel.hasArabic(n) && n.indexOf(Tatweel.TATWEEL) < 0) {
                String st = Tatweel.stretch(n);
                if (!st.equals(n)) out.add(new Change(i, n, st));
            }
        }
        return out;
    }

    /** Applies the given renames (indices must come from a preview of the current state). */
    public int applyChanges(List<Change> changes) {
        List<ChannelView> all = channels();
        int n = 0;
        for (Change c : changes) {
            if (c.index >= 0 && c.index < all.size()) { all.get(c.index).setName(c.newName); n++; }
        }
        return n;
    }

    /** Flat indices of channels that look like tests/placeholders. */
    public List<Integer> findTestChannels() {
        List<Integer> out = new ArrayList<>();
        List<ChannelView> all = channels();
        for (int i = 0; i < all.size(); i++) if (Cleanup.looksLikeTestChannel(all.get(i).getName())) out.add(i);
        return out;
    }

    /** Deletes channels by flat index (any order). */
    public int deleteChannels(java.util.Collection<Integer> indices) {
        List<Integer> sorted = new ArrayList<>(new java.util.TreeSet<Integer>(indices));
        java.util.Collections.reverse(sorted);
        for (int i : sorted) deleteChannel(i);
        return sorted.size();
    }

    /** Channel count per category in Categories.ORDER order (TV channels only; radio stays last). */
    public int[] categoryCounts() {
        int[] cnt = new int[Categories.ORDER.length];
        for (ChannelView c : channels()) {
            if ("Radio".equals(c.getKind())) continue;
            int k = Categories.rank(Categories.detect(c.getName()));
            if (k >= 0 && k < cnt.length) cnt[k]++;
        }
        return cnt;
    }

    /** Arabizes channel names: curated dictionary + word-level renderings (both safe). */
    public int arabizeNames() {
        return arabizeNames(false);
    }

    /**
     * Arabizes channel names. Dictionary and word-level renderings always apply; with
     * includeTransliteration, unknown names get a rough Latin-to-Arabic transliteration
     * (approximate - review before saving). Returns how many were renamed.
     */
    public int arabizeNames(boolean includeTransliteration) {
        int changed = 0;
        for (ChannelView c : channels()) {
            Arabizer.Result r = Arabizer.arabize(c.getName());
            if (r.method == Arabizer.Method.DICTIONARY || r.method == Arabizer.Method.WORDS
                    || (includeTransliteration && r.method == Arabizer.Method.TRANSLITERATION)) {
                if (r.arabic != null) {
                    // arabized names get tatweel/kashida stretching to a uniform length,
                    // matching the style of ready-made channel lists
                    c.setName(Tatweel.stretch(r.arabic));
                    changed++;
                }
            }
        }
        return changed;
    }

    /**
     * Stretches Arabic names that have no tatweel yet to a uniform length.
     * Already-stretched names are left untouched (their manual style is preserved).
     * Returns how many were changed.
     */
    public int stretchArabicNames() {
        int changed = 0;
        for (ChannelView c : channels()) {
            String n = c.getName();
            if (Tatweel.hasArabic(n) && n.indexOf(Tatweel.TATWEEL) < 0) {
                String s = Tatweel.stretch(n);
                if (!s.equals(n)) {
                    c.setName(s);
                    changed++;
                }
            }
        }
        return changed;
    }

    // ---------------- cleanup: adult, duplicates, scrambled ----------------

    /** Flat indices of channels whose names look adult. */
    public List<Integer> findAdultChannels() {
        List<Integer> out = new ArrayList<>();
        List<ChannelView> all = channels();
        for (int i = 0; i < all.size(); i++) if (Cleanup.looksLikeAdultChannel(all.get(i).getName())) out.add(i);
        return out;
    }

    /** Flat indices of scrambled (encrypted) channels. */
    public List<Integer> findScrambledChannels() {
        List<Integer> out = new ArrayList<>();
        List<ChannelView> all = channels();
        for (int i = 0; i < all.size(); i++) if (all.get(i).isScrambled()) out.add(i);
        return out;
    }

    /** Repeat names: the first one is kept and the later ones are returned. TV and radio are counted separately. */
    public List<Integer> findDuplicateChannels() {
        List<Integer> out = new ArrayList<>();
        List<ChannelView> all = channels();
        java.util.Set<String> tv = new java.util.HashSet<>(), radio = new java.util.HashSet<>();
        for (int i = 0; i < all.size(); i++) {
            ChannelView c = all.get(i);
            String k = Shape.dupKey(c.getName());
            if (k.isEmpty()) continue;
            java.util.Set<String> seen = "Radio".equals(c.getKind()) ? radio : tv;
            if (!seen.add(k)) out.add(i);
        }
        return out;
    }

    // ---------------- ordering ----------------

    private static final java.text.Collator AR = java.text.Collator.getInstance(new java.util.Locale("ar", "EG"));

    private static int byName(String a, String b) {
        return AR.compare(Tatweel.strip(a), Tatweel.strip(b));
    }

    /** Alphabetical by name, TV block first and radio block last (the file layout keeps them apart). */
    public void sortByName() {
        if (sunplus != null) {
            sunplus.channels.sort((a, b) -> a.kind != b.kind ? a.kind - b.kind : byName(a.name, b.name));
        } else if (sql != null) {
            java.util.Comparator<SqliteFile.Prog> cmp = (a, b) -> byName(a.name, b.name);
            sql.tv.sort(cmp);
            sql.radio.sort(cmp);
            sql.markReordered();
        } else if (chl != null) {
            java.util.Comparator<ChlFile.Ch> cmp = (a, b) -> byName(a.name, b.name);
            chl.tv.sort(cmp);
            chl.radio.sort(cmp);
        } else {
            java.util.Comparator<java.util.Map<String, Object>> cmp = (a, b) -> byName(sdx.name(a), sdx.name(b));
            sdx.tvPrograms.sort(cmp);
            sdx.radioPrograms.sort(cmp);
        }
    }

    /** Groups channels by satellite, in the order the satellites appear in the file. */
    public void sortBySatellite() {
        if (sunplus != null) {
            sunplus.channels.sort((a, b) -> a.kind != b.kind ? a.kind - b.kind
                    : Integer.compare(satOf(a), satOf(b)));
        } else if (sql != null) {
            java.util.Comparator<SqliteFile.Prog> cmp = (a, b) -> Integer.compare(sql.satelliteIndexOf(a), sql.satelliteIndexOf(b));
            sql.tv.sort(cmp);
            sql.radio.sort(cmp);
            sql.markReordered();
        } else if (chl != null) {
            java.util.Comparator<ChlFile.Ch> cmp = (a, b) -> Integer.compare(chl.satelliteOf(a), chl.satelliteOf(b));
            chl.tv.sort(cmp);
            chl.radio.sort(cmp);
        } else {
            java.util.Comparator<java.util.Map<String, Object>> cmp = (a, b) -> Integer.compare(sdxSat(a), sdxSat(b));
            sdx.tvPrograms.sort(cmp);
            sdx.radioPrograms.sort(cmp);
        }
    }

    private int satOf(SunplusDk.Channel c) {
        if (c.transponderIndex >= 0 && c.transponderIndex < sunplus.transponders.size()) {
            return sunplus.transponders.get(c.transponderIndex).satelliteIndex;
        }
        return 9999;
    }

    private int sdxSat(java.util.Map<String, Object> p) {
        int tp = Json.num(Json.obj(Json.obj(p, "stProgNo"), "unShort"), "sHi16", -1);
        for (java.util.Map<String, Object> t : sdx.transponders) {
            if (Json.num(Json.obj(t, "stFlag"), "TPIndex", -1) == tp) {
                return Json.num(Json.obj(t, "stFlag"), "SatIndex", -1);
            }
        }
        return 9999;
    }

    /** Moves a channel to a new position among the channels of its own kind (TV or radio). */
    public boolean moveTo(int from, int target) {
        if (from < 0 || target < 0 || from >= channelCount() || target >= channelCount()) return false;
        if (from == target) return true;
        int step = target > from ? 1 : -1;
        boolean any = false;
        while (from != target) {
            if (!moveChannel(from, from + step)) break;
            from += step;
            any = true;
        }
        return any;
    }

    // ---------------- coverage, beautify, kashida modes ----------------

    private static boolean hasLatin(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')) return true;
        }
        return false;
    }

    /**
     * How many Latin-named channels the arabizer can turn into Arabic.
     * Returns {covered, latinLeft, totalChannels}. "covered" counts every channel that gets
     * an Arabic rendering, including the phonetic guesses the user reviews.
     */
    public int[] arabizeCoverage() {
        int covered = 0, left = 0;
        List<ChannelView> all = channels();
        for (ChannelView c : all) {
            String n = c.getName();
            if (!hasLatin(n)) continue;
            Arabizer.Result r = Arabizer.arabize(n);
            if (r != null && r.arabic != null) covered++; else left++;
        }
        return new int[]{covered, left, all.size()};
    }

    /** What beautify (whitespace, Persian letters, shouting caps) would change. */
    public List<Change> previewBeautify() {
        List<Change> out = new ArrayList<>();
        List<ChannelView> all = channels();
        for (int i = 0; i < all.size(); i++) {
            String n = all.get(i).getName();
            String b = Shape.beautify(n);
            if (!b.equals(n)) out.add(new Change(i, n, b));
        }
        return out;
    }

    public static final int KASHIDA_REMOVE = 0, KASHIDA_FIXED = 1, KASHIDA_RELATIVE = 2;

    /**
     * What a kashida pass would change. mode: remove all tatweel, stretch to a fixed length,
     * or stretch to a multiple of the current length. Our restrained style (few runs, never
     * after the last letter) still applies, so a fixed length is a target and not a promise.
     */
    public List<Change> previewKashida(int mode, int target, double factor) {
        List<Change> out = new ArrayList<>();
        List<ChannelView> all = channels();
        for (int i = 0; i < all.size(); i++) {
            String n = all.get(i).getName();
            if (!Tatweel.hasArabic(n)) continue;
            String plain = Tatweel.strip(n);
            String res;
            if (mode == KASHIDA_REMOVE) res = plain;
            else if (mode == KASHIDA_FIXED) res = Tatweel.stretch(plain, target);
            else res = Tatweel.stretch(plain, Math.max(plain.length(), (int) Math.round(plain.length() * factor)));
            if (!res.equals(n)) out.add(new Change(i, n, res));
        }
        return out;
    }

    public byte[] save() {
        if (sunplus != null) return sunplus.write();
        if (sql != null) return sql.write();
        if (chl != null) return chl.write();
        return sdx.write();
    }
}
