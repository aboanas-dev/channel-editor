package chanedit;

import java.nio.charset.StandardCharsets;

/** Name field stored as 0x02 marker + UTF-8 bytes, zero padded (seen in LED-receiver db15 files). */
final class Utf8Name {
    private Utf8Name() {}

    static boolean valid(byte[] d, int off, int len) {
        int end = off + len;
        while (end > off && d[end - 1] == 0) end--;
        // a field cut in the middle of a character is tolerated: drop the dangling lead bytes
        int i = off;
        while (i < end) {
            int c = d[i] & 0xFF;
            int n = c < 0x80 ? 1 : (c >> 5) == 6 ? 2 : (c >> 4) == 14 ? 3 : (c >> 3) == 30 ? 4 : 0;
            if (n == 0) return false;
            if (i + n > end) return true;
            for (int k = 1; k < n; k++) if ((d[i + k] & 0xC0) != 0x80) return false;
            i += n;
        }
        return true;
    }

    static String decode(byte[] f) {
        int start = (f.length > 0 && f[0] == 2) ? 1 : 0;
        int end = f.length;
        for (int i = start; i < f.length; i++) if (f[i] == 0) { end = i; break; }
        // trim a dangling partial character at the end
        while (end > start && !valid(f, start, end - start)) end--;
        String r = new String(f, start, end - start, StandardCharsets.UTF_8);
        while (r.endsWith("\uFFFD")) r = r.substring(0, r.length() - 1);
        return r;
    }

    static byte[] encode(String s, int len) {
        byte[] out = new byte[len];
        out[0] = 2;
        int pos = 1;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            byte[] b = new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8);
            if (pos + b.length > len) break;
            System.arraycopy(b, 0, out, pos, b.length);
            pos += b.length;
            i += Character.charCount(cp);
        }
        return out;
    }
}
