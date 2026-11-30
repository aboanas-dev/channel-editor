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

        Channel(byte[] raw) { this.raw = raw; parse(); }

        void parse() {
            flags = raw[0] & 0xFF;
            kind = raw[1] & 0xFF;
            byte[] f = new byte[42];
            System.arraycopy(raw, 2, f, 0, 42);
            name = DvbText.decode(f);
            transponderIndex = getU16(raw, 44);
            serviceId = getU16(raw, 46);
            tsId = getU16(raw, 48);
            onId = getU16(raw, 50);
            favGroup = raw[52] & 0xFF;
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
            byte[] enc = DvbText.encode(newName, 42);
            System.arraycopy(enc, 0, raw, 2, 42);
            name = DvbText.decode(enc);
        }

        public void setFavGroup(int group) {
            raw[52] = (byte) group;
            favGroup = group & 0xFF;
        }
    }

    public int unknownHeaderWord;
    public int recordSize; // 92 / 96 / 100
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

        int off = HEADER_LEN;
        for (int i = 0; i < satCount; i++) {
            byte[] r = new byte[SAT_LEN];
            System.arraycopy(data, off, r, 0, SAT_LEN);
            db.satellites.add(new Satellite(r));
            off += SAT_LEN;
        }
        for (int i = 0; i < tpCount; i++) {
            byte[] r = new byte[TP_LEN];
            System.arraycopy(data, off, r, 0, TP_LEN);
            db.transponders.add(new Transponder(r));
            off += TP_LEN;
        }
        int channelCount = tvCount + radioCount;
        int remaining = data.length - off;
        if (channelCount > 0) {
            int rec = remaining / channelCount;
            if (rec != 92 && rec != 96 && rec != 100)
                throw new IllegalArgumentException("unrecognised channel record size: " + rec);
            db.recordSize = rec;
        } else {
            db.recordSize = 92;
        }
        for (int i = 0; i < channelCount; i++) {
            byte[] r = new byte[db.recordSize];
            System.arraycopy(data, off, r, 0, db.recordSize);
            Channel ch = new Channel(r);
            if (ch.kind != 0) db.channels.add(ch); // kind 0 = unused slot
            off += db.recordSize;
        }
        return db;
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
        return out.toByteArray();
    }

    public String typeName() {
        switch (recordSize) {
            case 92: return "Normal DK-OTP";
            case 96: return "Multistream V1";
            case 100: return "Multistream V2";
            default: return "Unknown";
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
