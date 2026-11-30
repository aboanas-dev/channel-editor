package chanedit;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * SQLite channel databases (GX/4000-style: program_table, satellite_table, fav_prog_table, ...).
 * The database engine itself comes from a Backend (Android's built-in SQLite in the app).
 *
 * Edits are queued in memory and applied to a fresh copy of the file only on write().
 * An unedited file is returned byte for byte.
 *
 *  - rename: UPDATE program_table SET name
 *  - delete: removes the program row and every row that points at it by program id
 *            (audio_table, subtitle_table, fav_prog_table, sat_program_mapping_table)
 *  - reorder/sort: the existing disp_order values of the TV group (or radio group) are
 *            re-assigned in the new order; tv_type '0' = TV, '1' = radio.
 */
public final class SqliteFile {

    public interface Backend {
        /** Runs a SELECT; every column returned as text (null stays null). */
        List<String[]> query(String sql);
        /** Runs statements inside one transaction, then returns the whole database file. */
        byte[] applyAndDump(List<String> statements);
    }

    public interface Factory { Backend open(byte[] data); }

    public static final class Prog {
        public final long id;
        public String name;
        public final boolean radio;
        public final boolean fav, locked;
        public final long dispOrder;
        public final long satId;
        boolean renamed;
        Prog(long id, String name, boolean radio, boolean fav, boolean locked, long dispOrder, long satId) {
            this.id = id; this.name = name; this.radio = radio; this.fav = fav; this.locked = locked;
            this.dispOrder = dispOrder; this.satId = satId;
        }
        public void setName(String n) { name = n; renamed = true; }
    }

    public static final class Sat {
        public final long id; public String name; boolean renamed;
        Sat(long id, String name) { this.id = id; this.name = name; }
    }

    private final byte[] original;
    private final Backend backend;
    public final List<Prog> tv = new ArrayList<>();
    public final List<Prog> radio = new ArrayList<>();
    public final List<Sat> sats = new ArrayList<>();
    private final List<Prog> deleted = new ArrayList<>();
    private boolean reordered;

    private SqliteFile(byte[] data, Backend b) { original = data; backend = b; }

    public static boolean looksLike(byte[] d) {
        byte[] m = "SQLite format 3\0".getBytes(StandardCharsets.ISO_8859_1);
        if (d.length < 100) return false;
        for (int i = 0; i < m.length; i++) if (d[i] != m[i]) return false;
        return true;
    }

    public static SqliteFile parse(byte[] data, Factory f) {
        if (f == null) throw new IllegalArgumentException("SQLite is not available on this device");
        Backend b = f.open(data);
        SqliteFile s = new SqliteFile(data, b);
        List<String[]> chk = b.query("SELECT count(*) FROM sqlite_master WHERE name IN ('program_table')");
        if (chk.isEmpty() || "0".equals(chk.get(0)[0])) throw new IllegalArgumentException("SQLite file has no program_table (unsupported database)");
        for (String[] r : b.query("SELECT id, name FROM satellite_table ORDER BY disp_order, id")) {
            s.sats.add(new Sat(Long.parseLong(r[0]), r[1] == null ? "" : r[1]));
        }
        java.util.Set<Long> fav = new java.util.HashSet<>();
        for (String[] r : b.query("SELECT DISTINCT prog_id FROM fav_prog_table")) fav.add(Long.parseLong(r[0]));
        Map<Long, Long> satOf = new HashMap<>();
        for (String[] r : b.query("SELECT program_id, sat_id FROM sat_program_mapping_table")) satOf.put(Long.parseLong(r[0]), Long.parseLong(r[1]));
        for (String[] r : b.query("SELECT id, name, tv_type, disp_order, lock FROM program_table ORDER BY disp_order, id")) {
            long id = Long.parseLong(r[0]);
            boolean radio = "1".equals(r[2]);
            Long sat = satOf.get(id);
            Prog p = new Prog(id, r[1] == null ? "" : r[1], radio, fav.contains(id), r[4] != null && !r[4].equals("0"),
                    Long.parseLong(r[3]), sat == null ? -1 : sat);
            (radio ? s.radio : s.tv).add(p);
        }
        return s;
    }

    public int satelliteIndexOf(Prog p) {
        for (int i = 0; i < sats.size(); i++) if (sats.get(i).id == p.satId) return i;
        return -1;
    }

    public void setSatelliteName(int i, String n) { sats.get(i).name = n; sats.get(i).renamed = true; }
    public void delete(Prog p) { (p.radio ? radio : tv).remove(p); deleted.add(p); }
    public void move(boolean isRadio, int from, int to) {
        List<Prog> l = isRadio ? radio : tv;
        l.add(to, l.remove(from));
        reordered = true;
    }
    public void markReordered() { reordered = true; }

    static String lit(String s) { return "'" + s.replace("'", "''") + "'"; }

    /** The statements write() will run (exposed so tests can replay them on a real database). */
    public List<String> plan() {
        List<String> sql = new ArrayList<>();
        for (Prog p : tv) if (p.renamed) sql.add("UPDATE program_table SET name=" + lit(p.name) + " WHERE id=" + p.id);
        for (Prog p : radio) if (p.renamed) sql.add("UPDATE program_table SET name=" + lit(p.name) + " WHERE id=" + p.id);
        for (Sat s : sats) if (s.renamed) sql.add("UPDATE satellite_table SET name=" + lit(s.name) + " WHERE id=" + s.id);
        for (Prog p : deleted) {
            sql.add("DELETE FROM audio_table WHERE prog_id=" + p.id);
            sql.add("DELETE FROM subtitle_table WHERE prog_id=" + p.id);
            sql.add("DELETE FROM fav_prog_table WHERE prog_id=" + p.id);
            sql.add("DELETE FROM sat_program_mapping_table WHERE program_id=" + p.id);
            sql.add("DELETE FROM program_table WHERE id=" + p.id);
        }
        if (reordered) {
            for (List<Prog> g : java.util.Arrays.asList(tv, radio)) {
                TreeSet<Long> slots = new TreeSet<>();
                for (Prog p : g) slots.add(p.dispOrder);
                java.util.Iterator<Long> it = slots.iterator();
                for (Prog p : g) {
                    long v = it.next();
                    if (v != p.dispOrder) sql.add("UPDATE program_table SET disp_order=" + v + " WHERE id=" + p.id);
                }
            }
        }
        return sql;
    }

    public byte[] write() {
        List<String> sql = plan();
        if (sql.isEmpty()) return original;
        return backend.applyAndDump(sql);
    }
}
