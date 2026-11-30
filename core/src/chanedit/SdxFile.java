package chanedit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GTMedia / GX-family .sdx channel file: a UTF-8 stream of concatenated JSON objects:
 *   {"satellite_object_0": {...}}
 *   {"transponder_object_0": {...}}
 *   {"program_tv_object_0": {...}}
 *   {"program_radio_object_0": {...}}
 *
 * Transponder: Freq, SR, stFlag{POL 0=H 1=V 2=L 3=R, SatIndex, TPIndex}.
 * Program: ServiceName, stProgNo.unShort{sLo16 = service id, sHi16 = TPIndex},
 *          VideoPID/PCRPID/PMTPID/TTXPID, uiSet.uiBit{Lock,Skip,Hide,CA,HD,VideoCodec}.
 */
public final class SdxFile {

    public final List<Map<String, Object>> satellites = new ArrayList<>();   // raw satellite objects
    public final List<Map<String, Object>> transponders = new ArrayList<>(); // raw transponder objects
    public final List<Map<String, Object>> tvPrograms = new ArrayList<>();
    public final List<Map<String, Object>> radioPrograms = new ArrayList<>();
    public final List<Map<String, Object>> other = new ArrayList<>();        // favourites etc, preserved verbatim

    public static boolean looksLike(byte[] data) {
        String head = new String(data, 0, Math.min(data.length, 4096), java.nio.charset.StandardCharsets.UTF_8);
        return head.contains("satellite_object_") || head.contains("transponder_object_")
                || head.contains("program_tv_object_") || head.contains("program_radio_object_");
    }

    public static SdxFile parse(byte[] data) {
        String text = new String(data, java.nio.charset.StandardCharsets.UTF_8);
        SdxFile f = new SdxFile();
        for (Map<String, Object> o : Json.parseObjectStream(text)) {
            for (Map.Entry<String, Object> e : o.entrySet()) {
                String k = e.getKey();
                Object v = e.getValue();
                if (!(v instanceof Map)) continue;
                @SuppressWarnings("unchecked")
                Map<String, Object> val = (Map<String, Object>) v;
                if (k.startsWith("satellite_object_")) f.satellites.add(val);
                else if (k.startsWith("transponder_object_")) f.transponders.add(val);
                else if (k.startsWith("program_tv_object_")) f.tvPrograms.add(val);
                else if (k.startsWith("program_radio_object_")) f.radioPrograms.add(val);
                else f.other.add(o);
            }
        }
        return f;
    }

    public String name(Map<String, Object> program) {
        return Json.str(program, "ServiceName", "").trim();
    }

    public void setName(Map<String, Object> program, String name) {
        program.put("ServiceName", name);
    }

    public boolean isLocked(Map<String, Object> program) {
        Map<String, Object> bits = Json.obj(Json.obj(program, "uiSet"), "uiBit");
        return bits != null && Json.num(bits, "Lock", 0) != 0;
    }

    public byte[] write() {
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Map<String, Object> s : satellites)   sb.append(obj("satellite_object_", i++, s));
        i = 0;
        for (Map<String, Object> t : transponders) sb.append(obj("transponder_object_", i++, t));
        i = 0;
        for (Map<String, Object> p : tvPrograms)   sb.append(obj("program_tv_object_", i++, p));
        i = 0;
        for (Map<String, Object> p : radioPrograms) sb.append(obj("program_radio_object_", i++, p));
        for (Map<String, Object> o : other)        sb.append(Json.write(o)).append('\n');
        return sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private static String obj(String prefix, int i, Map<String, Object> val) {
        Map<String, Object> wrap = new LinkedHashMap<>();
        wrap.put(prefix + i, val);
        return Json.write(wrap) + "\n";
    }
}
