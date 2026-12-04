package chanedit;

/**
 * Identifies a file by its content (not its name) and explains in Arabic what it is,
 * whether the app can open it, and what to watch out for. Used by the "what is this
 * file" check before the user wastes time on the wrong file.
 */
public final class FileCheck {

    public static final class Info {
        public final String kind;      // sunplus, sqlite, chl, sdx, flash, zip, image, empty, unknown
        public final String label;     // short Arabic name
        public final String note;      // Arabic detail
        public final boolean openable;

        Info(String kind, String label, String note, boolean openable) {
            this.kind = kind; this.label = label; this.note = note; this.openable = openable;
        }
    }

    private FileCheck() {}

    public static Info inspect(byte[] d) {
        if (d == null || d.length == 0) return new Info("empty", "ملف فاضي", "مفيش أي بيانات جوه الملف", false);

        if (SunplusDk.looksLike(d)) {
            try {
                SunplusDk db = SunplusDk.parse(d);
                String note = "تخطيط " + db.typeName() + " • " + db.channels.size() + " قناة • "
                        + db.satellites.size() + " قمر • " + db.transponders.size() + " تردد";
                if (db.channels.isEmpty()) note += " • مفيش قنوات، يمكن الملف تالف";
                return new Info("sunplus", "ملف قنوات صن بلص (bin)", note, !db.channels.isEmpty());
            } catch (RuntimeException e) {
                return new Info("sunplus", "ملف قنوات صن بلص (تخطيط غير معروف)",
                        "شكله ملف صن بلص لكن التخطيط مش من التخطيطات المعروفة", false);
            }
        }
        if (SqliteFile.looksLike(d)) {
            return new Info("sqlite", "قاعدة بيانات SQLite (db)", "بتتفتح لو فيها جدول program_table", true);
        }
        if (ChlFile.looksLike(d)) {
            try {
                ChlFile c = ChlFile.parse(d);
                return new Info("chl", "ملف قنوات CHMax (chl)", (c.tv.size() + c.radio.size()) + " قناة", true);
            } catch (RuntimeException e) {
                return new Info("chl", "ملف CHMax (chl)", "شكله CHMax لكن مش قادر أقرأ القنوات", false);
            }
        }
        if (SdxFile.looksLike(d)) {
            try {
                SdxFile s = SdxFile.parse(d);
                return new Info("sdx", "ملف GTMedia/GX (sdx)",
                        (s.tvPrograms.size() + s.radioPrograms.size()) + " قناة • تعديل الأسماء فقط بنفس الطول", true);
            } catch (RuntimeException e) {
                return new Info("sdx", "ملف GTMedia/GX (sdx)", "مش قادر أقرأ القنوات", false);
            }
        }
        if (d.length >= 4 && (d[0] & 0xFF) == 0x50 && (d[1] & 0xFF) == 0x4B && (d[2] & 0xFF) == 0x03 && (d[3] & 0xFF) == 0x04) {
            return new Info("zip", "ملف مضغوط zip", "فك الضغط الأول، وبعدين اختار الملف اللي جوه", false);
        }
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
            return new Info("image", "صورة JPG", "دي صورة مش ملف قنوات", false);
        }
        if (d.length >= 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') {
            return new Info("image", "صورة PNG", "دي صورة مش ملف قنوات", false);
        }
        if (d.length >= 512 * 1024) {
            return new Info("flash", "ممكن يكون نسخة فلاش كاملة",
                    "الحجم " + (d.length / 1024) + " كيلوبايت وشكله مش ملف قنوات. متحطّهوش في خانة ملف القنوات", false);
        }
        return new Info("unknown", "ملف غير معروف",
                "مشفتش علامة أي صيغة معروفة. اتأكد إنه ملف القنوات اللي طلع من الريسيفر نفسه", false);
    }

    /** One-line Arabic summary, for a toast. */
    public static String shortLine(Info i) {
        return i.label + " — " + i.note;
    }
}
