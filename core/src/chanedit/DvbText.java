package chanedit;

import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;

/**
 * DVB SI text (ETSI EN 300 468, Annex A) encode/decode for receiver channel names.
 * A first byte below 0x20 selects the character table (0x02 = ISO 8859-6 Arabic).
 * Without a selector the text is Latin (ISO 6937 approximated by ISO-8859-1 here,
 * which matches what the Sunplus DK editors do in practice).
 */
public final class DvbText {
    private static final Charset LATIN1   = Charset.forName("ISO-8859-1");
    private static final Charset CYRILLIC = Charset.forName("ISO-8859-5");
    private static final Charset ARABIC   = Charset.forName("ISO-8859-6");
    private static final Charset GREEK    = Charset.forName("ISO-8859-7");
    private static final Charset HEBREW   = Charset.forName("ISO-8859-8");
    private static final Charset UTF16BE  = Charset.forName("UTF-16BE");
    private static final Charset UTF8     = Charset.forName("UTF-8");

    private DvbText() {}

    /** Decode a zero-padded fixed-size field. */
    public static String decode(byte[] field) {
        int len = field.length;
        while (len > 0 && field[len - 1] == 0) len--;
        if (len == 0) return "";
        int off = 0;
        Charset cs = LATIN1;
        int b0 = field[0] & 0xFF;
        if (b0 < 0x20) {
            switch (b0) {
                case 0x01: cs = CYRILLIC; off = 1; break;
                case 0x02: cs = ARABIC;   off = 1; break;
                case 0x03: cs = GREEK;    off = 1; break;
                case 0x04: cs = HEBREW;   off = 1; break;
                case 0x05: cs = Charset.forName("ISO-8859-9");  off = 1; break;
                case 0x10: off = 3; break; // ISO 8859 two-byte selector; keep Latin-1
                case 0x11: cs = UTF16BE;  off = 1; break;
                case 0x15: cs = UTF8;     off = 1; break;
                default:   off = 1; break; // unknown control byte: skip it
            }
            if (off >= len) return "";
        }
        return new String(field, off, len - off, cs);
    }

    /**
     * Encode a name into a zero-padded field of fieldLen bytes.
     * Picks the Arabic table (0x02 + ISO-8859-6) when the name needs it,
     * UTF-8 (0x15) as a last resort. Always leaves at least one terminating zero.
     */
    public static byte[] encode(String name, int fieldLen) {
        if (name == null) name = "";
        byte[] out = new byte[fieldLen];
        byte[] body;
        int prefixLen = 0;
        if (canEncode(name, LATIN1)) {
            body = name.getBytes(LATIN1);
        } else if (canEncode(name, ARABIC)) {
            body = name.getBytes(ARABIC);
            prefixLen = 1;
            out[0] = 0x02;
        } else {
            body = name.getBytes(UTF8);
            prefixLen = 1;
            out[0] = 0x15;
        }
        int cap = fieldLen - 1 - prefixLen;
        int n = Math.min(body.length, cap);
        // never split a UTF-8 multi-byte character at the cut point
        while (n > 0 && prefixLen == 1 && out[0] == 0x15 && (body[n - 1] & 0xC0) == 0x80) n--;
        System.arraycopy(body, 0, out, prefixLen, n);
        return out;
    }

    private static boolean canEncode(String s, Charset cs) {
        CharsetEncoder enc = cs.newEncoder();
        return enc.canEncode(s);
    }
}
