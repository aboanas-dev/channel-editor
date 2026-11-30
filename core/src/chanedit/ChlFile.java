package chanedit;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * ".chl" channel list: a stream of compact JSON objects with no wrapper, in this order:
 * {"Type":"index",...} {"Type":"fav",...}* {"Type":"sat",...}* {"Type":"tp",...}* {"Type":"ch",...}*
 * Channels: "TVType":"TV"|"Radio", "Index" counts separately inside TV and Radio.
 * Favourite lists reference channels as "TPIndex-SID".
 *
 * Untouched objects are written back with their original text, so an unedited file is
 * saved byte for byte. Edits patch only the fields they change.
 */
public final class ChlFile {

    public static final class Ch {
        String raw;
        public final Map<String, Object> map;
        public final boolean radio;
        boolean dirtyName;
        public String name;
        Ch(String raw, Map<String, Object> m) {
            this.raw = raw; this.map = m;
            radio = "Radio".equals(Json.str(m, "TVType", "TV"));
            name = Json.str(m, "Name", "");
        }
        public void setName(String n) { name = n; dirtyName = true; }
        public boolean locked() { return Json.num(map, "Lock", 0) != 0; }
        public boolean scrambled() { return Json.num(map, "CA", 0) != 0; }
        String key() { return Json.num(map, "TPIndex", -1) + "-" + Json.num(map, "SID", -1); }
    }

    private static final class Seg {
        String raw; Map<String, Object> map; String type;
    }

    private final List<Seg> segs = new ArrayList<>();   // everything except channels, in order
    private int chPos = -1;                              // position in segs where channels go
    public final List<Ch> tv = new ArrayList<>();
    public final List<Ch> radio = new ArrayList<>();
    public final List<String> satNames = new ArrayList<>();
    public final List<Map<String, Object>> transponders = new ArrayList<>();
    public final List<Map<String, Object>> satellites = new ArrayList<>();
    private boolean favTouched;

    public static boolean looksLike(byte[] d) {
        String head = new String(d, 0, Math.min(d.length, 200), StandardCharsets.UTF_8);
        return head.startsWith("{\"Type\":\"index\"");
    }

    @SuppressWarnings("unchecked")
    public static ChlFile parse(byte[] data) {
        String s = new String(data, StandardCharsets.UTF_8);
        ChlFile f = new ChlFile();
        int pos = 0, n = s.length();
        while (pos < n) {
            if (s.charAt(pos) != '{') throw new IllegalArgumentException("unexpected data at char " + pos);
            int end = objectEnd(s, pos);
            String raw = s.substring(pos, end);
            Map<String, Object> m = (Map<String, Object>) Json.parse(raw);
            String type = Json.str(m, "Type", "");
            if (type.equals("ch")) {
                Ch c = new Ch(raw, m);
                (c.radio ? f.radio : f.tv).add(c);
                if (f.chPos < 0) f.chPos = f.segs.size();
            } else {
                Seg g = new Seg(); g.raw = raw; g.map = m; g.type = type;
                f.segs.add(g);
                if (type.equals("sat")) { f.satellites.add(m); f.satNames.add(Json.str(m, "Name", "").trim()); }
                if (type.equals("tp")) f.transponders.add(m);
            }
            pos = end;
        }
        if (f.chPos < 0) f.chPos = f.segs.size();
        if (f.segs.isEmpty() || !"index".equals(f.segs.get(0).type)) throw new IllegalArgumentException("missing index object");
        return f;
    }

    /** End (exclusive) of the JSON object starting at pos, skipping strings. */
    private static int objectEnd(String s, int pos) {
        int depth = 0; boolean str = false;
        for (int i = pos; i < s.length(); i++) {
            char c = s.charAt(i);
            if (str) { if (c == '\\') i++; else if (c == '"') str = false; continue; }
            if (c == '"') str = true;
            else if (c == '{') depth++;
            else if (c == '}') { if (--depth == 0) return i + 1; }
        }
        throw new IllegalArgumentException("truncated JSON object");
    }

    public int satelliteOf(Ch c) {
        int tp = Json.num(c.map, "TPIndex", -1);
        if (tp >= 0 && tp < transponders.size()) return Json.num(transponders.get(tp), "SatIndex", -1);
        return -1;
    }

    public void setSatelliteName(int i, String name) {
        Seg g = null; int k = 0;
        for (Seg x : segs) if (x.type.equals("sat") && k++ == i) { g = x; break; }
        if (g == null) return;
        g.raw = replaceString(g.raw, "Name", name);
        g.map.put("Name", name);
        satNames.set(i, name.trim());
    }

    public boolean isFavourite(Ch c) {
        String k = c.key();
        for (Seg g : segs) if (g.type.equals("fav")) {
            if (listOf(g.map, "TVChs").contains(k) || listOf(g.map, "RadioChs").contains(k)) return true;
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> listOf(Map<String, Object> m, String key) {
        Object o = m.get(key);
        return o instanceof List ? (List<Object>) o : new ArrayList<Object>();
    }

    /** Removes a channel; favourite lists lose the reference when no other channel shares its key. */
    public void delete(Ch c) {
        (c.radio ? radio : tv).remove(c);
        favTouched = true;
    }

    public void move(boolean isRadio, int from, int to) {
        List<Ch> l = isRadio ? radio : tv;
        l.add(to, l.remove(from));
    }

    private static String replaceString(String raw, String field, String value) {
        String tag = "\"" + field + "\":\"";
        int a = raw.indexOf(tag);
        if (a < 0) return raw;
        int i = a + tag.length();
        while (raw.charAt(i) != '"') { if (raw.charAt(i) == '\\') i++; i++; }
        return raw.substring(0, a) + "\"" + field + "\":" + Json.write(value) + raw.substring(i + 1);
    }

    private static String replaceInt(String raw, String field, int value) {
        String tag = "\"" + field + "\":";
        int a = raw.indexOf(tag);
        if (a < 0) return raw;
        int i = a + tag.length(), j = i;
        while (j < raw.length() && (Character.isDigit(raw.charAt(j)) || raw.charAt(j) == '-')) j++;
        return raw.substring(0, i) + value + raw.substring(j);
    }

    public byte[] write() {
        Set<String> alive = new LinkedHashSet<>();
        for (Ch c : tv) alive.add(c.key());
        for (Ch c : radio) alive.add(c.key());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i <= segs.size(); i++) {
            if (i == chPos) {
                int idx = 0;
                for (Ch c : tv) sb.append(chText(c, idx++));
                idx = 0;
                for (Ch c : radio) sb.append(chText(c, idx++));
            }
            if (i == segs.size()) break;
            Seg g = segs.get(i);
            String raw = g.raw;
            if (g.type.equals("index")) {
                raw = replaceInt(raw, "ChTV", tv.size());
                raw = replaceInt(raw, "CHRadio", radio.size());
            } else if (g.type.equals("fav") && favTouched) {
                Map<String, Object> m = new LinkedHashMap<>(g.map);
                for (String k : new String[]{"TVChs", "RadioChs"}) {
                    List<Object> keep = new ArrayList<>();
                    for (Object o : listOf(g.map, k)) if (alive.contains(String.valueOf(o))) keep.add(o);
                    m.put(k, keep);
                }
                String rebuilt = Json.write(m);
                if (!rebuilt.equals(raw)) raw = rebuilt;
            }
            sb.append(raw);
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String chText(Ch c, int idx) {
        String raw = c.raw;
        if (Json.num(c.map, "Index", -1) != idx) raw = replaceInt(raw, "Index", idx);
        if (c.dirtyName) raw = replaceString(raw, "Name", c.name);
        return raw;
    }
}
