package chanedit;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

/**
 * Arabizes channel names, best first:
 * 1. DICTIONARY - curated well-known channels (exact, safest).
 * 2. WORDS - word-level rendering of romanized Arabic names (Al/El handled with
 *    sun/moon-letter merging, curated Arabic spellings, ة/ى/ء conventions).
 * 3. TRANSLITERATION - rough letter fallback, opt-in only (foreign names).
 */
public final class Arabizer {

    public enum Method { NONE, DICTIONARY, WORDS, TRANSLITERATION }

    public static final class Result {
        public final String arabic;
        public final Method method;
        /** false for rule-based guesses that need a human look. */
        public final boolean confident;
        Result(String arabic, Method method) { this(arabic, method, true); }
        Result(String arabic, Method method, boolean confident) { this.arabic = arabic; this.method = method; this.confident = confident; }
    }

    private static final Map<String, String> DICT = new HashMap<>();
    private static final Map<String, String> WORDS = new HashMap<>();
    private static void d(String k, String v) { DICT.put(norm(k), v); }
    private static void w(String k, String v) { WORDS.put(k, v); }

    // Romanized Arabic words -> natural Arabic spelling. Stems omit ال unless it is intrinsic.
    static {
        w("hadath","حدث"); w("hadas","حدث"); w("hikayat","حكايات"); w("hekayat","حكايات"); w("hikayet","حكايات");
        w("musalsalat","مسلسلات"); w("mosalsalat","مسلسلات"); w("moslslat","مسلسلات"); w("khulasa","خلاصة"); w("kholasa","خلاصة");
        w("shasha","شاشة"); w("shashat","شاشات"); w("alam","عالم"); w("mawajahat","مواجهات"); w("mwajahat","مواجهات");
        w("khaleejia","خليجية"); w("khalijia","خليجية"); w("hawiya","هوية"); w("huwiya","هوية"); w("sayeda","سيدة"); w("saida","سيدة");
        w("ahrar","الأحرار"); w("fadjr","فجر"); w("jazeera","الجزيرة"); w("jazira","الجزيرة"); w("jazeerah","الجزيرة");
        w("yawm","يوم"); w("youm","يوم"); w("ayam","أيام"); w("risala","رسالة"); w("wanasa","ونّاسة"); w("wanasah","وناسة");
        w("musiqa","موسيقى"); w("moussiqa","موسيقى"); w("mousika","موسيقى"); w("nabi","النبي"); w("nabiy","النبي");
        w("alexandria","الإسكندرية"); w("iskandariya","الإسكندرية"); w("eskandaria","الإسكندرية"); w("iskandaria","الإسكندرية");
        w("ghadir","الغدير"); w("ghadeer","الغدير"); w("hiwar","حوار"); w("madrasa","مدرسة"); w("madrasatna","مدرستنا");
        w("tahiyat","تحيات"); w("tahiyati","تحياتي"); w("mawlid","مولد"); w("mawlad","مولد"); w("mobasher","مباشر");
        w("jawhar","جوهر"); w("wasl","وصل"); w("jumhuria","جمهورية"); w("gomhuria","جمهورية"); w("jomhoriya","جمهورية");
        w("zaman","زمان"); w("sawt","صوت"); w("sout","صوت"); w("aqsa","الأقصى"); w("khalij","الخليج"); w("saydah","سيدة");
        w("tilfaz","تلفاز"); w("telfaz","تلفاز"); w("tilifizyon","تلفزيون"); w("talfaza","تلفزة");
        // --- added from the real 895-channel list review ---
        w("nada","ندى"); w("zera3eya","زراعية"); w("3rosa","عروسة"); w("mosar3a","مسرعة");
        w("misr","مصر");
        w("mosr","مصر");
        w("resala","رسالة");
        w("resalah","رسالة");
        w("sonnah","السنة");
        w("sonna","السنة");
        w("azhari","أزهري");
        w("mdeeh","مديح");
        w("madeeh","مديح");
        w("madeh","مديح");
        w("madrastna","مدرستنا");
        w("toyor","طيور");
        w("tuyur","طيور");
        w("janah","الجنة");
        w("aljanah","الجنة");
        w("janna","جنة");
        w("wanasat","ونّاسة");
        w("wanas","ونس");
        w("batoot","بطوط");
        w("algerian","الجزائرية");
        w("egyptian","المصرية");
        w("kanal","قناة");
        w("qanat","قناة");
        w("qanah","قناة");
        w("alaskandria","الإسكندرية");
        w("askandria","الإسكندرية");
        w("alexandaria","الإسكندرية");
        w("alexandrya","الإسكندرية");
        w("teba","طيبة");
        w("tahoona","طاحونة");
        w("tahouna","طاحونة");
        w("hara","حارة");
        w("mahrousa","المحروسة");
        w("mahrosa","المحروسة");
        w("sa3eed","سعيد");
        w("sa3eda","سعيدة");
        w("sa3yda","سعيدة");
        w("bald","بلد");
        w("alwan","ألوان");
        w("dolly","دولي");
        w("turkey","تركي");
        w("turki","تركي");
        w("fadjer","فجر");
        w("fajer","فجر");
        w("fadjr","فجر");
        w("omda","العمدة");
        w("zaeem","زعيم");
        w("khoulasa","خلاصة");
        w("kholasa","خلاصة");
        w("ostoura","أسطورة");
        w("ostora","أسطورة");
        w("ostura","أسطورة");
        w("sukariya","سكرية");
        w("sokkariya","سكرية");
        w("sukkariya","سكرية");
        w("hikayh","حكاية");
        w("hekaya","حكاية");
        w("hikaya","حكاية");
        w("masrawya","المصراوية");
        w("tamselia","تمثيلية");
        w("tamthiliya","تمثيلية");
        w("nationale","الوطنية");
        w("damas","دمشق");
        w("chefs","شيفز");
        w("ennahar","النهار");
        w("echorouk","الشروق");
        w("maser","مصر");
        w("ganob","جنوب");
        w("falastini","فلسطيني");
        w("falestinona","فلسطيننا");
        w("adalah","عدالة");
        w("aladalah","العدالة");
        w("baghdadiya","البغدادية");
        w("baghdadia","البغدادية");
        w("albaghdadiya","البغدادية");
        w("iraqi","عراقي");
        w("masar","مسار");
        w("mustaqbal","مستقبل");
        w("mokhtar","المختار");
        w("mukhtar","المختار");
        w("hasad","حصاد");
        w("qadeem","قديم");
        w("qadim","قديم");
        w("oyoun","عيون");
        w("rabiaa","رابعة");
        w("rabia","رابعة");
        w("saeedah","سعيدة"); w("said","صعيد"); w("alsa3eed","الصعيد"); w("alsa3ed","الصعيد"); w("elsa3eed","الصعيد"); w("elsa3ed","الصعيد"); w("sa3eed","صعيد"); w("sa3ed","صعيد"); w("sa3id","صعيد"); w("alsay3da","السعيدة"); w("alsay3a","السعيدة"); w("al3ylh","العيلة"); w("3ylh","عيلة"); w("alsa3eda","السعيدة"); w("elsaid","الصعيد"); w("lsaid","الصعيد"); w("saeed","صعيد"); w("saaid","صعيد"); w("alsaid","الصعيد"); w("alsaeed","الصعيد"); w("elsaeed","الصعيد"); w("saidi","صعيدي"); w("tip","طيبة"); w("batoot","بطوط"); w("batot","بطوط");
        w("saeeda","سعيدة");
        w("mawsleya","موصلية");
        w("mawsiliya","موصلية");
        w("dafra","ظفرة");
        w("dafrah","ظفرة");
        w("mergab","مرقاب");
        w("naba","نبأ");
        w("halab","حلب");
        w("amman","عمان");
        w("mahriah","مهرية");
        w("mahria","مهرية");
        w("zaytoona","زيتونة");
        w("zaytouna","زيتونة");
        w("saba","سبأ");
        w("maarifa","معرفة");
        w("elmaarifa","المعرفة");
        w("edhakira","الذاكرة");
        w("dhaid","الذيد");
        w("hawyah","هوية");
        w("hawiya","هوية");
        w("istiqama","استقامة");
        w("hadramout","حضرموت");
        w("hadramaut","حضرموت");
        w("wesam","وسام");
        w("wissam","وسام");
        w("menhag","منهاج");
        w("nabowe","نبوي");
        w("nbawi","نبوي");
        w("erth","إرث");
        w("bin","بن");
        w("othaimeen","عثيمين");
        w("yahala","يا هلا");
        w("marjaeyat","مرجعيات");
        w("marjaeyatt","مرجعيات");
        w("eshraq","إشراق");
        w("dua","دعاء");
        w("musawa","مساواة");
        w("mustakila","مستقلة");
        w("mostakila","مستقلة");
        w("samir","سمير");
        w("rashwan","رشوان");
        w("falestin","فلسطين");
        w("karem","الكريم");
        w("coran","القرآن");
        w("sharg","شرق");
        w("aam","عام");
        w("kobra","كبرى");
        w("kubra","كبرى");
        w("reyadah","رياضة");
        w("gaded","جديد");
        w("gadid","جديد");
        w("gedid","جديد");
        w("sha3by","شعبي");
        w("thakafy","ثقافي");
        w("mowagahat","مواجهات");
        w("mowajahat","مواجهات");
        w("ahad","أحد");
        w("huseinya","الحسينية");
        w("husseiniya","الحسينية");
        w("hussainiya","الحسينية");
        w("forqan","الفرقان");
        w("chaine","قناة");
        w("culture","الثقافة");
        w("internationale","دولية");
        w("jeunesse","الشباب");
        w("ifrikya","إفريقيا");
        w("ifriqiya","إفريقيا");
        w("zamen","زمن");
        w("eductional","تعليمية");
        w("educational","تعليمية");
        w("menia","المنيا");
        w("matrouh","مطروح");
        w("north","شمال");
        w("south","جنوب");
        w("east","شرق");
        
        w("sinai","سيناء");
        w("european","أوروبية");
        w("bengali","بنغالي");
        w("pishto","بشتو");
        w("pashto","بشتو");
        w("interior","الداخلية");
        w("nablus","نابلس");
        w("athan","أذان");
        w("tulkarem","طولكرم");
        w("omma","أمة");
        w("umma","أمة");
        w("alomma","الأمة");
        w("oryx","أوريكس");
        w("ethiopia","إثيوبيا");
        w("wousta","الوسطى");
        w("afrique","أفريقيا");
        w("haya","حياة"); w("hayah","حياة"); w("hayat","حياة"); w("nahar","نهار");
        w("mehwar","محور"); w("mahwar","محور"); w("qahira","قاهرة"); w("kahera","قاهرة");
        w("qahirah","قاهرة"); w("cairo","القاهرة"); w("assema","عاصمة"); w("aseema","عاصمة");
        w("asima","عاصمة"); w("ghad","غد"); w("ghadd","غد"); w("mashhad","مشهد");
        w("sahat","ساحات"); w("safwa","صفوة"); w("taghier","تغيير"); w("taghyeer","تغيير");
        w("taghyir","تغيير"); w("rayyan","ريان"); w("rayan","ريان"); w("barlemania","برلمانية");
        w("barlamaniya","برلمانية"); w("joumhouriya","جمهورية"); w("jomhouria","جمهورية");
        w("jumhuriya","جمهورية"); w("gomhoreya","جمهورية"); w("ahvaz","أحواز"); w("ahwaz","أحواز");
        w("ajaweed","أجواد"); w("aqila","عقيلة"); w("aqela","عقيلة"); w("awhad","أوحد");
        w("etejah","اتجاه"); w("ittijah","اتجاه"); w("etijah","اتجاه"); w("shaaer","شاعر");
        w("shaer","شاعر"); w("hujja","حجة"); w("hojja","حجة"); w("iman","إيمان");
        w("eman","إيمان"); w("keraza","كرازة"); w("maaref","معارف"); w("maarif","معارف");
        w("maarefe","معارف"); w("najaf","نجف"); w("ashraf","أشرف"); w("waqie","واقع");
        w("waqi","واقع"); w("naeem","نعيم"); w("naim","نعيم"); w("sirat","صراط");
        w("thaqalayn","ثقلين"); w("saqalain","ثقلين"); w("zahra","زهراء"); w("zahraa","زهراء");
        w("nojaba","نجباء"); w("amal","أمل"); w("araby","عربي"); w("arabiya","عربية");
        w("arabia","عربية"); w("arabi","عربي"); w("arab","العرب"); w("haqiqa","حقيقة");
        w("haqeqa","حقيقة"); w("haqeeqa","حقيقة"); w("haqq","الحق"); w("haq","الحق");
        w("dawliah","دولية"); w("dawliya","دولية"); w("dawlia","دولية"); w("dawli","دولي");
        w("mayadeen","ميادين"); w("mayadin","ميادين"); w("quran","القرآن"); w("quraan","القرآن");
        w("koran","القرآن"); w("kareem","الكريم"); w("karim","الكريم"); w("sunnah","السنة");
        w("sunna","السنة"); w("nabawiyah","النبوية"); w("nabawiya","النبوية"); w("nabawy","النبوي");
        w("nabawi","النبوي"); w("salam","سلام"); w("sharjah","الشارقة"); w("sharja","الشارقة");
        w("sharqiya","شرقية"); w("sharqiyah","شرقية"); w("sharkia","شرقية"); w("oula","أولى");
        w("awla","أولى"); w("awal","أول"); w("thania","ثانية"); w("thaneya","ثانية");
        w("thanya","ثانية"); w("thani","ثاني"); w("thalitha","ثالثة"); w("taleta","ثالثة");
        w("rabaa","رابعة"); w("rabeaa","رابعة"); w("akhbar","أخبار"); w("ikhbariya","إخبارية");
        w("ekhbaria","إخبارية"); w("ikhbaria","إخبارية"); w("ikhbariya","إخبارية");
        w("bernameg","برنامج"); w("barnamaj","برنامج"); w("moussekey","موسيقى"); w("mousiqy","موسيقى");
        w("orobi","أوروبي"); w("oroby","أوروبي"); w("europi","أوروبي"); w("houda","هدى");
        w("huda","هدى"); w("hidaya","هداية"); w("hedaya","هداية"); w("jadeed","جديد");
        w("jadid","جديد"); w("jdida","جديدة"); w("jdeed","جديد"); w("kafeel","كفيل");
        w("kafil","كفيل"); w("kass","كأس"); w("kas","كأس"); w("kawthar","كوثر");
        w("kawther","كوثر"); w("kowsar","كوثر"); w("masirah","مسيرة"); w("masira","مسيرة");
        w("alaan","الآن"); w("alan","الآن"); w("aan","الآن"); w("masryia","مصرية");
        w("masriya","مصرية"); w("masria","مصرية"); w("masri","مصري"); w("masry","مصري");
        w("masrawy","مصري"); w("masr","مصر"); w("egypt","مصر"); w("mustakilla","مستقلة");
        w("mostakilla","مستقلة"); w("ahly","أهلي"); w("ahli","أهلي"); w("ahlyy","أهلي");
        w("amir","أمير"); w("ameer","أمير"); w("amira","أميرة"); w("aoula","أولى");
        w("forat","فرات"); w("furat","فرات"); w("karma","كرمة"); w("maghribia","مغربية");
        w("maghribiya","مغربية"); w("hadi","هادي"); w("thaqafeya","ثقافية"); w("thaqafiya","ثقافية");
        w("thaqafia","ثقافية"); w("hurra","الحرة"); w("hurriya","حرية"); w("horeya","حرية");
        w("hurriyah","حرية"); w("mirbad","مربد"); w("souria","سورية"); w("souriya","سورية");
        w("syria","سوريا"); w("sham","شام"); w("mahadra","محاضرة"); w("medina","مدينة");
        w("madina","المدينة"); w("madinah","المدينة"); w("mourabitoune","مرابطون"); w("murabitun","مرابطون");
        w("mouritania","موريتانية"); w("mouritaniya","موريتانية"); w("mauritania","موريتانيا");
        w("ousra","أسرة"); w("usra","أسرة"); w("osra","أسرة"); w("wataniya","وطنية");
        w("watania","وطنية"); w("watnya","وطنية"); w("watny","وطني"); w("watan","وطن");
        w("emarat","إمارات"); w("imarat","إمارات"); w("qatar","قطر"); w("bahrain","البحرين");
        w("bahrayn","البحرين"); w("kuwait","الكويت"); w("koweit","الكويت"); w("oman","عمان");
        w("saudi","السعودية"); w("saudia","السعودية"); w("saoudia","السعودية"); w("ksa","السعودية");
        w("jordan","الأردن"); w("urdun","الأردن"); w("palestine","فلسطين"); w("falastin","فلسطين");
        w("quds","القدس"); w("qudus","القدس"); w("aqsa","الأقصى"); w("iraq","العراق");
        w("iraqia","العراقية"); w("iraqiya","العراقية"); w("libya","ليبيا"); w("sudan","السودان");
        w("yemen","اليمن"); w("somalia","الصومال"); w("djibouti","جيبوتي"); w("chad","تشاد");
        w("tchad","تشاد"); w("tunisia","تونس"); w("tunis","تونس"); w("tounes","تونس");
        w("algeria","الجزائر"); w("algerie","الجزائر"); w("jazair","الجزائر"); w("djazair","الجزائر");
        w("morocco","المغرب"); w("maghreb","المغرب"); w("maroc","المغرب"); w("maghrib","المغرب");
        w("iran","إيران"); w("afghanistan","أفغانستان");
        w("dubai","دبي"); w("makkah","مكة"); w("mecca","مكة"); w("haramain","الحرمين");
        w("haram","الحرم"); w("sharif","شريف"); w("nedaa","نداء"); w("nida","نداء");
        w("islam","الإسلام"); w("islamic","إسلامية"); w("islamiya","إسلامية"); w("imam","إمام");
        w("ali","علي"); w("hussain","حسين"); w("hussein","حسين"); w("husain","حسين");
        w("hasan","حسن"); w("hassan","حسن"); w("mahdi","مهدي"); w("muhammad","محمد");
        w("mohamed","محمد"); w("mohammed","محمد"); w("ahmed","أحمد"); w("ahmad","أحمد");
        w("fatima","فاطمة"); w("abbas","عباس"); w("albaneen","البنين"); w("baneen","بنين");
        w("yaqeen","يقين"); w("yaqin","يقين"); w("zad","زاد"); w("hadiya","هدية");
        w("hadeya","هدية"); w("shams","شمس"); w("sama","سما"); w("samaa","سما");
        w("noor","نور"); w("nour","نور"); w("nur","نور"); w("thikrayat","ذكريات");
        w("zikrayat","ذكريات"); w("tanasuh","تناصح"); w("misk","مسك"); w("dana","دانة");
        w("ethaa","إذاعة"); w("izaa","إذاعة"); w("idhaa","إذاعة"); w("dar","دار"); w("thaqafa","ثقافة"); w("amma","عامة"); w("mubasher","مباشر"); w("mubashar","مباشر"); w("holyquran","القرآن الكريم");
        w("shabab","الشباب"); w("shebab","الشباب"); w("taalimiya","تعليمية"); w("ifta","الإفتاء"); w("iftaa","الإفتاء");
        w("rasmia","الرسمية"); w("rasmi","الرسمي"); w("english","الإنجليزية"); w("arabic","العربية");
        w("french","الفرنسية"); w("urdu","الأردو"); w("hindi","الهندية"); w("farsi","الفارسية");
        w("kurd","كردي"); w("kurdi","كردي"); w("turkuman","تركمانية"); w("wathaiqiya","وثائقية"); w("sawt","صوت"); w("saout","صوت"); w("sot","صوت");
        w("fm","إف إم"); w("radio","إذاعة");
        w("aflam","أفلام"); w("masraheyat","مسرحيات"); w("masrah","مسرح"); w("aghani","أغاني");
        w("wanasah","وناسة"); w("khalijiah","خليجية"); w("khalijiya","خليجية"); w("khalijeah","خليجية");
        w("khaleej","الخليج"); w("khalij","الخليج");
        w("atfal","أطفال"); w("riyadiya","رياضية");
        w("riyada","رياضة"); w("dawri","الدوري"); w("dawry","الدوري");
        w("asharq","الشرق"); w("sharq","شرق"); w("manar","منار"); w("manara","منارة");
        w("alamiya","عالمية"); w("alamia","عالمية"); w("sada","صدى"); w("balad","البلد");
        w("bilad","بلاد"); w("nas","الناس"); w("nass","الناس"); w("rahma","رحمة");
        w("iqraa","اقرأ"); w("iqra","اقرأ"); w("resalah","رسالة"); w("risala","رسالة");
        w("risalah","رسالة"); w("majd","مجد"); w("wesal","وصال"); w("wisal","وصال");
        w("bedaya","بداية"); w("afaq","آفاق"); w("sabeel","سبيل"); w("tariq","طريق");
        w("qibla","قبلة"); w("taqwa","تقوى"); w("sidq","صدق"); w("raja","رجاء");
        w("farah","فرح"); w("khayr","خير"); w("khair","خير"); w("kheir","خير");
        w("baraka","بركة"); w("aman","أمان"); w("amana","أمانة"); w("ihsan","إحسان");
        w("falah","فلاح"); w("fath","فتح"); w("nasr","نصر"); w("jannah","جنة");
        w("janna","جنة"); w("taiba","طيبة"); w("tayba","طيبة"); w("rawda","روضة");
        w("riyadh","الرياض"); w("jeddah","جدة"); w("doha","الدوحة"); w("manama","المنامة");
        w("muscat","مسقط"); w("aden","عدن"); w("sanaa","صنعاء"); w("baghdad","بغداد");
        w("basra","البصرة"); w("mosul","الموصل"); w("karbala","كربلاء"); w("kawkab","كوكب");
        w("najm","نجم"); w("najma","نجمة"); w("qamar","قمر"); w("badr","بدر");
        w("hilal","هلال"); w("fajr","فجر"); w("shorouk","شروق"); w("shrouq","شروق");
        w("sahel","ساحل"); w("jabal","جبل"); w("sahara","صحراء"); w("sahra","صحراء");
        w("sahraa","صحراء"); w("waha","واحة"); w("wadi","وادي"); w("neel","النيل");
        w("nile","النيل"); w("dijla","دجلة"); w("dijlah","دجلة"); w("rafidain","رافدين");
        w("wasat","وسط"); w("awsat","الأوسط"); w("gharb","غرب"); w("gharbiya","غربية");
        w("shamal","شمال"); w("janoub","جنوب"); w("janub","جنوب"); w("dawla","دولة");
        w("mamlaka","مملكة"); w("saltana","سلطنة"); w("malik","ملك"); w("malika","ملكة");
        w("sultan","سلطان"); w("zaied","زايد"); w("zayed","زايد"); w("khalifa","خليفة");
        w("rashed","راشد"); w("rashid","راشد"); w("nahyan","نهيان"); w("maktoum","مكتوم");
        w("karama","كرامة"); w("nahda","نهضة"); w("nahdha","نهضة"); w("thawra","ثورة");
        w("adala","عدالة"); w("adl","عدل"); w("sidra","سدرة"); w("minhaj","منهج");
        w("mishkat","مشكاة"); w("mizan","ميزان"); w("salsabeel","سلسبيل"); w("sanabel","سنابل");
        w("sakina","سكينة"); w("nibras","نبراس"); w("nasma","نسمة"); w("wajd","وجد");
        w("haneen","حنين"); w("hanin","حنين"); w("layali","ليالي"); w("layaly","ليالي");
        w("tarab","طرب"); w("nagham","نغم"); w("alhan","ألحان"); w("oghnia","أغنية");
        w("asala","أصالة"); w("asalah","أصالة"); w("lulu","لؤلؤ"); w("loulou","لؤلؤ");
        w("marjan","مرجان"); w("yas","ياس"); w("dunya","دنيا"); w("samira","سميرة");
        w("basira","بصيرة"); w("baytik","بيتك"); w("beitak","بيتك"); w("bushra","بشرى");
        w("rabeea","ربيع"); w("saham","سهم"); w("shuhada","شهداء"); w("suhail","سهيل");
        w("thamarat","ثمرات"); w("tubaa","طوبى"); w("yarmouk","اليرموك"); w("asr","عصر");
        w("waqt","وقت"); w("zaman","زمان"); w("sabah","صباح"); w("masa","مساء");
        w("lail","ليل"); w("layl","ليل"); w("yawm","يوم"); w("youm","يوم");
        w("yom","يوم"); w("shabaka","شبكة");
        w("dream","دريم"); w("mekameleen","مكملين"); w("mekamilin","مكملين"); w("mekamelin","مكملين");
        w("rotana","روتانا"); w("thikr","الذكر"); w("zikr","الذكر"); w("dhikr","الذكر");
        w("hakeem","الحكيم"); w("hakim","حكيم"); w("ajman","عجمان"); w("fujairah","الفجيرة");
        w("kalba","كلباء"); w("laayoune","العيون"); w("lens","عدسة");
    }

    // Curated channel names -> natural Arabic. Keys: normalized lowercase latin.
    static {
        // --- Egyptian ---
        d("al hayah","الحياة"); d("al haya","الحياة"); d("alhayat","الحياة"); d("al hayat","الحياة");
        d("alhayah alaan","الحياة الآن"); d("al hayah alaan","الحياة الآن"); d("al nahar","النهار");
        d("alnahar","النهار"); d("sada el balad","صدى البلد"); d("sada elbalad","صدى البلد");
        d("sada al balad","صدى البلد"); d("al kahera wal nas","القاهرة والناس"); d("al kahera wanas","القاهرة والناس");
        d("al qahera news","القاهرة الإخبارية"); d("alqahera news","القاهرة الإخبارية"); d("qahera news","القاهرة الإخبارية");
        d("al mehwar","المحور"); d("elmehwar","المحور"); d("al mehwar tv","المحور"); d("dmc","دي إم سي");
        d("dmc drama","دي إم سي دراما"); d("dmc masraheyat","دي إم سي مسرحيات"); d("cbc","سي بي سي");
        d("cbc drama","سي بي سي دراما"); d("cbc sofra","سي بي سي سفرة"); d("cbc extra","سي بي سي إكسترا");
        d("on tv","أون"); d("on","أون"); d("on drama","أون دراما"); d("on sport","أون سبورت");
        d("al assema","العاصمة"); d("al aseema","العاصمة"); d("ten tv","تن"); d("ten","تن");
        d("extra news","إكسترا نيوز"); d("al ghad","الغد"); d("al ghad channel","الغد"); d("al mashhad","المشهد");
        d("almashhad","المشهد"); d("al sharq","الشرق"); d("alsharq","الشرق"); d("mekameleen","مكملين");
        d("mekameleen tv","مكملين"); d("watan","وطن"); d("el watan","وطن"); d("dream tv","دريم");
        d("dream","دريم"); d("al masryia","المصرية"); d("al masriya","المصرية"); d("al oula","الأولى");
        d("al thaneya","الثانية"); d("elthaneya","الثانية"); d("maspero zaman","ماسبيرو زمان");
        d("al nile","النيل"); d("nile tv","النيل"); d("nile cinema","النيل سينما"); d("nile sport","النيل سبورت");
        d("nile news","النيل للأخبار"); d("nile drama","النيل دراما"); d("nile comedy","النيل كوميدي");
        d("nile family","النيل للأسرة"); d("nile life","النيل لايف"); d("cairo drama","القاهرة دراما");
        d("cairo cinema","القاهرة سينما"); d("cairo time","القاهرة تايم"); d("panorama film","بانوراما فيلم");
        d("panorama food","بانوراما فود"); d("panorama drama","بانوراما دراما"); d("melody","ميلودي");
        d("mazzika","مزيكا"); d("free tv","فري تي في"); d("wanasah","وناسة"); d("nogoom fm","نجوم إف إم");
        // --- Pan-Arab / Gulf ---
        d("al jazeera","الجزيرة"); d("aljazeera","الجزيرة"); d("al jazeera english","الجزيرة الإنجليزية");
        d("al jazeera documentary","الجزيرة الوثائقية"); d("al jazeera mubasher","الجزيرة مباشر");
        d("al jazeera balkans","الجزيرة البلقان"); d("al arabiya","العربية"); d("alarabiya","العربية");
        d("al arabiya business","العربية للأعمال"); d("al hadath","الحدث"); d("al hadath news channel","الحدث");
        d("al hadath news","الحدث"); d("al arabiya al hadath","العربية الحدث"); d("al-arabiya alhadath","العربية الحدث");
        d("alarabiy alhadath","العربية الحدث"); d("sky news arabia","سكاي نيوز عربية"); d("asharq news","الشرق نيوز");
        d("asharq news channel","الشرق نيوز"); d("asharq discovery","الشرق ديسكفري"); d("asharq documentary","الشرق الوثائقية");
        d("mbc","إم بي سي"); d("mbc 1","إم بي سي 1"); d("mbc 2","إم بي سي 2"); d("mbc 3","إم بي سي 3");
        d("mbc 4","إم بي سي 4"); d("mbc action","إم بي سي أكشن"); d("mbc drama","إم بي سي دراما");
        d("mbc masr","إم بي سي مصر"); d("mbc masr 2","إم بي سي مصر 2"); d("mbc iraq","إم بي سي العراق");
        d("mbc bollywood","إم بي سي بوليوود"); d("mbc persia","إم بي سي فارسي"); d("mbc drama plus","إم بي سي دراما بلس");
        d("rotana","روتانا"); d("rotana cinema","روتانا سينما"); d("rotana classic","روتانا كلاسيك");
        d("rotana khalijiah","روتانا خليجية"); d("rotana khalijeah","روتانا خليجية"); d("rotana drama","روتانا دراما");
        d("rotana comedy","روتانا كوميدي"); d("rotana clip","روتانا كليب"); d("rotana music","روتانا موسيقى");
        d("rotana fm","روتانا إف إم"); d("rotana fm ksa","روتانا إف إم"); d("bein sports","بي إن سبورت");
        d("bein","بي إن"); d("alkass","الكأس"); d("al kass","الكأس"); d("alkass one","الكأس 1");
        d("alkass two","الكأس 2"); d("al kass one","الكأس 1"); d("al kass two","الكأس 2");
        d("osn","أو إس إن"); d("dubai tv","تلفزيون دبي"); d("dubai","دبي"); d("sama dubai","سما دبي");
        d("noor dubai","نور دبي"); d("abu dhabi","أبوظبي"); d("abu dhabi tv","أبوظبي"); d("al emarat","الإمارات");
        d("sharjah tv","الشارقة"); d("al sharjah","الشارقة"); d("ajman tv","عجمان"); d("baynounah","بينونة");
        d("al dafrah","الظفرة"); d("yas tv","ياس"); d("al saudia","السعودية"); d("saudi tv","السعودية");
        d("saudia tv","السعودية"); d("saudia alaan","السعودية الآن"); d("al ekhbaria","الإخبارية");
        d("alekhbaria","الإخبارية"); d("ksa sports","السعودية الرياضية"); d("ssc","إس إس سي");
        d("al thaqafiya","الثقافية"); d("althaqafeya","الثقافية"); d("saudi ch for quran","السعودية للقرآن الكريم");
        d("saudi ch for sunnah","السعودية للسنة النبوية"); d("kuwait tv","تلفزيون الكويت"); d("kuwait tv 1","الكويت 1");
        d("kuwait tv 2","الكويت 2"); d("kuwait tv1","الكويت 1"); d("kuwait tv2","الكويت 2");
        d("k tv 1","الكويت 1"); d("k tv 2","الكويت 2"); d("alrai","الراي"); d("al rai","الراي");
        d("kuwait holy quran","الكويت القرآن الكريم"); d("kuwait al-thikr al-hakeem","الكويت الذكر الحكيم");
        d("kuwait dar al-ethaa","الكويت دار الإذاعة"); d("oman tv","تلفزيون عمان"); d("oman tv general","عمان العامة");
        d("oman tv culture","عمان الثقافية"); d("oman tv live","عمان مباشر"); d("oman mubasher","عمان مباشر");
        d("bahrain tv","تلفزيون البحرين"); d("bahrain international","البحرين الدولية"); d("qatar tv","تلفزيون قطر");
        d("qatar 2","قطر 2"); d("al rayyan","الريان"); d("alrayyan","الريان"); d("al araby","العربي");
        d("alaraby","العربي"); d("al araby 2","العربي 2"); d("al arabia","العربية"); d("al ghad al arabi","الغد العربي");
        d("qatar","تلفزيون قطر"); d("oman","تلفزيون عمان"); d("bahrain","تلفزيون البحرين");
        d("bahrain international","البحرين الدولية"); d("oman culture","عمان الثقافية");
        d("oman general","عمان العامة"); d("oman live","عمان مباشر"); d("oman classic radio","إذاعة عمان كلاسيك");
        d("karbala documentary","كربلاء الوثائقية"); d("tanasuh education","تناصح التعليمية");
        d("dubai sports","دبي الرياضية"); d("kuwait second","الكويت الثانية"); d("sahel","الساحل");
        d("jordan sama","سما الأردن"); d("sat 38 madina","قناة المدينة"); d("sudan","السودان");
        // --- Levant / Iraq / Yemen ---
        d("al iraqiya","العراقية"); d("aliraqiya","العراقية"); d("iraqia","العراقية"); d("iraqia ent","العراقية الترفيهية");
        d("iraqia kurd","العراقية الكردية"); d("iraqia turkuman","العراقية التركمانية"); d("al sharqiya","الشرقية");
        d("alsharqiya","الشرقية"); d("al sumaria","السومرية"); d("alsumaria","السومرية"); d("al forat","الفرات");
        d("alforat","الفرات"); d("al fallujah","الفلوجة"); d("al baghdadia","البغدادية"); d("baghdad tv","بغداد");
        d("dijlah","دجلة"); d("dijla","دجلة"); d("al rasheed","الرشيد"); d("al ahad","الأحد");
        d("al hadi","الهادي"); d("alhadi","الهادي"); d("hadi tv","هادي"); d("karbala tv","كربلاء");
        d("karbala","كربلاء"); d("al najaf","النجف"); d("alnajaf alashraf","النجف الأشرف"); d("al kafeel","الكفيل");
        d("alkafeel","الكفيل"); d("al thaqalayn","الثقلين"); d("althaqalayn","الثقلين"); d("al zahra","الزهراء");
        d("alzahra","الزهراء"); d("al kawthar","الكوثر"); d("alkawthar","الكوثر"); d("imam ali","الإمام علي");
        d("imam hussain","الإمام الحسين"); d("imam hussein","الإمام الحسين"); d("al anwar","الأنوار");
        d("al etejah","الاتجاه"); d("al-etejah","الاتجاه"); d("al naeem","النعيم"); d("alnaeem","النعيم");
        d("al nojaba","النجباء"); d("al sirat","الصراط"); d("al waqie","الواقع"); d("alwaqie","الواقع");
        d("al masirah","المسيرة"); d("almasirah","المسيرة"); d("yemen tv","اليمن"); d("yemen shabab","يمن شباب");
        d("al saeedah","السعيدة"); d("aden tv","عدن"); d("aden almustakilla","عدن المستقلة"); d("belqees","بلقيس");
        d("al mahriah","المهرية"); d("jordan tv","التلفزيون الأردني"); d("jordan","الأردن"); d("roya","رؤيا");
        d("al mamlaka","المملكة"); d("palestine","فلسطين"); d("palestine tv","فلسطين");
        d("palestine news","فلسطين الإخبارية"); d("palestine live","فلسطين مباشر"); d("palestine edu","فلسطين التعليمية");
        d("palestine quraan","فلسطين القرآن"); d("palestine quran","فلسطين القرآن"); d("al quds","القدس");
        d("al aqsa","الأقصى"); d("al falastiniya","الفلسطينية"); d("syria tv","سوريا"); d("al syria","سوريا");
        d("alsouriya","السورية"); d("al ikhbaria syria","الإخبارية السورية"); d("alikhbaria","الإخبارية");
        d("alikhabaria","الإخبارية"); d("lbc","إل بي سي"); d("lbci","إل بي سي"); d("mtv lebanon","إم تي في لبنان");
        d("mtv","إم تي في"); d("al jadeed","الجديد"); d("aljadeed","الجديد"); d("noursat","نورسات");
        d("noursat kids","نورسات كيدز"); d("tele lumiere","تيلي لوميير"); d("future tv","المستقبل");
        d("al manar","المنار"); d("almanar","المنار"); d("al mayadeen","الميادين"); d("almayadeen","الميادين");
        d("al nabaa","النبأ"); d("nabaa","النبأ"); d("al alam","العالم"); d("alalam","العالم");
        d("press tv","برس تي في"); d("ifilm","آي فيلم"); d("i film","آي فيلم"); d("i film arabic","آي فيلم عربي");
        // --- Religious ---
        d("quran","القرآن الكريم"); d("al quran","القرآن الكريم"); d("al quran al kareem","القرآن الكريم");
        d("quran tv","القرآن الكريم"); d("holy quran","القرآن الكريم"); d("holly quran","القرآن الكريم");
        d("al sunnah","السنة النبوية"); d("al sunnah al nabawiyah","السنة النبوية"); d("sunnah","السنة النبوية");
        d("iqraa","اقرأ"); d("iqraa tv","اقرأ"); d("al rahma","الرحمة"); d("al nas","الناس");
        d("al resalah","الرسالة"); d("alresalah","الرسالة"); d("al majd","المجد"); d("almajd","المجد");
        d("al hafez","الحافظ"); d("hadiya","هدية"); d("hadiya tv","هدية"); d("nedaa el islam","نداء الإسلام");
        d("al fath","الفتح"); d("al huda","الهدى"); d("alhouda","الهدى"); d("al salam","السلام");
        d("salam tv","سلام"); d("makkah tv","قناة مكة"); d("madina tv","قناة المدينة");
        d("al haramain","الحرمين"); d("wesal","وصال"); d("wesal tv","وصال"); d("al majd quran","المجد للقرآن");
        d("al fajr","الفجر"); d("alfajr","الفجر"); d("al iman","الإيمان"); d("aliman","الإيمان");
        d("al yaqeen","اليقين"); d("al hidaya","الهداية"); d("saout alaqila","صوت العقيلة"); d("om-albaneen","أم البنين");
        d("al shia","الشيعة"); d("al anbiya","الأنبياء"); d("al mojtaba","المجتبى"); d("al batool","البتول");
        d("radio nama quran","نما قرآن"); d("radio nama maaref","نما معارف"); d("radio nama salamat","نما سلامات");
        d("irib quran","القرآن"); d("al maaref","المعارف"); d("almaaref","المعارف"); d("al keraza","الكرازة");
        d("alkeraza","الكرازة"); d("al hujja","الحجة"); d("alhujja","الحجة"); d("sat 7","سات 7");
        // --- Maghreb ---
        d("2m","دوزيم"); d("2m maroc","دوزيم"); d("2m mondo","دوزيم العالمية"); d("2m monde","دوزيم العالمية");
        d("2m mena","دوزيم"); d("2m nat","دوزيم"); d("al aoula","الأولى"); d("al aoula inter","الأولى");
        d("alaoula","الأولى"); d("al maghribia","المغربية"); d("almaghribia","المغربية"); d("medi1","ميدي 1");
        d("medi1 tv","ميدي 1"); d("medi1 tv arabic","ميدي 1"); d("m24","إم 24"); d("m24 maroc","إم 24");
        d("laayoune tv","العيون"); d("laayoune","العيون"); d("tamazight","تمازيغت"); d("arriyadia","الرياضية");
        d("canal algerie","قناة الجزائر"); d("algerie 3","الجزائر 3"); d("el bilad","البلاد"); d("el hiwar","الحوار");
        d("echourouk","الشروق"); d("echourouk tv","الشروق"); d("ennahar tv","النهار"); d("samira tv","سميرة");
        d("el djazairia","الجزائرية"); d("el wataniya","الوطنية"); d("watania 1","الوطنية 1");
        d("watania 2","الوطنية 2"); d("hannibal","حنبعل"); d("nessma","نسمة"); d("nessma ejdida","نسمة الجديدة");
        d("attessia","التاسعة"); d("attessia tv","التاسعة"); d("carthage","قرطاج"); d("carthage +","قرطاج بلس");
        d("elhiwar ettounsi","الحوار التونسي"); d("telvza","تلفزة"); d("el mouritania","الموريتانية");
        d("el mouritania 2","الموريتانية 2"); d("el mourabitoune","المرابطون"); d("el mahadra","المحاضرة");
        d("el medina","المدينة"); d("sahel tv","الساحل"); d("chinguitt","شنقيط");
        d("libya al wataniya","ليبيا الوطنية"); d("libya alwataniya","ليبيا الوطنية"); d("libya alwatnya","ليبيا الوطنية");
        d("libya al rasmia","ليبيا الرسمية"); d("libya alrasmia","ليبيا الرسمية"); d("libya al hidaya","ليبيا الهداية");
        d("libya 218","ليبيا 218"); d("218 tv","ليبيا 218"); d("tanasuh","تناصح"); d("tanasuh tv","تناصح");
        d("libya ifta","ليبيا الإفتاء"); d("libya sport","ليبيا الرياضية"); d("libya sport 2","ليبيا الرياضية 2");
        d("libya alahrar","ليبيا الأحرار"); d("sudan tv","السودان"); d("sudania 24","سودانية 24");
        d("tchad tv","تشاد"); d("rtd djibouti","جيبوتي"); d("rtd","جيبوتي");
        // --- Intl broadcasters Arabic services ---
        d("bbc arabic","بي بي سي عربي"); d("bbc news arabic","بي بي سي نيوز عربي"); d("bbc","بي بي سي");
        d("cnn","سي إن إن"); d("rt arabic","آر تي عربي"); d("rt","آر تي"); d("al hurra","الحرة");
        d("alhurra","الحرة"); d("france 24 arabic","فرانس 24 عربي"); d("france 24","فرانس 24");
        d("cgtn arabic","سي جي تي إن عربي"); d("cgtn-arabic","سي جي تي إن عربي"); d("cnbc arabiya","سي إن بي سي عربية");
        d("trt arabic","تي آر تي عربي"); d("trt arabi","تي آر تي عربي"); d("dw arabic","دويتشه فيله عربي");
        d("radio sawt el shaab","إذاعة صوت الشعب"); d("radio al-iraqia","إذاعة العراقية");
        d("abu dhabi fm","إذاعة أبوظبي"); d("emarat fm","إذاعة الإمارات"); d("al rabaa","الرابعة");
        d("sharqiya from kalba","الشرقية من كلباء"); d("cartoon network arabic","كرتون نتورك بالعربية");
        d("cn arabia","كرتون نتورك بالعربية"); d("spacetoon","سبيستون"); d("cartoon network","كرتون نتورك");
        d("majid","ماجد"); d("majid kids","ماجد للأطفال"); d("zee aflam","زي أفلام"); d("zee alwan","زي ألوان");
        d("art aflam","أرت أفلام"); d("art hekayat","أرت حكايات"); d("art cinema","أرت سينما");
        d("al thikrayat","الذكريات"); d("thikrayat","ذكريات"); d("thikrayatt","ذكريات");
        d("mta3 - al arabia","إم تي إيه العربية"); d("sahara24","الصحراء 24"); d("gulli bil arabi","جولي بالعربي");
        d("shams tv","شمس"); d("noor tv","نور"); d("nour tv","نور"); d("al karma","الكرمة");
        d("voice of palestine","صوت فلسطين");
        d("nile culture","النيل الثقافية");
        d("west elbalad","وسط البلد"); d("west el balad","وسط البلد"); d("west elbalad drama","وسط البلد دراما"); d("west elbalad zaman","وسط البلد زمان"); d("west el balad drama","وسط البلد دراما");
        d("holy quran radio","إذاعة القرآن الكريم");
        d("radio coran","إذاعة القرآن الكريم");
        // --- names the other app's dictionary had and ours did not (checked against its 172 pairs) ---
        d("mbc max","إم بي سي ماكس"); d("rotana khalijia","روتانا خليجية"); d("dw arabia","دويتشه فيله عربية");
        d("bein sport","بي إن سبورت"); d("bein movies","بي إن موفيز"); d("bein junior","بي إن جونيور");
        d("bein sports news","بي إن سبورت نيوز");
        d("saudi","السعودية"); d("al ikhbariya","الإخبارية"); d("alikhbaria tv","الإخبارية");
        d("otv","أو تي في"); d("iraqiya","العراقية"); d("al ghadeer","الغدير"); d("al ahd","العهد");
        d("syria","سوريا"); d("addounia","الدنيا"); d("orient","أورينت"); d("orient tv","أورينت");
        d("roya tv","رؤيا"); d("roya news","رؤيا نيوز"); d("roya kids","رؤيا كيدز");
        d("ennahar","النهار"); d("echorouk","الشروق"); d("wataniya","الوطنية");
        d("arryadia","الرياضية"); d("assadissa","السادسة");
        d("almajd kids","المجد للأطفال"); d("nickelodeon","نيكلوديون"); d("nick jr","نيك جونيور");
        d("disney channel","ديزني"); d("toyor baby","طيور بيبي"); d("toyor aljanah","طيور الجنة");
        d("karameesh","كراميش"); d("baraem","براعم"); d("jeem","جيم"); d("jeem tv","جيم");
        d("makkah","مكة"); d("madina","المدينة"); d("al madina","المدينة"); d("annas","الناس");
        d("alhiwar","الحوار"); d("al hiwar","الحوار");
        d("melody aflam","ميلودي أفلام"); d("melody classic","ميلودي كلاسيك"); d("melody drama","ميلودي دراما");
        d("nat geo","ناشيونال جيوغرافيك"); d("national geographic","ناشيونال جيوغرافيك");
        d("nat geo abu dhabi","ناشيونال جيوغرافيك أبوظبي");
        d("discovery","ديسكفري"); d("animal planet","أنيمال بلانيت");
        d("al qahera","القاهرة"); d("tahrir","التحرير"); d("hona al asima","هنا العاصمة");
        d("nogoum fm","نجوم إف إم"); d("al nahar drama","النهار دراما"); d("al hayah drama","الحياة دراما");
        d("al karma tv-me","الكرمة"); d("al karma me","الكرمة"); d("alkarma middle east","الكرمة"); d("al karma middle east","الكرمة"); d("alkarma","الكرمة"); d("alhorreya","الحرية"); d("al basira","البصيرة");
    }

    private static boolean hasArabic(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x0600 && c <= 0x06FF) return true;
        }
        return false;
    }

    private static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replace("radi0", "radio").replaceAll("[\u2019'\\._/-]+", " ")
                .replaceAll("\\s+", " ").trim();
    }

    private static final java.util.regex.Pattern JUNK = java.util.regex.Pattern.compile(
            "\\b(hd|sd|fta|uhd|4k|8k|tv(?!\\s*\\d)(?<!\\d\\stv)|channel|chan|ch|sat|satellite|mpeg4|hevc|promo|main|program)\\b");

    private static String stripJunk(String s) {
        return JUNK.matcher(s).replaceAll("").replaceAll("\\s+", " ").trim();
    }

    /** Resolves one token to Arabic: direct word, or Al/El/L + stem (sun/moon letters merge naturally). */
    static String resolveToken(String tok) {
        String v = WORDS.get(tok);
        if (v != null) return v;
        String[] articles = {"al", "el", "il", "ul", "l"};
        for (String a : articles) {
            if (tok.length() > a.length() + 1 && tok.startsWith(a)) {
                String stem = tok.substring(a.length());
                v = WORDS.get(stem);
                if (v == null && stem.length() > 2 && stem.charAt(0) == stem.charAt(1)) {
                    v = WORDS.get(stem.substring(1));
                }
                if (v != null) return v.startsWith("ال") ? v : "ال" + v;
            }
        }
        if (tok.length() > 3 && tok.charAt(0) == 'a' && tok.charAt(1) == tok.charAt(2)) {
            v = WORDS.get(tok.substring(2));
            if (v != null) return v.startsWith("ال") ? v : "ال" + v;
        }
        return null;
    }

    /** Word-level rendering: every token must resolve; radio/fm hoists to the front as إذاعة. */
    private static String renderWords(String lower) {
        String cleaned = stripJunk(lower);
        if (cleaned.isEmpty()) return null;
        String[] toks = cleaned.split(" ");
        List<String> out = new ArrayList<>();
        boolean radio = false, mappedAny = false;
        for (int i = 0; i < toks.length; i++) {
            String t = toks[i];
            if (t.isEmpty()) continue;
            if (t.matches("[0-9]+")) { out.add(t); continue; }
            if (t.equals("radio") || t.equals("fm")) { radio = true; continue; }
            if (t.equals("al") || t.equals("el") || t.equals("il") || t.equals("ul")) {
                // standalone article: merge with next token (sun/moon letters kept simple: ال + stem)
                if (i + 1 >= toks.length) return null;
                String nxt = WORDS.get(toks[++i]);
                if (nxt == null) return null;
                mappedAny = true;
                out.add(nxt.startsWith("ال") ? nxt : "ال" + nxt);
                continue;
            }
            String ar = resolveToken(t);
            if (ar == null) return null;
            mappedAny = true;
            out.add(ar);
        }
        if (!mappedAny) return null;
        String joined = String.join(" ", out);
        return radio ? "إذاعة " + joined : joined;
    }


    private static String dictLookup(String lower) {
        String direct = DICT.get(lower);
        if (direct != null) return direct;
        String noTags = lower.replaceAll("\\b(hd|sd|fta|uhd|4k|8k)\\b", " ").replaceAll("\\s+", " ").trim();
        if (!noTags.equals(lower)) { String h2 = DICT.get(noTags); if (h2 != null) return h2; }
        String stripped = stripJunk(lower);
        if (!stripped.equals(lower)) {
            String hit = DICT.get(stripped);
            if (hit != null) return hit;
        }
        for (Map.Entry<String, String> e : DICT.entrySet()) {
            if (stripped.startsWith(e.getKey() + " ")) {
                String rest = stripped.substring(e.getKey().length()).trim();
                if (rest.matches("[0-9]+([ .+-][0-9A-Za-z]+)?")) {
                    return e.getValue() + " " + rest;
                }
            }
        }
        return null;
    }

    private static String splitDigits(String s) {
        return s.replaceAll("(?<=\\d)(?=[a-z])", " ").replaceAll("(?<=[a-z])(?=\\d)", " ")
                .replaceAll("\\s+", " ").trim();
    }

    /** Style taken from the user's own sample file: no hamza on alef, no TV tag, Latin brand letters kept. */
    public static boolean USER_STYLE = false;
    /** How the HD tag is written after the Arabic name. Only ASCII forms: the receiver Arabic table (ISO 8859-6) has no styled letters. */
    public static String HD_TAG = "HD";
    private static final String[][] BRANDS = {{"إم بي سي","MBC"},{"أو إس إن","OSN"},{"سي جي تي إن","CGTN"},{"إف إم","FM"},
        {"دي دبليو","DW"},{"إيه تي في","ATV"},{"سي بي سي","CBC"},{"إل بي سي","LBC"},{"بي بي سي","BBC"},{"إيه دي","AD"}};
    static String userStyle(String a) {
        for (String[] b : BRANDS) a = a.replace(b[0], b[1]);
        a = a.replaceAll("\\s*تي في(?=\\s|$)", "");
        a = a.replaceAll("[أإآٱ]", "ا");
        return a.replaceAll("\\s+", " ").trim();
    }

    public static Result arabize(String name) {
        Result r = arabizeRaw(name);
        if (r.arabic != null && name != null && java.util.regex.Pattern.compile("(?i)(^|[^A-Za-z0-9])HD($|[^A-Za-z0-9])").matcher(name).find()
                && !r.arabic.endsWith(HD_TAG)) {
            r = new Result(r.arabic + " " + HD_TAG, r.method, r.confident);
        }
        if (!USER_STYLE || r.arabic == null) return r;
        String st = userStyle(r.arabic);
        return st.isEmpty() ? r : new Result(st, r.method, r.confident);
    }

    static Result arabizeRaw(String name) {
        if (name == null) return new Result(null, Method.NONE);
        String trimmed = name.trim();
        if (trimmed.isEmpty() || hasArabic(trimmed)) return new Result(null, Method.NONE);

        String lower = norm(trimmed);
        String dictHit = dictLookup(lower);
        if (dictHit != null) return new Result(dictHit, Method.DICTIONARY);

        // digit-letter splits ("AL ARABY 2HD" -> "al araby 2 hd")
        String split = splitDigits(lower);
        if (!split.equals(lower)) {
            dictHit = dictLookup(split);
            if (dictHit != null) return new Result(dictHit, Method.DICTIONARY);
        }

        String byWords = renderWords(lower);
        if (byWords == null && !split.equals(lower)) byWords = renderWords(split);
        if (byWords != null && !byWords.equals(lower)) return new Result(byWords, Method.WORDS);

        Translit.Out t = Translit.render(lower, trimmed);
        if (t == null || t.arabic.isEmpty()) return new Result(null, Method.NONE);
        return new Result(t.arabic, Method.TRANSLITERATION, t.confident);
    }

    private static final Map<String, String> TR = new HashMap<>();
    static {
        String[][] pairs = {
            {"a", "ا"}, {"b", "ب"}, {"c", "ك"}, {"d", "د"}, {"e", "ي"}, {"f", "ف"},
            {"g", "ج"}, {"h", "ه"}, {"i", "ي"}, {"j", "ج"}, {"k", "ك"}, {"l", "ل"},
            {"m", "م"}, {"n", "ن"}, {"o", "و"}, {"p", "ب"}, {"q", "ك"}, {"r", "ر"},
            {"s", "س"}, {"t", "ت"}, {"u", "و"}, {"v", "ف"}, {"w", "و"}, {"x", "كس"},
            {"y", "ي"}, {"z", "ز"},
            {"th", "ث"}, {"sh", "ش"}, {"ch", "تش"}, {"kh", "خ"}, {"gh", "غ"}, {"ph", "ف"},
        };
        for (String[] p : pairs) TR.put(p[0], p[1]);
    }
}
