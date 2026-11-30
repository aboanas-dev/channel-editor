package chanedit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Minimal dependency-free JSON parser/writer (objects, arrays, strings, numbers, bools, null). */
public final class Json {

    private Json() {}

    public static Object parse(String text) {
        return new Parser(text).parseValue();
    }

    /** Parse a stream of concatenated JSON objects, like GTMedia .sdx files. */
    public static List<Map<String, Object>> parseObjectStream(String text) {
        List<Map<String, Object>> out = new ArrayList<>();
        Parser p = new Parser(text);
        while (true) {
            p.ws();
            if (p.eof()) break;
            int mark = p.pos;
            try {
                Object o = p.parseValue();
                if (o instanceof Map) out.add(castMap(o));
            } catch (RuntimeException e) {
                int nxt = text.indexOf('{', mark + 1);
                if (nxt < 0) break;
                p.pos = nxt;
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Object o) { return (Map<String, Object>) o; }

    public static String write(Object v) {
        StringBuilder sb = new StringBuilder();
        writeValue(sb, v);
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void writeValue(StringBuilder sb, Object v) {
        if (v == null) { sb.append("null"); return; }
        if (v instanceof String) { quote(sb, (String) v); return; }
        if (v instanceof Number || v instanceof Boolean) { sb.append(v.toString()); return; }
        if (v instanceof Map) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<String, Object> e : ((Map<String, Object>) v).entrySet()) {
                if (!first) sb.append(',');
                first = false;
                quote(sb, e.getKey());
                sb.append(':');
                writeValue(sb, e.getValue());
            }
            sb.append('}');
            return;
        }
        if (v instanceof List) {
            sb.append('[');
            boolean first = true;
            for (Object o : (List<Object>) v) {
                if (!first) sb.append(',');
                first = false;
                writeValue(sb, o);
            }
            sb.append(']');
            return;
        }
        throw new IllegalArgumentException("cannot write JSON for " + v.getClass());
    }

    private static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
    }

    private static final class Parser {
        final String s;
        int pos;
        Parser(String s) { this.s = s; }
        boolean eof() { return pos >= s.length(); }
        void ws() { while (!eof() && Character.isWhitespace(s.charAt(pos))) pos++; }

        Object parseValue() {
            ws();
            if (eof()) throw new IllegalArgumentException("eof");
            char c = s.charAt(pos);
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (c == 't') { expect("true"); return Boolean.TRUE; }
            if (c == 'f') { expect("false"); return Boolean.FALSE; }
            if (c == 'n') { expect("null"); return null; }
            return parseNumber();
        }

        private void expect(String lit) {
            if (!s.startsWith(lit, pos)) throw new IllegalArgumentException("expected " + lit);
            pos += lit.length();
        }

        private Map<String, Object> parseObject() {
            Map<String, Object> m = new LinkedHashMap<>();
            pos++; // {
            ws();
            if (!eof() && s.charAt(pos) == '}') { pos++; return m; }
            while (true) {
                ws();
                String key = parseString();
                ws();
                if (s.charAt(pos) != ':') throw new IllegalArgumentException("expected :");
                pos++;
                m.put(key, parseValue());
                ws();
                char c = s.charAt(pos);
                if (c == ',') { pos++; continue; }
                if (c == '}') { pos++; return m; }
                throw new IllegalArgumentException("expected , or }");
            }
        }

        private List<Object> parseArray() {
            List<Object> l = new ArrayList<>();
            pos++; // [
            ws();
            if (!eof() && s.charAt(pos) == ']') { pos++; return l; }
            while (true) {
                l.add(parseValue());
                ws();
                char c = s.charAt(pos);
                if (c == ',') { pos++; continue; }
                if (c == ']') { pos++; return l; }
                throw new IllegalArgumentException("expected , or ]");
            }
        }

        private String parseString() {
            if (s.charAt(pos) != '"') throw new IllegalArgumentException("expected string");
            pos++;
            StringBuilder sb = new StringBuilder();
            while (true) {
                char c = s.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    char e = s.charAt(pos++);
                    switch (e) {
                        case 'n': sb.append('\n'); break;
                        case 't': sb.append('\t'); break;
                        case 'r': sb.append('\r'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case '/': sb.append('/'); break;
                        case '\\': sb.append('\\'); break;
                        case '"': sb.append('"'); break;
                        case 'u':
                            sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                            pos += 4;
                            break;
                        default: throw new IllegalArgumentException("bad escape " + e);
                    }
                } else {
                    sb.append(c);
                }
            }
        }

        private Number parseNumber() {
            int start = pos;
            while (!eof() && "-+0123456789.eE".indexOf(s.charAt(pos)) >= 0) pos++;
            String n = s.substring(start, pos);
            if (n.isEmpty()) throw new IllegalArgumentException("bad number");
            if (n.contains(".") || n.contains("e") || n.contains("E")) return Double.parseDouble(n);
            try { return Integer.parseInt(n); } catch (NumberFormatException e) { return Long.parseLong(n); }
        }
    }

    // ---- typed getters used by format code ----
    @SuppressWarnings("unchecked")
    public static Map<String, Object> obj(Map<String, Object> m, String key) {
        Object o = m.get(key);
        return (o instanceof Map) ? (Map<String, Object>) o : null;
    }
    public static String str(Map<String, Object> m, String key, String def) {
        Object o = m.get(key);
        return o != null ? String.valueOf(o) : def;
    }
    public static int num(Map<String, Object> m, String key, int def) {
        Object o = m.get(key);
        if (o instanceof Number) return ((Number) o).intValue();
        if (o != null) {
            try { return (int) Double.parseDouble(String.valueOf(o)); } catch (NumberFormatException ignored) {}
        }
        return def;
    }
}
