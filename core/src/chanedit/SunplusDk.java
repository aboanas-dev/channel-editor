package chanedit;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Sunplus DK channel database (`db15` magic, files like english_db.bin / arabic_db.bin).
 * Fixed-size records, little-endian, no checksum.
 *
 * Layout (per reverse-engineered spec, verified byte-for-byte against the
 * reference implementation's documentation):
 *   header 24 bytes: magic "db15", u32 unknown, u32 tpCount, u32 tvCount, u32 radioCount, u32 satCount
 *   satellites   satCount * 36 bytes
 *   transponders tpCount  * 36 bytes
 *   TV channels  tvCount  * recSize
 *   radio        radioCount * recSize
 * recSize: 92 (normal DK-OTP), 96 (multistream V1) or 100 (multistream V2).
 *
 * Every record keeps its original bytes; edits patch known fields in place so an
 * untouched record is written back byte for byte.
 */
public final class SunplusDk {

    public static final int HEADER_LEN = 24;
    public static final int SAT_LEN = 36;
    public static final int TP_LEN = 36;

    /** Byte layout of one db15 variant (different firmwares use different record sizes). */
    public static final class Layout {
        public int satLen = SAT_LEN, tpLen = TP_LEN, recLen = 92, trailer = 0;
        public int nameOff = 2, nameLen = 42, flagsOff = 0, kindOff = 1;
        public int favOff = 52;           // -1 when the favourite byte is not known for this variant
        public boolean utf8 = false;      // names stored as 0x02 + UTF-8 (seen in LED files)
        public boolean tail = true;       // fields from byte 44 (transponder index, SID, PIDs...) follow the standard layout
        public boolean standard() { return satLen == 36 && tpLen == 36 && trailer == 0 && kindOff == 1; }
        public String describe() { return "sat " + satLen + " / tp " + tpLen + " / rec " + recLen + (trailer > 0 ? " +" + trailer : ""); }
    }

    public static final class Satellite {
        public String name = "";
        public boolean west;
        public int band;            // low nibble of flags byte 0: 0xd = C, 0xe = Ku
        public int positionTenths;  // 70 = 7.0 degrees
        public int lnbLowMHz, lnbHighMHz;
        public final byte[] raw;
        Satellite(byte[] raw) { this.raw = raw; parse(); }
        /** Rewrites the 20-byte name field in the raw record (max 18 Arabic chars). */
        public void setName(String n) {
            byte[] enc = DvbText.encode(n, 20);
            System.arraycopy(enc, 0, raw, 4, 20);
            name = DvbText.decode(enc);
        }
        void parse() {
            int flags = raw[0] & 0xFF;
            west = (flags & 0x10) != 0;
            band = flags & 0x0F;
            byte[] f = new byte[20];
            System.arraycopy(raw, 4, f, 0, 20);
            name = DvbText.decode(f);
            positionTenths = getU32(raw, 24);
            lnbLowMHz = getU16(raw, 28);
            lnbHighMHz = getU16(raw, 30);
        }
    }

    public static final class Transponder {
        public String name = "";
        public int freqMHz, symbolRateKSps;
        public int satelliteIndex;
        public int tpId;
        public int polarization; // 0 vertical, 1 horizontal
        public final byte[] raw;
        Transponder(byte[] raw) { this.raw = raw; parse(); }
        void parse() {
            if (raw.length < 36) return;   // other firmware layouts: transponder fields not decoded
            byte[] f = new byte[16];
            System.arraycopy(raw, 0, f, 0, 16);
            name = DvbText.decode(f);
            freqMHz = getU16(raw, 16);
            symbolRateKSps = getU16(raw, 18);
            satelliteIndex = getU16(raw, 20);
            tpId = getU16(raw, 22);
            polarization = raw[24] & 0xFF;
        }
    }

    public static final class Channel {
        public int flags;
        public int kind;             // 1 TV, 2 radio
        public String name = "";
        public int transponderIndex;
        public int serviceId, tsId, onId;
        public int favGroup;         // bitmask: 1 news, 2 science, 4 sports, 8 movies, 0x10 kids, 0x20 music, 0x40 fashion, 0x80 financial
        public boolean scrambled;    // bit 0x10 of byte 53
        public int definition;       // bit 0 set for H.264/HD
        public int videoPid, audioPidA, audioPidB, pcrPid, pmtPid; // 13-bit PIDs
        public final byte[] raw;
        final Layout lay;

        Channel(byte[] raw) { this(raw, new Layout()); }
        Channel(byte[] raw, Layout lay) { this.raw = raw; this.lay = lay; parse(); }

        void parse() {
            flags = raw[lay.flagsOff] & 0xFF;
            kind = raw[lay.kindOff] & 0xFF;
            byte[] f = new byte[lay.nameLen];
            System.arraycopy(raw, lay.nameOff, f, 0, lay.nameLen);
            name = lay.utf8 ? Utf8Name.decode(f) : DvbText.decode(f);
            if (!lay.tail) return;
            transponderIndex = getU16(raw, 44);
            serviceId = getU16(raw, 46);
            tsId = getU16(raw, 48);
            onId = getU16(raw, 50);
            favGroup = lay.favOff >= 0 ? raw[lay.favOff] & 0xFF : 0;
            scrambled = (raw[53] & 0x10) != 0;
            definition = getU16(raw, 54);
            videoPid  = getU16(raw, 56) & 0x1FFF;
            audioPidA = getU16(raw, 64) & 0x1FFF;
            audioPidB = getU16(raw, 72) & 0x1FFF;
            pcrPid    = getU16(raw, 80) & 0x1FFF;
            pmtPid    = getU16(raw, 82) & 0x1FFF;
        }

        public boolean isHd() { return (definition & 1) != 0; }
        public boolean isRadio() { return kind == 2; }

        public void setName(String newName) {
            byte[] enc = lay.utf8 ? Utf8Name.encode(newName, lay.nameLen) : DvbText.encode(newName, lay.nameLen);
            System.arraycopy(enc, 0, raw, lay.nameOff, lay.nameLen);
            name = lay.utf8 ? Utf8Name.decode(enc) : DvbText.decode(enc);
        }

        public void setFavGroup(int group) {
            if (lay.favOff < 0) return;
            raw[lay.favOff] = (byte) group;
            favGroup = group & 0xFF;
        }
    }

    public int unknownHeaderWord;
    public Layout layout = new Layout();
    public byte[] trailerBytes = new byte[0];
    public int recordSize; // 92 / 96 / 100 / 104 (any multiple of 4 up to 128; fields below byte 92 are the same)
    public final List<Satellite> satellites = new ArrayList<>();
    public final List<Transponder> transponders = new ArrayList<>();
    public final List<Channel> channels = new ArrayList<>(); // TV then radio, file order

    public static boolean looksLike(byte[] data) {
        return data.length >= HEADER_LEN
                && data[0] == 'd' && data[1] == 'b' && data[2] == '1' && data[3] == '5';
    }

    public static SunplusDk parse(byte[] data) {
        if (!looksLike(data)) throw new IllegalArgumentException("not a Sunplus DK database (missing db15 magic)");
        SunplusDk db = new SunplusDk();
        db.unknownHeaderWord = getU32(data, 4);
        int tpCount = getU32(data, 8);
        int tvCount = getU32(data, 12);
        int radioCount = getU32(data, 16);
        int satCount = getU32(data, 20);

        int channelCount = tvCount + radioCount;
        Layout lay = channelCount > 0 ? detectLayout(data, tpCount, tvCount, radioCount, satCount) : new Layout();
        if (lay == null) throw new IllegalArgumentException("unrecognised db15 layout: sizes do not add up for any known variant");
        db.layout = lay;
        if (lay.nameOff == 2 && lay.satLen == 32 && channelCount > 0) {
            int b0 = HEADER_LEN + lay.satLen * satCount + lay.tpLen * tpCount;
            int u = 0;
            for (int i = 0; i < Math.min(channelCount, 60); i++) {
                int o = b0 + i * lay.recLen + 2;
                if ((data[o] & 0xFF) == 2 && Utf8Name.valid(data, o + 1, lay.nameLen - 1) && (data[o + 1] & 0xFF) >= 0xD8 && (data[o + 1] & 0xFF) <= 0xDB) u++;
            }
            lay.utf8 = u >= 3;
        }
        db.recordSize = lay.recLen;
        int off = HEADER_LEN;
        for (int i = 0; i < satCount; i++) {
            byte[] r = new byte[lay.satLen];
            System.arraycopy(data, off, r, 0, lay.satLen);
            db.satellites.add(new Satellite(r));
            off += lay.satLen;
        }
        for (int i = 0; i < tpCount; i++) {
            byte[] r = new byte[lay.tpLen];
            System.arraycopy(data, off, r, 0, lay.tpLen);
            db.transponders.add(new Transponder(r));
            off += lay.tpLen;
        }
        for (int i = 0; i < channelCount; i++) {
            byte[] r = new byte[lay.recLen];
            System.arraycopy(data, off, r, 0, lay.recLen);
            Channel ch = new Channel(r, lay);
            if (ch.kind != 0) db.channels.add(ch); // kind 0 = unused slot
            off += lay.recLen;
        }
        db.trailerBytes = new byte[Math.max(0, data.length - off)];
        System.arraycopy(data, off, db.trailerBytes, 0, db.trailerBytes.length);
        return db;
    }

    /**
     * Finds the record sizes that make the file length add up exactly:
     * 24 + sat*S + tp*T + (tv+radio)*R + trailer. Standard sizes (36/36/92..128) are tried first.
     * Then the name/kind byte offsets are located from the TV (1) / radio (2) kind bytes.
     * Returns null when nothing fits.
     */
    static Layout detectLayout(byte[] d, int tp, int tv, int rd, int sat) {
        int n = tv + rd;
        long avail = (long) d.length - HEADER_LEN;
        int[] sats = {36, 32, 34}, tps = {36, 32, 20, 52};
        for (int S : sats) for (int T : tps) for (int trailer : new int[]{0, 4}) {
            long rem = avail - (long) S * sat - (long) T * tp - trailer;
            if (rem <= 0 || n == 0 || rem % n != 0) continue;
            long R = rem / n;
            if (R < 80 || R > 128) continue;
            Layout l = new Layout();
            l.satLen = S; l.tpLen = T; l.recLen = (int) R; l.trailer = trailer;
            int base = HEADER_LEN + S * sat + T * tp;
            int ko = findKindOffset(d, base, l.recLen, tv, rd);
            if (ko < 0) continue;
            l.kindOff = ko; l.flagsOff = ko - 1;
            if (ko == 1) { l.nameOff = 2; l.nameLen = 42; }
            else if (ko == 41) { l.nameOff = 0; l.nameLen = 40; }
            else if (ko == 45) { l.nameOff = 4; l.nameLen = 40; l.tail = false; l.favOff = -1; }
            else continue;
            return l;
        }
        return null;
    }

    /** Offset whose byte is 1 in every TV record and 2 in every radio record (only 1, 41, 45 are accepted). */
    private static int findKindOffset(byte[] d, int base, int R, int tv, int rd) {
        for (int o : new int[]{1, 41, 45}) {
            if (o >= R) continue;
            boolean ok = true;
            for (int i = 0; i < tv + rd && ok; i++) {
                int k = d[base + i * R + o] & 0xFF;
                if (i < tv ? k != 1 : k != 2) ok = false;
            }
            if (ok) return o;
        }
        return -1;
    }

    public byte[] write() {
        int tv = 0, radio = 0;
        for (Channel c : channels) { if (c.kind == 2) radio++; else tv++; }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] header = new byte[HEADER_LEN];
        header[0] = 'd'; header[1] = 'b'; header[2] = '1'; header[3] = '5';
        putU32(header, 4, unknownHeaderWord);
        putU32(header, 8, transponders.size());
        putU32(header, 12, tv);
        putU32(header, 16, radio);
        putU32(header, 20, satellites.size());
        out.write(header, 0, header.length);
        for (Satellite s : satellites) out.write(s.raw, 0, s.raw.length);
        for (Transponder t : transponders) out.write(t.raw, 0, t.raw.length);
        for (Channel c : channels) out.write(c.raw, 0, c.raw.length);
        out.write(trailerBytes, 0, trailerBytes.length);
        return out.toByteArray();
    }

    public String typeName() {
        switch (recordSize) {
            case 92: return "Normal DK-OTP";
            case 96: return "Multistream V1";
            case 100: return "Multistream V2";
            case 104: return "Extended (104-byte records)";
            default: return layout.standard() ? "Unknown" : "variant: " + layout.describe();
        }
    }

    // ---- little-endian helpers ----
    static int getU16(byte[] b, int o) { return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8); }
    static int getU32(byte[] b, int o) {
        return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8) | ((b[o + 2] & 0xFF) << 16) | ((b[o + 3] & 0xFF) << 24);
    }
    static void putU16(byte[] b, int o, int v) { b[o] = (byte) v; b[o + 1] = (byte) (v >> 8); }
    static void putU32(byte[] b, int o, int v) {
        b[o] = (byte) v; b[o + 1] = (byte) (v >> 8); b[o + 2] = (byte) (v >> 16); b[o + 3] = (byte) (v >> 24);
    }
}
