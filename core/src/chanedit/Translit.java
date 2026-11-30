package chanedit;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Phonetic Latin -> Arabic engine for names the dictionary does not know.
 * Order per token: tags (HD/SD kept) -> digits -> known foreign words (spelled
 * the way they are normally written in Arabic) -> letter-name acronyms (CNN ->
 * سي إن إن) -> rule-based phonetic reading. Only the first three kinds are
 * "confident"; the rule-based reading is a best guess and is flagged.
 */
final class Translit {
    static final class Out {
        final String arabic; final boolean confident;
        Out(String a, boolean c) { arabic = a; confident = c; }
    }

    private static final Map<String, String> EN = new HashMap<>();
    private static final Map<String, String> LETTER = new HashMap<>();
    private static void e(String k, String v) { EN.put(k, v); }

    static {
        String[] L = {"a","إي","b","بي","c","سي","d","دي","e","إي","f","إف","g","جي","h","إتش","i","آي","j","جي",
                "k","كي","l","إل","m","إم","n","إن","o","أو","p","بي","q","كيو","r","آر","s","إس","t","تي",
                "u","يو","v","في","w","دبليو","x","إكس","y","واي","z","زد"};
        for (int i = 0; i < L.length; i += 2) LETTER.put(L[i], L[i + 1]);
        LETTER.put("a", "إيه");
        String[] w = {
            "news","نيوز","sport","سبورت","sports","سبورت","movie","موفي","movies","موفيز","cinema","سينما","film","فيلم",
            "films","أفلام","kids","كيدز","kid","كيد","music","ميوزيك","drama","دراما","action","أكشن","comedy","كوميدي",
            "discovery","ديسكفري","history","هيستوري","world","وورلد","gold","جولد","plus","بلس","family","فاميلي",
            "life","لايف","live","لايف","classic","كلاسيك","classics","كلاسيك","hits","هيتس","pop","بوب","rock","روك",
            "radio","راديو","star","ستار","stars","ستارز","max","ماكس","mix","ميكس","mini","ميني","maxi","ماكسي",
            "cartoon","كرتون","network","نتورك","nick","نيك","nickelodeon","نيكلوديون","disney","ديزني","junior","جونيور",
            "animal","أنيمال","planet","بلانيت","nature","نيتشر","travel","ترافل","food","فود","fashion","فاشن",
            "style","ستايل","home","هوم","health","هيلث","games","جيمز","game","جيم","play","بلاي","fun","فان",
            "super","سوبر","mega","ميجا","ultra","ألترا","prime","برايم","premier","بريميير","premium","بريميوم",
            "extra","إكسترا","best","بيست","top","توب","hot","هوت","big","بيج","new","نيو","old","أولد","first","فيرست",
            "one","وان","two","تو","three","ثري","four","فور","five","فايف","zero","زيرو","red","ريد","blue","بلو",
            "green","جرين","black","بلاك","white","وايت","sky","سكاي","sun","صن","moon","مون","space","سبيس",
            "channel","","show","شو","talk","توك","tv","تي في","hd","","sd","","fm","إف إم","mtv","إم تي في",
            "national","ناشيونال","geographic","جيوجرافيك","geo","جيو","europe","يوروب","euro","يورو","eurosport","يوروسبورت",
            "foot","فوت","football","فوتبول","soccer","سوكر","basket","باسكت","basketball","باسكتبول","tennis","تنس",
            "golf","جولف","racing","ريسينج","motor","موتور","motors","موتورز","auto","أوتو","fight","فايت","box","بوكس",
            "wrestling","ريسلينج","wwe","دبليو دبليو إي","ufc","يو إف سي","nba","إن بي إيه","nfl","إن إف إل",
            "hbo","إتش بي أو","fox","فوكس","cnn","سي إن إن","bbc","بي بي سي","tlc","تي إل سي","amc","إيه إم سي",
            "mbc","إم بي سي","abc","إيه بي سي","nbc","إن بي سي","cbs","سي بي إس","espn","إي إس بي إن",
            "euronews","يورونيوز","bloomberg","بلومبرج","business","بيزنس","finance","فاينانس","money","موني",
            "tele","تيلي","telé","تيلي","television","تلفزيون","vision","فيجن","canal","كانال","plus","بلس",
            "arte","آرتي","france","فرانس","paris","باريس","london","لندن","german","جيرمان","english","إنجلش",
            "french","فرنش","spanish","سبانيش","turkish","تركيش","hindi","هندي","india","إنديا","pakistan","باكستان",
            "bollywood","بوليوود","zee","زي","sony","سوني","star","ستار","colors","كلرز","utv","يو تي في",
            "romance","رومانس","love","لوف","horror","هورور","thriller","ثريلر","crime","كرايم","mystery","ميستري",
            "series","سيريز","serial","سيريال","stories","ستوريز","story","ستوري","docu","دوكو","documentary","ديكومنتري",
            "docs","دوكس","education","إديوكيشن","edu","إيدو","learning","ليرنينج","school","سكول","baby","بيبي",
            "boomerang","بوميرانج","toon","تون","toons","تونز","tom","توم","jerry","جيري","spacetoon","سبيستون",
            "gulli","جولي","pixar","بيكسار","dream","دريم","dreams","دريمز","magic","ماجيك","power","باور","energy","إنرجي",
            "city","سيتي","capital","كابيتال","center","سنتر","centre","سنتر","media","ميديا","digital","ديجيتال",
            "online","أونلاين","direct","دايركت","info","إنفو","infos","إنفو","weather","ويذر","traffic","ترافيك",
            "shop","شوب","shopping","شوبينج","tele shopping","تيلي شوبينج","teleshopping","تيلي شوبينج","promo","",
            "test","تست","demo","ديمو","free","فري","open","أوبن","pay","باي","vip","في آي بي","box","بوكس",
            "club","كلوب","party","بارتي","dance","دانس","hip","هيب","hop","هوب","jazz","جاز","blues","بلوز","country","كانتري",
            "latino","لاتينو","latin","لاتين","salsa","سالسا","reggae","ريجي","metal","ميتال","dj","دي جي","hit","هيت",
            "gospel","جوسبل","christian","كريستيان","islamic","إسلامي","holy","هولي","bible","بايبل","jesus","جيزس","god","جود",
            "miracle","ميراكل","hope","هوب","faith","فيث","truth","ترو","light","لايت","peace","بيس","joy","جوي",
            "al","ال","ar","عربي","arabic","عربي","ara","عربي","eng","إنجليزي","fr","فرنسي"
        };
        for (int i = 0; i + 1 < w.length; i += 2) EN.put(w[i], w[i + 1]);
        EN.put("inews","آي نيوز");
        EN.put("osn","أو إس إن");
        EN.put("on","أون");
        EN.put("sat","سات");
        EN.put("hollywood","هوليوود");
        EN.put("mezze","مزة");
        EN.put("showcase","شوكيس");
        EN.put("premiere","بريميير");
        EN.put("iqiyi","آي كيوي");
        EN.put("up","أب");
        EN.put("and","أند");
        EN.put("friends","فريندز");
        EN.put("blippi","بليبي");
        EN.put("fatafeat","فتافيت");
        EN.put("nilesat","نايل سات");
        EN.put("rudaw","رووداو");
        EN.put("rush","راش");
        EN.put("gametoon","جيم تون");
        EN.put("eclutch","إي كلتش");
        EN.put("access","أكسس");
        EN.put("in","");
        EN.put("from","من");
        EN.put("of","أوف");
        EN.put("voice","فويس");
        EN.put("horror","هورور");
        EN.put("league","ليج");
        EN.put("champions","تشامبيونز");
        EN.put("calssic","كلاسيك");
        EN.put("clasic","كلاسيك");
        EN.put("september","سبتمبر");
        EN.put("alfa","ألفا");
        EN.put("ana","أنا");
        EN.put("chat","شات");
        EN.put("manu","مانو");
        EN.put("europe","أوروبا");
        EN.put("radio","إذاعة");
        EN.put("africa","أفريقيا");
        EN.put("e","إي");
        EN.put("voa","في أو إيه"); EN.put("egy","مصر"); EN.put("programme","برنامج"); EN.put("league","ليغ"); EN.put("culture","الثقافة");
        EN.put("w","و");
        EN.put("bil","بال");
        EN.put("be","ب");

        EN.put("tv", "تي في");
    }

    private static boolean isVowel(char c) { return "aeiouy".indexOf(c) >= 0; }

    /** @return null when nothing sensible can be produced. */
    static Out render(String lowerNorm, String original) {
        java.util.Set<String> caps = new java.util.HashSet<>();
        java.util.regex.Matcher cm = java.util.regex.Pattern.compile("(?<![A-Za-z])([A-Z]{2,4})(?![A-Za-z])").matcher(original == null ? "" : original);
        while (cm.find()) caps.add(cm.group(1).toLowerCase(Locale.ROOT));
        String s = Normalizer.normalize(lowerNorm, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        s = s.replaceAll("\\b(4k|8k|uhd|fhd)\\b", " ").replaceAll("[()\\[\\]!:,;*]+", " ").replaceAll("&", " & ").replaceAll("\\+", " + ");
        // chat-alphabet digits inside a word (sa3eed, zera3eya) stand for letters
        java.util.regex.Matcher dm = java.util.regex.Pattern.compile("(?<=[a-z])([2356789])(?=[a-z])").matcher(s);
        StringBuffer sbd = new StringBuffer();
        while (dm.find()) dm.appendReplacement(sbd, String.valueOf((char) (0xE000 + (dm.group(1).charAt(0) - '0'))));
        dm.appendTail(sbd);
        s = sbd.toString();
        s = s.replaceAll("\\b([a-z]{3,})tv\\b", "$1");
        s = s.replaceAll("(?<=\\d)(?=[a-z])", " ").replaceAll("(?<=[a-z])(?=\\d)", " ").replaceAll("\\s+", " ").trim();
        if (s.isEmpty()) return null;
        String[] toks = s.split(" ");
        StringBuilder sb = new StringBuilder();
        boolean confident = true, any = false, radio = false;
        String prefix = "";
        for (int ti = 0; ti < toks.length; ti++) {
            String t = toks[ti];
            if (t.isEmpty()) continue;
            boolean hasNext = ti + 1 < toks.length;
            if (hasNext) {
                if (t.equals("al") || t.equals("el")) { prefix += "ال"; continue; }
                if (t.equals("wal") || t.equals("wel")) { prefix += "وال"; continue; }
                if (t.equals("bel") || t.equals("bil") || t.equals("bal")) { prefix += "بال"; continue; }
                if (t.equals("be") && toks[ti + 1].length() > 3) { prefix += "ب"; continue; }
                if ((t.equals("w") || t.equals("&") || t.equals("wa")) && sb.length() > 0) { prefix += "و"; continue; }
            }
            String key = t.replaceAll("[\\uE000-\\uE0FF]", "#");
            String lk = back(t);
            String part;
            if (t.matches("\\d+")) { part = t; }
            else if (t.equals("+")) { part = "بلس"; }
            else if (t.equals("&")) { part = "و"; }
            else if (!t.matches("[a-z\\uE000-\\uE0FF]+")) {
                if (t.matches(".*[a-z].*")) return null;
                part = t;
            } else if (t.equals("radio")) { radio = true; any = true; continue; }
            else if (!EN.containsKey(lk) && Arabizer.resolveToken(lk) != null) {
                part = Arabizer.resolveToken(lk); any = true;
            } else if (EN.containsKey(lk)) {
                part = EN.get(lk);
                if (part.isEmpty()) continue;
                any = true;
            } else if (t.length() > 4 && (t.startsWith("al") || t.startsWith("el"))
                    && !t.startsWith("alex") && !t.startsWith("alb") && !t.startsWith("alp")) {
                String rest = t.substring(2);
                String rv = Arabizer.resolveToken(back(rest));
                if (rv == null) rv = EN.containsKey(back(rest)) && !EN.get(back(rest)).isEmpty() ? EN.get(back(rest)) : phoneticTa(rest);
                if (rv.isEmpty()) continue;
                part = rv.startsWith("ال") ? rv : "ال" + rv; confident = false; any = true;
            } else if (t.length() <= 4 && t.length() >= 2 && isAcronym(t, caps.contains(t))) {
                part = spell(t); any = true; if (!noVowel(t) || t.length() >= 3) confident = false;
            } else if (t.length() == 1) {
                part = LETTER.get(t); any = true;
            } else {
                part = (arabicLike(t, false) ? phoneticTa(t) : phonetic(t)); confident = false; any = true;
            }
            if (!prefix.isEmpty()) {
                if (part.matches("\\d+")) { if (!prefix.equals("ال")) { if (sb.length() > 0) sb.append(' '); sb.append(prefix); } prefix = ""; }
                else { part = prefix + (prefix.endsWith("ال") && part.startsWith("ال") ? part.substring(2) : part); prefix = ""; }
            }
            if (sb.length() > 0) sb.append(' ');
            sb.append(part);
        }
        if (!any) return null;
        String res = sb.toString().trim();
        if (radio) res = "إذاعة " + res;
        return new Out(res.trim(), confident);
    }

    private static String back(String t) {
        StringBuilder b = new StringBuilder();
        for (char c : t.toCharArray()) b.append(c >= 0xE000 && c < 0xE100 ? (char) ('0' + (c - 0xE000)) : c);
        return b.toString();
    }

    /** Short token read letter by letter (CNN, ATV, ORTM) rather than as a word (NADA, ALFA, RUSH). */
    private static boolean isAcronym(String t, boolean upper) {
        if (noVowel(t)) return true;
        if (t.length() == 3 && t.endsWith("tv")) return true;
        if (!upper) return false;
        int v = 0, run = 0, maxRun = 0;
        for (char c : t.toCharArray()) {
            if (isVowel(c)) { v++; run = 0; } else { run++; maxRun = Math.max(maxRun, run); }
        }
        if (maxRun >= 3) return true;
        return t.length() <= 3 && v <= 1;
    }

    private static boolean noVowel(String t) {
        for (char c : t.toCharArray()) if (isVowel(c)) return false;
        return true;
    }

    private static String spell(String t) {
        StringBuilder sb = new StringBuilder();
        for (char c : t.toCharArray()) { if (sb.length() > 0) sb.append(' '); sb.append(LETTER.get(String.valueOf(c))); }
        return sb.toString();
    }

    /** Rule-based reading of one lowercase Latin word. */
    /** True when a token looks like transliterated Arabic rather than English/French. */
    static boolean arabicLike(String w, boolean afterArticle) {
        if (afterArticle) return true;
        return w.matches(".*(kh|gh|dh|aa|ou|ee|iya|iyah|eya|eyah|ia|ah|eh|3|\\uE003|\\uE007|\\uE005|aq|iq|uq|oq).*")
                || w.endsWith("a") && w.length() >= 5 && !w.endsWith("ia") && w.matches(".*[bdkmnqrstz]a$") && false;
    }

    /**
     * Arabic-aware reading: short vowels between consonants are not written, a final
     * a/ah/eh after a consonant is ة, final iya/eya is ية, aa/ee/oo/ou are long vowels,
     * q is ق, dh is ذ. Still a guess (the caller flags it).
     */
    static String phoneticArabic(String w) {
        String tail = "";
        if (w.length() >= 5 && (w.endsWith("iyah") || w.endsWith("eyah") || w.endsWith("iya") || w.endsWith("eya"))) {
            w = w.replaceAll("(iyah|eyah|iya|eya)$", ""); tail = "ية";
        } else if (w.length() >= 4 && (w.endsWith("ah") || w.endsWith("eh")) && !isVowel(w.charAt(w.length() - 3))) {
            w = w.substring(0, w.length() - 2); tail = "ة";
        } else if (w.length() >= 4 && w.endsWith("a") && !isVowel(w.charAt(w.length() - 2))) {
            w = w.substring(0, w.length() - 1); tail = "ة";
        }
        StringBuilder o = new StringBuilder();
        int n = w.length();
        for (int i = 0; i < n; ) {
            char c = w.charAt(i);
            String two = i + 1 < n ? w.substring(i, i + 2) : "";
            char prev = i > 0 ? w.charAt(i - 1) : 0, nx = i + 1 < n ? w.charAt(i + 1) : 0;
            switch (two) {
                case "kh": o.append('خ'); i += 2; continue;
                case "gh": o.append('غ'); i += 2; continue;
                case "sh": o.append('ش'); i += 2; continue;
                case "th": o.append('ث'); i += 2; continue;
                case "dh": o.append('ذ'); i += 2; continue;
                case "aa": o.append('ا'); i += 2; continue;
                case "ee": case "ii": o.append('ي'); i += 2; continue;
                case "oo": case "ou": case "uu": o.append('و'); i += 2; continue;
                case "ai": case "ay": case "ei": case "ey": o.append('ي'); i += 2; continue;
                case "aw": case "au": o.append('و'); i += 2; continue;
                default: break;
            }
            if (nx == c && !isVowel(c)) { i++; continue; }
            if (isVowel(c)) {
                boolean first = i == 0, last = i == n - 1;
                if (first) { o.append(c == 'i' || c == 'e' ? "إ" : "أ"); }
                else if (last) { o.append(c == 'a' ? "ا" : c == 'o' || c == 'u' ? "و" : "ي"); }
                else if (c == 'y') o.append('ي');
                else if ((c == 'i' || c == 'e') && !isVowel(nx) && i + 2 < n && isVowel(w.charAt(i + 2))) o.append('ي');
                // short a/e/i/o/u between consonants: not written
                i++; continue;
            }
            switch (c) {
                case 'b': o.append('ب'); break; case 'c': o.append('ك'); break; case 'd': o.append('د'); break;
                case 'f': o.append('ف'); break; case 'g': o.append('ج'); break; case 'h': o.append('ه'); break;
                case 'j': o.append('ج'); break; case 'k': o.append('ك'); break; case 'l': o.append('ل'); break;
                case 'm': o.append('م'); break; case 'n': o.append('ن'); break; case 'p': o.append('ب'); break;
                case 'q': o.append('ق'); break; case 'r': o.append('ر'); break; case 's': o.append('س'); break;
                case 't': o.append('ت'); break; case 'v': o.append('ف'); break; case 'w': o.append('و'); break;
                case 'x': o.append("كس"); break; case 'z': o.append('ز'); break;
                case '\uE003': o.append('ع'); break; case '\uE007': o.append('ح'); break; case '\uE005': o.append('خ'); break;
                case '\uE002': o.append('ء'); break; case '\uE009': o.append('ص'); break; case '\uE006': o.append('ط'); break;
                case '\uE008': o.append('غ'); break;
                default: break;
            }
            i++;
        }
        return o.toString() + tail;
    }

    /** Old phonetic reading, with ة for a final a/ah/eh on words that look like Arabic. */
    static String phoneticTa(String w) {
        String r = phonetic(w);
        boolean chat = w.matches(".*[\\uE003\\uE007\\uE005].*");
        if ((w.endsWith("ah") || w.endsWith("eh") || chat && w.endsWith("a")) && r.length() > 2 && (r.endsWith("ا") || r.endsWith("ه")))
            r = r.substring(0, r.length() - 1) + "ة";
        return r;
    }

    static String phonetic(String w) {
        String tail = "";
        if (w.length() >= 5 && (w.endsWith("iyah") || w.endsWith("eyah"))) { w = w.substring(0, w.length() - 4); tail = "ية"; }
        else if (w.length() >= 5 && (w.endsWith("iya") || w.endsWith("eya"))) { w = w.substring(0, w.length() - 3); tail = "ية"; }
        else if (w.length() >= 4 && w.endsWith("ah") && !isVowel(w.charAt(w.length() - 3))) { w = w.substring(0, w.length() - 2); tail = "ة"; }
        return phoneticCore(w) + tail;
    }

    private static String phoneticCore(String w) {
        StringBuilder o = new StringBuilder();
        int n = w.length();
        int i = 0;
        while (i < n) {
            char c = w.charAt(i);
            char nx = i + 1 < n ? w.charAt(i + 1) : 0;
            char nx2 = i + 2 < n ? w.charAt(i + 2) : 0;
            boolean first = i == 0, last = i == n - 1;
            String two = i + 1 < n ? w.substring(i, i + 2) : "";
            if (first && "aieoy".indexOf(c) >= 0 && "ai ay ea ei ey au aw oa oo ou ow".contains(two) && two.length() == 2) {
                o.append(c == 'e' || c == 'i' ? "إ" : "أ");
                String rest = two.equals("oo") || two.equals("ou") || two.equals("ow") || two.equals("au") || two.equals("aw") || two.equals("oa") ? "و" : "ي";
                o.append(rest); i += 2; continue;
            }
            switch (two) {
                case "sh": o.append('ش'); i += 2; continue;
                case "ch": o.append(first || true ? "تش" : "ش"); i += 2; continue;
                case "kh": o.append('خ'); i += 2; continue;
                case "gh": if (last || !isVowel(nx2)) { i += 2; continue; } o.append('غ'); i += 2; continue;
                case "ph": o.append('ف'); i += 2; continue;
                case "th": o.append('ث'); i += 2; continue;
                case "ck": o.append('ك'); i += 2; continue;
                case "qu": o.append("كو"); i += 2; continue;
                case "oo": o.append('و'); i += 2; continue;
                case "aa": o.append('ا'); i += 2; continue;
                case "ee": o.append('ي'); i += 2; continue;
                case "ea": o.append('ي'); i += 2; continue;
                case "ie": o.append('ي'); i += 2; continue;
                case "ou": o.append('و'); i += 2; continue;
                case "ai": case "ay": case "ei": case "ey": o.append(last || i + 2 >= n ? "ي" : "ي"); i += 2; continue;
                case "au": case "aw": o.append("و"); i += 2; continue;
                case "oa": o.append("و"); i += 2; continue;
                case "ow": o.append("و"); i += 2; continue;
                case "ar": if (last || i + 2 >= n) { o.append("ار"); i += 2; continue; } break;
                default: break;
            }
            if (nx == c && !isVowel(c) && c != 'l' || (c == 'l' && nx == 'l')) { // double consonant
                i++; continue;
            }
            switch (c) {
                case 'a': o.append(first ? "أ" : "ا"); break;
                case 'e':
                    if (first) o.append("إ");
                    else if (last) { /* silent final e */ }
                    else if (i + 2 < n && !isVowel(nx) && isVowel(nx2)) o.append('ي');
                    break;
                case 'i': o.append(first ? "إ" : "ي"); break;
                case 'o': o.append(first ? "أ" : "و"); break;
                case 'u': o.append(first ? "أ" : "و"); break;
                case 'y': o.append(first && isVowel(nx) ? "ي" : "ي"); break;
                case 'b': o.append('ب'); break;
                case 'c': o.append(nx == 'e' || nx == 'i' || nx == 'y' ? "س" : "ك"); break;
                case 'd': o.append('د'); break;
                case 'f': o.append('ف'); break;
                case 'g': o.append('ج'); break;
                case 'h': o.append('ه'); break;
                case 'j': o.append('ج'); break;
                case 'k': o.append('ك'); break;
                case 'l': o.append('ل'); break;
                case 'm': o.append('م'); break;
                case 'n': o.append('ن'); break;
                case 'p': o.append('ب'); break;
                case 'q': o.append('ك'); break;
                case 'r': o.append('ر'); break;
                case 's': o.append('س'); break;
                case 't': o.append('ت'); break;
                case 'v': o.append('ف'); break;
                case 'w': o.append('و'); break;
                case 'x': o.append("كس"); break;
                case 'z': o.append('ز'); break;
                case '\uE003': o.append('ع'); break;
                case '\uE007': o.append('ح'); break;
                case '\uE005': o.append('خ'); break;
                case '\uE002': o.append('ء'); break;
                case '\uE009': o.append('ص'); break;
                case '\uE006': o.append('ط'); break;
                case '\uE008': o.append('غ'); break;
                default: break;
            }
            i++;
        }
        // word-initial: ال-article spelled "al"/"el" never reaches here (handled by words)
        return o.toString();
    }
}
