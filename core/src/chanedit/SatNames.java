package chanedit;

import java.util.*;

/** Arabic names for well-known satellites. Keeps orbital position (7W -> 7غ, 13E -> 13ش). */
public final class SatNames {
    private SatNames() {}
    private static final String[][] T = {
        {"nilesat", "نايل سات"}, {"nile sat", "نايل سات"}, {"eutelsat", "يوتلسات"}, {"eutel", "يوتلسات"},
        {"hotbird", "هوت بيرد"}, {"hot bird", "هوت بيرد"}, {"eurobird", "يوروبيرد"}, {"euro bird", "يوروبيرد"},
        {"atlantic bird", "أتلانتيك بيرد"}, {"astra", "استرا"}, {"badr", "بدر"}, {"arabsat", "عرب سات"},
        {"arab sat", "عرب سات"}, {"turksat", "تركسات"}, {"turk sat", "تركسات"}, {"hellas sat", "هيلاس سات"},
        {"hellassat", "هيلاس سات"}, {"yamal", "يامال"}, {"intelsat", "انتلسات"}, {"express am", "اكسبريس ايه ام"},
        {"express", "اكسبريس"}, {"amos", "اموس"}, {"thor", "ثور"}, {"hispasat", "هيسباسات"},
        {"thaicom", "تايكوم"}, {"telekom", "تليكوم"}, {"asiasat", "آسيا سات"}, {"asia sat", "آسيا سات"},
        {"gsat", "جي سات"}, {"g sat", "جي سات"}, {"yahsat", "ياه سات"}, {"yah sat", "ياه سات"},
        {"nss", "ان اس اس"}, {"paksat", "باك سات"}, {"azerspace", "ازرسبيس"}, {"sirius", "سيريوس"},
        {"measat", "ميا سات"}, {"insat", "انسات"}, {"abs", "ايه بي اس"}, {"apstar", "ابستار"},
        {"optus", "اوبتس"}, {"türksat", "تركسات"}, {"hellas", "هيلاس سات"}, {"es hail", "سهيل سات"},
        {"eshail", "سهيل سات"}, {"es'hail", "سهيل سات"}, {"galaxy", "جالاكسي"}, {"telstar", "تلستار"},
        {"ses", "اس اي اس"}, {"sesat", "سيسات"}, {"koreasat", "كوريا سات"}, {"intelsat", "انتلسات"},
        {"dth", "دي تي اتش"}, {"ses", "اس اي اس"}, {"turkmen", "تركمانى"}, {"belintersat", "بيلانتر سات"},
        {"rascom", "راسكوم"}, {"eutelsat w", "يوتلسات دبليو"},
    };

    /** Returns the Arabic name, or null when the name is already Arabic/empty or has no known satellite word. */
    public static String arabize(String name) {
        if (name == null) return null;
        String t = name.trim();
        if (t.isEmpty() || Tatweel.hasArabic(t)) return null;
        String low = t.toLowerCase(Locale.ROOT).replace('_', ' ').replace('-', ' ');
        low = low.replaceAll("(?<=[a-z])(?=\\d)", " ").replaceAll("(?<=\\d)(?=[a-z])", " ").replaceAll("\\s+", " ");
        // longest table key first, at the start of the name
        String best = null, bestAr = null;
        for (String[] e : T) {
            if (low.startsWith(e[0]) && (best == null || e[0].length() > best.length())) { best = e[0]; bestAr = e[1]; }
        }
        if (best == null) return null;
        String rest = low.substring(best.length()).trim();
        StringBuilder sb = new StringBuilder(bestAr);
        // rest: model digits ("201"), position like "7 w", "13.0 e", "26e"
        String model = null, pos = null, dir = null;
        java.util.regex.Matcher m = java.util.regex.Pattern
            .compile("(?:^|\\s)(\\d{1,3})(?:\\.\\d)?\\s*\u00b0?\\s*([ew])$").matcher(rest);
        if (m.find()) {
            pos = m.group(1); dir = m.group(2);
            model = rest.substring(0, m.start()).trim();
        } else {
            model = rest;
        }
        if (!model.matches("(\\d{1,3} ?[a-z]?)?")) return null;
        model = model.replace(" ", "").toUpperCase(Locale.ROOT);
        if (model != null && !model.isEmpty()) sb.append(' ').append(model);
        if (pos != null) sb.append(' ').append(pos).append("w".equals(dir) ? "غ" : "ش");
        String out = sb.toString();
        if (out.length() > Editor.SAT_NAME_MAX && model != null && pos != null) {
            out = bestAr + (pos != null ? " " + pos + ("w".equals(dir) ? "غ" : "ش") : "");
        }
        return out.length() > Editor.SAT_NAME_MAX ? null : out;
    }
}
