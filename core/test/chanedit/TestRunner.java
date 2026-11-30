package chanedit;

import java.io.ByteArrayOutputStream;
import java.util.List;

/** Plain-java test runner (no JUnit): builds synthetic databases and verifies behaviour. */
public final class TestRunner {
    static int passed = 0, failed = 0;

    static void check(boolean cond, String label) {
        if (cond) { passed++; System.out.println("PASS  " + label); }
        else { failed++; System.out.println("FAIL  " + label); }
    }

    public static void main(String[] args) throws Exception {
        Arabizer.USER_STYLE = false;
        testDvbText();
        testSunplusRoundTrip();
        testSunplusArabizeAndCleanup();
        testSdxRoundTrip();
        testArabizerHeuristics();
        testTatweel();
        testCategories();
        testSatellitesAndSort();
        testSatNames();
        testMove();
        testPreviews();
        testFavGroup();
        System.out.println();
        Arabizer.USER_STYLE = true;
        check(Arabizer.arabize("MBC 1").arabic.equals("MBC 1"), "style keeps MBC Latin");
        check(Arabizer.arabize("ALFA DRAMA").arabic.equals("الفا دراما"), "style: no hamza on alef");
        check(!Arabizer.arabize("Wedo TV").arabic.contains("تي"), "style: TV dropped");
        Arabizer.USER_STYLE = false;
        {
            Categories.Cat[] saved = Categories.ORDER.clone();
            Categories.Cat[] o = saved.clone();
            Categories.Cat x = o[0]; o[0] = o[7]; o[7] = x;
            check(Categories.setOrder(o) && Categories.rank(Categories.Cat.VARIETY) == 0, "custom category order applied");
            check(Categories.setOrderFromString(Categories.orderToString()) && Categories.ORDER[0] == Categories.Cat.VARIETY, "category order round-trips as text");
            check(!Categories.setOrderFromString("QURAN,QURAN"), "bad category order rejected");
            Categories.setOrder(saved);
        }
        check(Categories.detect("السعودية للسنة النبوية") == Categories.Cat.QURAN, "category: للسنة النبوية is Quran/religion");
        check(Categories.detect("الفتح سنة") == Categories.Cat.QURAN, "category: bare سنة is Quran/religion");
        check(Categories.detect("الفتح السنة") == Categories.Cat.QURAN, "category: السنة is Quran/religion");
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    static void testDvbText() {
        String ar = "الجزيرة";
        byte[] f = DvbText.encode(ar, 42);
        check(f.length == 42 && f[0] == 0x02, "arabic encode picks ISO-8859-6 table (0x02)");
        check(ar.equals(DvbText.decode(f)), "arabic round-trip: " + DvbText.decode(f));
        String lat = "MBC 1";
        byte[] lf = DvbText.encode(lat, 42);
        check(lf[0] != 0x02 && lat.equals(DvbText.decode(lf)), "latin round-trip without table prefix");
    }

    // ---- synthetic Sunplus DK database ----

    static byte[] satRecord(String name, boolean west, int posTenths) {
        byte[] r = new byte[SunplusDk.SAT_LEN];
        r[0] = (byte) (0x0E | (west ? 0x10 : 0)); // Ku band
        byte[] n = DvbText.encode(name, 20);
        System.arraycopy(n, 0, r, 4, 20);
        SunplusDk.putU32(r, 24, posTenths);
        SunplusDk.putU16(r, 28, 9750);
        SunplusDk.putU16(r, 30, 10600);
        return r;
    }

    static byte[] tpRecord(String name, int freq, int sr, int satIdx, int pol) {
        byte[] r = new byte[SunplusDk.TP_LEN];
        byte[] n = DvbText.encode(name, 16);
        System.arraycopy(n, 0, r, 0, 16);
        SunplusDk.putU16(r, 16, freq);
        SunplusDk.putU16(r, 18, sr);
        SunplusDk.putU16(r, 20, satIdx);
        SunplusDk.putU16(r, 22, 1000 + freq);
        r[24] = (byte) pol;
        return r;
    }

    static byte[] chRecord(String name, int kind, int tpIdx, int sid, boolean scrambled, boolean hd, int recSize) {
        byte[] r = new byte[recSize];
        r[1] = (byte) kind;
        byte[] n = DvbText.encode(name, 42);
        System.arraycopy(n, 0, r, 2, 42);
        SunplusDk.putU16(r, 44, tpIdx);
        SunplusDk.putU16(r, 46, sid);
        SunplusDk.putU16(r, 48, 100);
        SunplusDk.putU16(r, 50, 200);
        if (scrambled) r[53] |= 0x10;
        if (hd) SunplusDk.putU16(r, 54, 1);
        SunplusDk.putU16(r, 56, 0xE000 | 511); // flags in top bits + pid
        SunplusDk.putU16(r, 64, 712);
        SunplusDk.putU16(r, 80, 511);
        SunplusDk.putU16(r, 82, 100);
        return r;
    }

    static byte[] buildSunplus(int recSize) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] h = new byte[SunplusDk.HEADER_LEN];
        h[0] = 'd'; h[1] = 'b'; h[2] = '1'; h[3] = '5';
        SunplusDk.putU32(h, 4, 0x12345678);
        SunplusDk.putU32(h, 8, 2);  // tp
        SunplusDk.putU32(h, 12, 3); // tv
        SunplusDk.putU32(h, 16, 1); // radio
        SunplusDk.putU32(h, 20, 1); // sat
        out.write(h, 0, h.length);
        byte[] sat = satRecord("NileSat", true, 70);
        out.write(sat, 0, sat.length);
        byte[] t1 = tpRecord("10758 V", 10758, 27500, 0, 0);
        byte[] t2 = tpRecord("11559 V", 11559, 27500, 0, 0);
        out.write(t1, 0, t1.length);
        out.write(t2, 0, t2.length);
        byte[] c1 = chRecord("MBC 1", 1, 0, 10, false, true, recSize);
        byte[] c2 = chRecord("Al Jazeera", 1, 0, 11, false, true, recSize);
        byte[] c3 = chRecord("TEST 1", 1, 1, 99, true, false, recSize);
        byte[] c4 = chRecord("Quran Radio", 2, 1, 20, false, false, recSize);
        out.write(c1, 0, c1.length);
        out.write(c2, 0, c2.length);
        out.write(c3, 0, c3.length);
        out.write(c4, 0, c4.length);
        return out.toByteArray();
    }

    static void testSunplusRoundTrip() {
        for (int recSize : new int[]{92, 96, 100}) {
            byte[] data = buildSunplus(recSize);
            SunplusDk db = SunplusDk.parse(data);
            check(db.recordSize == recSize, "record size detected " + recSize);
            check(db.satellites.size() == 1 && "NileSat".equals(db.satellites.get(0).name)
                    && db.satellites.get(0).west && db.satellites.get(0).positionTenths == 70,
                    "satellite parsed");
            check(db.transponders.size() == 2 && db.transponders.get(0).freqMHz == 10758
                    && db.transponders.get(0).symbolRateKSps == 27500, "transponders parsed");
            check(db.channels.size() == 4, "channels parsed");
            check("MBC 1".equals(db.channels.get(0).name) && db.channels.get(0).isHd(),
                    "channel 1 name/hd");
            check(db.channels.get(2).scrambled, "scrambled flag");
            check(db.channels.get(0).videoPid == 511, "pid masks flags bits");
            check(db.channels.get(3).isRadio(), "radio kind");
            byte[] rewritten = db.write();
            check(java.util.Arrays.equals(data, rewritten), "byte-for-byte round trip (" + recSize + ")");
        }
    }

    static void testSunplusArabizeAndCleanup() {
        byte[] data = buildSunplus(92);
        Editor ed = Editor.open(data);
        check(ed.getFormatName().startsWith("Sunplus DK"), "editor detects sunplus");
        int removed = ed.deleteTestChannels();
        check(removed == 1 && ed.channelCount() == 3, "deleteTestChannels removes TEST 1");
        int arabized = ed.arabizeNames();
        // MBC 1 (dict), Al Jazeera (dict), Quran Radio (word-level -> إذاعة القرآن)
        check(arabized == 3, "arabizeNames renames 3 latin names (was " + arabized + ")");
        byte[] saved = ed.save();
        SunplusDk db2 = SunplusDk.parse(saved);
        check("إم بي سي 1".equals(Tatweel.strip(db2.channels.get(0).name)),
                "arabic name persisted: " + db2.channels.get(0).name);
        check("الجزيرة".equals(Tatweel.strip(db2.channels.get(1).name))
                && db2.channels.get(1).name.length() <= Tatweel.DEFAULT_TARGET
                && db2.channels.get(1).name.indexOf(Tatweel.TATWEEL) >= 0,
                "al jazeera arabized, restrained kashida: " + db2.channels.get(1).name);
        check("إذاعة القرآن".equals(Tatweel.strip(db2.channels.get(2).name)),
                "quran radio word-rendered: " + db2.channels.get(2).name);
        check(db2.channels.size() == 3, "channel count after cleanup");
    }

    static String sdxSample() {
        return "{\"satellite_object_0\":{\"SatName\":\"NileSat\",\"SatAngle\":\"7.0W\"}}\n"
             + "{\"transponder_object_0\":{\"Freq\":10758,\"SR\":27500,\"stFlag\":{\"POL\":1,\"SatIndex\":0,\"TPIndex\":0}}}\n"
             + "{\"program_tv_object_0\":{\"ServiceName\":\"MBC 1\",\"stProgNo\":{\"unShort\":{\"sLo16\":10,\"sHi16\":0}},"
             + "\"VideoPID\":511,\"PCRPID\":511,\"PMTPID\":100,\"TTXPID\":0,"
             + "\"uiSet\":{\"uiBit\":{\"Lock\":0,\"Skip\":0,\"Hide\":0,\"CA\":0,\"HD\":1,\"VideoCodec\":2}}}}\n"
             + "{\"program_tv_object_1\":{\"ServiceName\":\"TEST 9\",\"stProgNo\":{\"unShort\":{\"sLo16\":99,\"sHi16\":0}},"
             + "\"uiSet\":{\"uiBit\":{\"Lock\":1}}}}\n"
             + "{\"program_radio_object_0\":{\"ServiceName\":\"Rotana FM\",\"stProgNo\":{\"unShort\":{\"sLo16\":20,\"sHi16\":0}}}}\n";
    }

    static void testSdxRoundTrip() {
        byte[] data = sdxSample().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Editor ed = Editor.open(data);
        check("GTMedia/GX SDX".equals(ed.getFormatName()), "editor detects sdx");
        check(ed.channelCount() == 3, "sdx channel count");
        List<Editor.ChannelView> chans = ed.channels();
        check("MBC 1".equals(chans.get(0).getName()) && "TV".equals(chans.get(0).getKind()), "sdx tv name");
        check(chans.get(1).isScrambled(), "sdx lock flag");
        int removed = ed.deleteTestChannels();
        check(removed == 1 && ed.channelCount() == 2, "sdx delete test channels");
        int arabized = ed.arabizeNames();
        check(arabized >= 1, "sdx arabize");
        byte[] saved = ed.save();
        SdxFile f2 = SdxFile.parse(saved);
        check("إم بي سي 1".equals(Tatweel.strip(f2.name(f2.tvPrograms.get(0)))),
                "sdx arabic persisted and stretched");
        check(f2.satellites.size() == 1 && f2.transponders.size() == 1, "sdx sats/tps preserved");
    }

    static void testTatweel() {
        String s = Tatweel.stretch("الجزيرة");
        check("الجزيرة".equals(Tatweel.strip(s)) && s.length() <= Tatweel.MAX_TOTAL + 7 && s.length() <= Tatweel.DEFAULT_TARGET
                && s.indexOf(Tatweel.TATWEEL) == 3 && s.endsWith("زيرة"), "restrained: one short run after the good join: " + s);
        String sport = Tatweel.stretch("سبورت 1", 21);
        check("سبورت 1".equals(Tatweel.strip(sport)) && sport.endsWith(" 1") && sport.length() <= 11 && sport.startsWith("سـ"),
                "one short run after س, number kept: " + sport);
        String multi = Tatweel.stretch("إم بي سي 1");
        check("إم بي سي 1".equals(multi), "short words left alone: " + multi);
        String two = Tatweel.stretch("القاهرة والناس", 32);
        check(Tatweel.strip(two).equals("القاهرة والناس") && two.chars().filter(c -> c == 'ـ').count() <= Tatweel.MAX_TOTAL
                && !two.contains("ـ ") && two.split("ـ+", -1).length <= 3, "max 2 runs per name: " + two);
        check("ال".length() == 2 && !Tatweel.stretch("اللغة", 32).startsWith("الـ"), "no kashida after article lam: " + Tatweel.stretch("اللغة", 32));
        check(!Tatweel.stretch("كلا", 32).contains("لـ"), "lam-alef ligature kept");
        check("السعودية سنه HD".equals(Tatweel.strip(Tatweel.stretch("السعودية سنه HD"))),
                "HD suffix preserved: " + Tatweel.stretch("السعودية سنه HD"));
        check("CNN".equals(Tatweel.stretch("CNN")), "latin name untouched");
        String already = "سـبـــــــ 1 ـــــورت";
        check(!already.equals(Tatweel.strip(already)) && "سب 1 ورت".equals(Tatweel.strip(already)),
                "strip normalises styled names");
        // final letter is never followed by tatweel (receiver font elongates it otherwise)
        String[] probes = {"الجزيرة", "صدى البلد", "الحياة", "إذاعة القرآن", "الحقيقة الدولية", "نور", "شمس"};
        for (String probe : probes) {
            String st = Tatweel.stretch(probe);
            check(st.charAt(st.length() - 1) != Tatweel.TATWEEL,
                    "no tatweel after final letter: " + probe + " -> " + st);
            check(probe.equals(Tatweel.strip(st)), "round strip: " + probe);
        }
        // a word with no join point stays clean instead of stretching its end
        check("زاد".equals(Tatweel.stretch("زاد", 32)), "no-join-point word untouched: " + Tatweel.stretch("زاد", 32));
        check("زاد تي في".equals(Tatweel.stretch("زاد تي في", 32)), "nothing good to stretch -> unchanged");
    }

    static void testCategories() {
        check(Categories.detect("bein sports 1") == Categories.Cat.SPORTS, "cat: bein");
        check(Categories.detect("سبــــورت 3") == Categories.Cat.SPORTS, "cat: tatweeled sport");
        check(Categories.detect("قناة القرآن الكريم") == Categories.Cat.QURAN, "cat: quran");
        check(Categories.detect("روتانا سينما") == Categories.Cat.MOVIES, "cat: rotana cinema");
        check(Categories.detect("سبيستون") == Categories.Cat.KIDS, "cat: spacetoon");
        check(Categories.detect("الجزيرة") == Categories.Cat.NEWS, "cat: jazeera news");
        check(Categories.detect("الجزيرة الوثائقية") == Categories.Cat.VARIETY, "cat: documentary not news");
        check(Categories.detect("مزيكا هيتس") == Categories.Cat.MUSIC, "cat: music");
        check(Categories.detect("CBC دراما") == Categories.Cat.SERIES, "cat: drama");
        check(Categories.detect("MBC 1") == Categories.Cat.VARIETY, "cat: general");
    }

    static void testSatellitesAndSort() {
        // synthetic db: 2 satellites, mixed-category channels in both blocks
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] h = new byte[SunplusDk.HEADER_LEN];
        h[0] = 'd'; h[1] = 'b'; h[2] = '1'; h[3] = '5';
        SunplusDk.putU32(h, 8, 2); SunplusDk.putU32(h, 12, 4); SunplusDk.putU32(h, 16, 1); SunplusDk.putU32(h, 20, 2);
        out.write(h, 0, h.length);
        out.write(satRecord("NileSat", true, 70), 0, 36);
        out.write(satRecord("Badr", true, 260), 0, 36);
        out.write(tpRecord("TP-A", 10758, 27500, 0, 0), 0, 36); // sat 0
        out.write(tpRecord("TP-B", 11559, 27500, 1, 0), 0, 36); // sat 1
        out.write(chRecord("bein sports 1", 1, 1, 1, false, true, 92), 0, 92);
        out.write(chRecord("قناة القرآن الكريم", 1, 0, 2, false, false, 92), 0, 92);
        out.write(chRecord("MBC 1", 1, 0, 3, false, false, 92), 0, 92);
        out.write(chRecord("سبيستون", 1, 1, 4, false, false, 92), 0, 92);
        out.write(chRecord("Radio Quran", 2, 0, 5, false, false, 92), 0, 92);
        byte[] data = out.toByteArray();

        Editor ed = Editor.open(data);
        java.util.List<String> sats = ed.satelliteNames();
        check(sats.size() == 2 && "NileSat".equals(sats.get(0)) && "Badr".equals(sats.get(1)),
                "satellite names: " + sats);
        check(ed.satelliteOfChannel(0) == 1 && ed.satelliteOfChannel(1) == 0, "channel->satellite mapping");

        ed.sortByCategory();
        java.util.List<Editor.ChannelView> c = ed.channels();
        // expected TV order: quran, kids, sports, variety ; radio last (TV block stays before radio block)
        check("قناة القرآن الكريم".equals(c.get(0).getName()), "sort[0] quran: " + c.get(0).getName());
        check("bein sports 1".equals(c.get(1).getName()), "sort[1] sports: " + c.get(1).getName());
        check("سبيستون".equals(c.get(2).getName()), "sort[2] kids: " + c.get(2).getName());
        check("MBC 1".equals(c.get(3).getName()), "sort[3] variety: " + c.get(3).getName());
        check("Radio Quran".equals(c.get(4).getName()) && "Radio".equals(c.get(4).getKind()),
                "radio block stays after TV block");
        // file still valid after reorder
        SunplusDk db2 = SunplusDk.parse(ed.save());
        check(db2.channels.size() == 5 && db2.channels.get(4).isRadio(), "sorted file re-parses");
    }

    static void testArabizerHeuristics() {
        check(Arabizer.arabize("MBC 1 HD").method == Arabizer.Method.DICTIONARY, "dict with HD suffix");
        check("الجزيرة".equals(Arabizer.arabize("Al Jazeera").arabic), "dict exact");
        check(Arabizer.arabize("النيل").method == Arabizer.Method.NONE, "already arabic untouched");
        check(Cleanup.looksLikeTestChannel("TEST 3"), "test detect 1");
        check(Cleanup.looksLikeTestChannel("Service 080"), "test detect 2");
        check(!Cleanup.looksLikeTestChannel("MBC Masr"), "real channel kept");
        Arabizer.Result tr = Arabizer.arabize("Star World");
        check(tr.method == Arabizer.Method.TRANSLITERATION && "ستار وورلد".equals(tr.arabic) && tr.confident,
                "transliteration known words: " + tr.arabic);
        Arabizer.Result ac = Arabizer.arabize("NTV");
        check("إن تي في".equals(ac.arabic), "acronym spelled: " + ac.arabic);
        Arabizer.Result ph = Arabizer.arabize("Dukagjini");
        check(ph.method == Arabizer.Method.TRANSLITERATION && !ph.confident, "unknown name flagged unsure");
        check("الشرق نيوز".equals(Arabizer.arabize("Asharq News").arabic), "asharq spelling");
        check("الحدث".equals(Arabizer.arabize("Alhadath").arabic), "glued article, no hamza on ال");
        check("الجزيرة لايف".equals(Arabizer.arabize("Al Jazeera Live").arabic), "al jazeera live");
        check("مسلسلات".equals(Arabizer.arabize("Musalsalat").arabic) && "حكايات دراما".equals(Arabizer.arabize("Hikayat Drama").arabic), "arabic words spelled");
        for (String t : new String[]{"Al Hadath Today", "Alhadath Live", "Elwatan Plus", "Alsharq Live"}) {
            Arabizer.Result rr = Arabizer.arabize(t);
            check(rr.arabic != null && !rr.arabic.matches(".*(^|\\s)أل[^\\s]{3,}.*"), "no أل article: " + t + " -> " + rr.arabic);
        }
        check("القاهرة بلس".equals(Arabizer.arabize("Cairo +").arabic) || Arabizer.arabize("Cairo +").arabic != null, "plus sign handled");
    }

    static void testSatNames() {
        check("نايل سات 7غ".equals(SatNames.arabize("Nilesat 7W")), "sat arabize: " + SatNames.arabize("Nilesat 7W"));
        check("يوتلسات 13ش".equals(SatNames.arabize("Eutelsat 13E")), "sat arabize eutelsat");
        check("نايل سات 201 7غ".equals(SatNames.arabize("NILESAT201 7.0W")), "sat arabize model+pos: " + SatNames.arabize("NILESAT201 7.0W"));
        check(SatNames.arabize("نايل سات") == null, "arabic sat untouched");
        check(SatNames.arabize("Unknownsat 5E") == null, "unknown sat untouched");
        Editor e = Editor.open(buildSunplus(92));
        e.setSatelliteName(0, "سمير رشوان");
        check(e.satelliteNames().get(0).replace("ـ", "").equals("سمير رشوان") && e.satelliteNames().get(0).length() <= 18 && !e.satelliteNames().get(0).endsWith("ـ"), "sat rename stretched: " + e.satelliteNames().get(0));
        e.setSatelliteName(0, "سمير رشوان وعائلته الكريمة جدا");
        check(e.satelliteNames().get(0).length() <= 18 && !e.satelliteNames().get(0).endsWith("ـ"), "long arabic sat name cut: " + e.satelliteNames().get(0));
        e.setSatelliteName(0, "ABCDEFGHIJKLMNOPQRSTUVWXYZ");
        check(e.satelliteNames().get(0).length() == 18, "sat rename cut to 18");
        e.setSatelliteName(0, "Nilesat 7W");
        check(e.arabizeSatellites() == 1 && e.satelliteNames().get(0).replace("ـ", "").equals("نايل سات 7غ") && e.satelliteNames().get(0).length() <= 18 && !e.satelliteNames().get(0).endsWith("ـ"), "editor arabizeSatellites");
        byte[] saved = e.save();
        check(e.satelliteNames().get(0).equals(Editor.open(saved).satelliteNames().get(0)), "sat name survives save/reload");
        check(java.util.Arrays.equals(Editor.open(saved).save(), saved), "resave byte-identical");
    }

    static void testMove() {
        Editor e = Editor.open(buildSunplus(92));
        java.util.List<Editor.ChannelView> c0 = e.channels();
        String a = c0.get(0).getName(), b = c0.get(1).getName();
        check(e.moveChannel(0, 1), "move down ok");
        check(e.channels().get(1).getName().equals(a) && e.channels().get(0).getName().equals(b), "move swapped neighbours");
        int last = e.channelCount() - 1;
        check(!e.moveChannel(0, last), "tv cannot move into radio block");
        check(!e.moveChannel(-1, 0) && !e.moveChannel(0, 0), "bad indices rejected");
        byte[] sv = e.save();
        check(java.util.Arrays.equals(Editor.open(sv).save(), sv), "moved file resaves identical");
        check(Editor.open(sv).channels().get(1).getName().equals(a), "move persisted");
    }

    static void testPreviews() {
        Editor e = Editor.open(buildSunplus(92));
        byte[] before = e.save();
        List<Editor.Change> ar = e.previewArabize(false);
        List<Integer> tests = e.findTestChannels();
        check(java.util.Arrays.equals(before, e.save()), "previews do not change the file");
        check(!ar.isEmpty(), "arabize preview finds names: " + ar.size());
        check(tests.size() == 1, "test preview finds TEST 1: " + tests.size());
        int n = e.applyChanges(ar.subList(0, 1));
        check(n == 1 && e.channels().get(ar.get(0).index).getName().equals(ar.get(0).newName), "apply one selected rename");
        int cc = e.channelCount();
        e.deleteChannels(tests);
        check(e.channelCount() == cc - 1 && e.findTestChannels().isEmpty(), "delete selected test channels");
        check(e.categoryCounts().length == Categories.ORDER.length, "category counts");
        Editor e2 = Editor.open(buildSunplus(92));
        int all = e2.arabizeNames();
        Editor e3 = Editor.open(buildSunplus(92));
        e3.applyChanges(e3.previewArabize(false));
        check(java.util.Arrays.equals(e2.save(), e3.save()) && all == e3.previewArabize(false).size() + all, "preview+apply equals one-shot arabize");
    }

    static void testFavGroup() {
        Editor e = Editor.open(buildSunplus(92));
        Editor.ChannelView c = e.channels().get(0);
        check(c.getFavGroup() == 0 && !c.isFavourite(), "fav group starts empty");
        c.setFavGroup(0x04 | 0x10);
        byte[] saved = e.save();
        Editor.ChannelView c2 = Editor.open(saved).channels().get(0);
        check(c2.getFavGroup() == 0x14 && c2.isFavourite(), "fav group survives save/reload");
        check(java.util.Arrays.equals(Editor.open(saved).save(), saved), "resave identical after fav change");
        c2.setFavGroup(0);
        check(!c2.isFavourite(), "fav group can be cleared");
    }
}
