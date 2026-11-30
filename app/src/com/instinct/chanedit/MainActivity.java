package com.instinct.chanedit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

import chanedit.Arabizer;
import chanedit.Categories;
import chanedit.Editor;
import chanedit.Tatweel;

/**
 * Receiver channel-file editor (Sunplus DK .bin + GTMedia/GX .sdx).
 * v11 step 1: light/dark theme, dashboard tiles, icon tool rows, undo bar, search and
 * TV/Radio/satellite/category filters. All editing logic lives in the core library.
 */
public class MainActivity extends Activity {

    private static final int REQ_OPEN = 1;
    private static final int REQ_SAVE = 2;

    // ---- theme ----
    private boolean dark;
    private int cBg, cCard, cCardEdge, cText, cDim, cAccent, cAccent2, cChip, cChipOn, cRow;
    private static final int AMBER = Color.parseColor("#F59E0B");
    private static final int RED = Color.parseColor("#EF4444");
    private static final int TEAL = Color.parseColor("#14B8A6");

    private Editor editor;
    private final List<Item> shown = new ArrayList<>();
    private ChannelAdapter adapter;
    private ListView list;
    private FrameLayout frame;
    private TextView fileLine, satBtn, catBtn, countLine;
    private TextView[] tileValue = new TextView[6];
    private TextView[] seg = new TextView[3];
    private LinearLayout welcome, dash, selBar, loadingBox;
    private TextView selCount;
    private boolean selectMode = false;
    private final java.util.Set<Integer> selected = new java.util.TreeSet<>();
    private LinearLayout undoBar;
    private TextView undoText;
    private final Handler handler = new Handler();
    private Runnable hideUndo;

    private int satFilter = -1;
    private Categories.Cat catFilter = null;
    private int kindFilter = 0;          // 0 all, 1 TV, 2 radio
    private String query = "";
    private String fileName = "";
    private List<String> satNames = new ArrayList<>();
    private final java.util.ArrayDeque<byte[]> undoStack = new java.util.ArrayDeque<>();

    private static final class Item {
        final int flatIndex;
        final Editor.ChannelView view;
        Item(int f, Editor.ChannelView v) { flatIndex = f; view = v; }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Editor.sqliteFactory = AndroidSql.factory(getCacheDir());
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dark = getSharedPreferences("ui", 0).getBoolean("dark", false);
        Categories.setOrderFromString(getSharedPreferences("ui", 0).getString("catOrder", null));
        buildUi();
    }

    private void applyColors() {
        if (dark) {
            cBg = Color.parseColor("#05081F"); cCard = 0xCC141C48; cCardEdge = 0x664F6BD8;
            cText = Color.parseColor("#F1F5F9"); cDim = Color.parseColor("#9AA8D0");
            cAccent = Color.parseColor("#7C5CFF"); cAccent2 = Color.parseColor("#4F8DFF");
            cChip = 0x331E2A66; cChipOn = Color.parseColor("#7C5CFF"); cRow = 0xCC0F1638;
        } else {
            cBg = Color.parseColor("#F3F4FB"); cCard = Color.WHITE; cCardEdge = Color.parseColor("#E4E6F5");
            cText = Color.parseColor("#1E1B4B"); cDim = Color.parseColor("#6B7280");
            cAccent = Color.parseColor("#6D28D9"); cAccent2 = Color.parseColor("#4F46E5");
            cChip = Color.parseColor("#ECEEFB"); cChipOn = Color.parseColor("#6D28D9"); cRow = Color.WHITE;
        }
    }

    // ------------------------------------------------------------------ UI build

    private void buildUi() {
        applyColors();
        frame = new FrameLayout(this);
        frame.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        frame.setBackgroundColor(cBg);
        if (dark) frame.addView(new SpaceView(this), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(12);
        root.setPadding(pad, pad, pad, dp(8));

        list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(dp(6));
        list.setClipToPadding(false);
        list.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        list.addHeaderView(buildHeader(), null, false);
        adapter = new ChannelAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            if (pos <= 0) return;
            if (selectMode) {
                int fi = shown.get(pos - 1).flatIndex;
                if (!selected.remove(fi)) selected.add(fi);
                updateSel();
            } else editSheet(pos - 1);
        });
        list.setOnItemLongClickListener((p, v, pos, id) -> {
            if (pos <= 0) return true;
            selectMode = true;
            selected.add(shown.get(pos - 1).flatIndex);
            selBar.setVisibility(View.VISIBLE);
            updateSel();
            return true;
        });
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1f));

        root.addView(buildFooter(), new LinearLayout.LayoutParams(-1, -2));
        frame.addView(root, new FrameLayout.LayoutParams(-1, -1));

        // undo bar
        undoBar = new LinearLayout(this);
        undoBar.setOrientation(LinearLayout.HORIZONTAL);
        undoBar.setGravity(Gravity.CENTER_VERTICAL);
        undoBar.setPadding(dp(16), dp(10), dp(10), dp(10));
        round(undoBar, Color.parseColor("#1F2937"), dp(14), 0);
        undoText = text("", 14, Color.WHITE, true);
        undoBar.addView(undoText, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView undoBtn = text("تراجع", 14, Color.parseColor("#A5B4FC"), true);
        undoBtn.setPadding(dp(14), dp(6), dp(14), dp(6));
        undoBtn.setOnClickListener(v -> undo());
        undoBar.addView(undoBtn);
        undoBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams ulp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        ulp.setMargins(dp(14), 0, dp(14), dp(64));
        frame.addView(undoBar, ulp);

        // loading overlay while a file is parsed
        loadingBox = new LinearLayout(this);
        loadingBox.setOrientation(LinearLayout.VERTICAL);
        loadingBox.setGravity(Gravity.CENTER);
        loadingBox.setBackgroundColor(0xB0000000);
        loadingBox.setClickable(true);
        LinearLayout lc = card();
        lc.setGravity(Gravity.CENTER_HORIZONTAL);
        lc.setPadding(dp(28), dp(24), dp(28), dp(24));
        lc.addView(new android.widget.ProgressBar(this));
        TextView lt = text("جاري تجهيز مساحة العمل...", 15, cText, true);
        lt.setPadding(0, dp(12), 0, dp(2));
        lc.addView(lt);
        lc.addView(text("بيتم قراءة الملف على موبايلك", 11, cDim, false));
        loadingBox.addView(lc, new LinearLayout.LayoutParams(-2, -2));
        loadingBox.setVisibility(View.GONE);
        frame.addView(loadingBox, new FrameLayout.LayoutParams(-1, -1));

        // multi-select bar
        selBar = new LinearLayout(this);
        selBar.setGravity(Gravity.CENTER_VERTICAL);
        selBar.setPadding(dp(14), dp(8), dp(10), dp(8));
        round(selBar, cAccent, dp(16), 0);
        selCount = text("", 14, Color.WHITE, true);
        selBar.addView(selCount, new LinearLayout.LayoutParams(0, -2, 1f));
        selBar.addView(selBtn("الكل", v -> {
            for (Item it : shown) selected.add(it.flatIndex);
            updateSel();
        }));
        selBar.addView(selBtn("🗑 حذف", v -> deleteSelected()));
        selBar.addView(selBtn("✕", v -> exitSelect()));
        selBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams slp2 = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        slp2.setMargins(dp(14), 0, dp(14), dp(64));
        frame.addView(selBar, slp2);

        setContentView(frame);
        satBtn.setText((satFilter >= 0 && satFilter < satNames.size() ? "القمر: " + satNames.get(satFilter) : "القمر: الكل") + "  ▾");
        catBtn.setText((catFilter != null ? "الفئة: " + catFilter.arabic : "الفئة: الكل") + "  ▾");
        updateHeader();
        refresh();
    }

    private View buildHeader() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);

        // ---- top bar ----
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("محرر القنوات", 24, cText, true);
        if (dark) title.setShadowLayer(dp(8), 0, 0, 0xFF5B8CFF);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(iconBtn(dark ? "☀" : "☾", false, v -> toggleTheme()));
        top.addView(iconBtn("📂", false, v -> pickOpen()));
        top.addView(iconBtn("💾", true, v -> pickSave()));
        h.addView(top);

        // ---- welcome / open-file card (shown until a file is loaded) ----
        welcome = card();
        welcome.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView logo = new TextView(this);
        logo.setText("🛰");
        logo.setTextSize(36);
        logo.setGravity(Gravity.CENTER);
        GradientDrawable lg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{cAccent2, cAccent});
        lg.setCornerRadius(dp(24));
        logo.setBackground(lg);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(84), dp(84));
        llp.setMargins(0, dp(14), 0, dp(10));
        welcome.addView(logo, llp);
        TextView wt = text("محرر قنوات الريسيفر", 22, cText, true);
        wt.setGravity(Gravity.CENTER);
        welcome.addView(wt);
        TextView ver = text("✦  الإصدار 21", 12, cAccent, true);
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(dp(14), dp(5), dp(14), dp(5));
        round(ver, cChip, dp(14), 0);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-2, -2);
        vlp.setMargins(0, dp(8), 0, dp(8));
        welcome.addView(ver, vlp);
        TextView tag = text("تعديل ملفات قنوات الرسيفر بسهولة: تعريب، كشيدة، ترتيب، تنظيف وتعديل أسماء الأقمار، وكل خطوة بتشوف نتيجتها قبل التطبيق.", 13, cDim, false);
        tag.setGravity(Gravity.CENTER);
        tag.setLineSpacing(dp(2), 1f);
        welcome.addView(tag);
        LinearLayout drop = new LinearLayout(this);
        drop.setOrientation(LinearLayout.VERTICAL);
        drop.setGravity(Gravity.CENTER);
        drop.setPadding(dp(16), dp(22), dp(16), dp(22));
        GradientDrawable dg = new GradientDrawable();
        dg.setColor(cChip);
        dg.setCornerRadius(dp(18));
        dg.setStroke(dp(2), cDim, dp(7), dp(5));
        drop.setBackground(dg);
        TextView up = text("⬆", 26, cAccent, true);
        up.setGravity(Gravity.CENTER);
        drop.addView(up);
        TextView dt = text("اضغط هنا لاختيار ملف القنوات", 16, cText, true);
        dt.setGravity(Gravity.CENTER);
        dt.setPadding(0, dp(6), 0, dp(2));
        drop.addView(dt);
        TextView ds = text("يدعم ملفات Sunplus (bin / db) وGTMedia/GX (sdx) وchl وSQLite", 11, cDim, false);
        ds.setGravity(Gravity.CENTER);
        drop.addView(ds);
        drop.setOnClickListener(v -> pickOpen());
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.setMargins(0, dp(16), 0, dp(8));
        welcome.addView(drop, dlp);
        TextView priv = text("🔒 ملفاتك بتتعالج على موبايلك بس، مبتتبعتش لأي مكان ومبتتحفظ غير لما تحفظها إنت.", 11, cDim, false);
        priv.setGravity(Gravity.CENTER);
        welcome.addView(priv);
        h.addView(welcome, cardLp(12));

        dash = new LinearLayout(this);
        dash.setOrientation(LinearLayout.VERTICAL);
        // ---- file card ----
        LinearLayout fileCard = card();
        fileLine = text("", 13, cDim, false);
        fileLine.setLineSpacing(dp(2), 1f);
        fileCard.addView(fileLine);
        fileCard.addView(text("الملف بيتعالج على الموبايل بس ومبيتبعتش لأي مكان", 11, cDim, false));
        dash.addView(fileCard, cardLp(10));

        // ---- stat tiles (2 columns) ----
        String[] labels = {"التلفزيون", "الراديو", "المفضلة", "المقفلة", "الأقمار", "الإجمالي"};
        String[] icons = {"📺", "📻", "⭐", "🔒", "🛰", "∑"};
        int[] colors = {0xFF6366F1, 0xFFC026D3, 0xFFF59E0B, 0xFFEF4444, 0xFFEC4899, 0xFF14B8A6};
        for (int r = 0; r < 3; r++) {
            LinearLayout row = new LinearLayout(this);
            for (int c = 0; c < 2; c++) {
                int i = r * 2 + c;
                LinearLayout t = card();
                t.setOrientation(LinearLayout.HORIZONTAL);
                t.setGravity(Gravity.CENTER_VERTICAL);
                t.addView(iconSquare(icons[i], colors[i]));
                LinearLayout tx = new LinearLayout(this);
                tx.setOrientation(LinearLayout.VERTICAL);
                tx.setPadding(dp(10), 0, 0, 0);
                tx.addView(text(labels[i], 11, cDim, false));
                tileValue[i] = text("—", 20, cText, true);
                tx.addView(tileValue[i]);
                t.addView(tx);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                lp.setMargins(dp(c == 0 ? 0 : 3), dp(3), dp(c == 0 ? 3 : 0), dp(3));
                row.addView(t, lp);
            }
            dash.addView(row);
        }

        // ---- tools card ----
        LinearLayout tools = card();
        tools.addView(text("أدوات التعديل", 17, cText, true));
        tools.addView(toolRow("ع", 0xFF8B5CF6, "تعريب الأسماء المعروفة", "قاموس + كلمات، بدون تخمين", v -> arabize(false)));
        tools.addView(toolRow("ـ", 0xFF06B6D4, "توحيد الأطوال (كشيدة)", "يمط الأسماء العربية بدون آخر حرف", v -> stretchAll()));
        tools.addView(toolRow("🧹", 0xFFEF4444, "تنظيف قنوات التجربة", "TEST / Service / CH-xxxx وغيرها", v -> deleteTests()));
        tools.addView(toolRow("☰", 0xFFDB2777, "ترتيب حسب الفئة", "قرآن، أخبار، رياضة، أطفال، أفلام...", v -> sortByCategory()));
        tools.addView(toolRow("✎", 0xFF0D9488, "تعديل اسم قمر", "اكتب أي اسم (لحد 18 حرف)", v -> pickSatToRename()));
        tools.addView(toolRow("🛰", 0xFF7C3AED, "تعريب أسماء الأقمار", "Nilesat 7W ← نايل سات 7غ", v -> arabizeSats()));
        tools.addView(toolRow("HD", 0xFF0EA5E9, "شكل علامة HD", "الحالي: " + Arabizer.HD_TAG + " (بتتكتب بعد الاسم)", v -> chooseHdTag()));
        tools.addView(toolRow("⚠", 0xFFF97316, "تعريب ذكي (بالنطق)", "قاموس + قراءة صوتية، والتخمين غير معلّم", v -> arabize(true)));
        dash.addView(tools, cardLp(6));

        // ---- filter card ----
        LinearLayout fc = card();
        LinearLayout segRow = new LinearLayout(this);
        String[] sl = {"الكل", "تلفزيون", "راديو"};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            seg[i] = text(sl[i], 13, cText, true);
            seg[i].setGravity(Gravity.CENTER);
            seg[i].setPadding(0, dp(9), 0, dp(9));
            seg[i].setOnClickListener(v -> { kindFilter = k; updateSeg(); refresh(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
            segRow.addView(seg[i], lp);
        }
        fc.addView(segRow);
        updateSeg();
        LinearLayout dd = new LinearLayout(this);
        satBtn = dropdown("القمر: الكل", v -> pickSatellite());
        catBtn = dropdown("الفئة: الكل", v -> pickCategory());
        LinearLayout.LayoutParams d1 = new LinearLayout.LayoutParams(0, -2, 1f);
        d1.setMargins(dp(2), dp(8), dp(2), 0);
        dd.addView(satBtn, d1);
        dd.addView(catBtn, d1);
        fc.addView(dd);
        EditText search = new EditText(this);
        search.setHint("🔍 ابحث باسم القناة");
        search.setHintTextColor(cDim);
        search.setTextColor(cText);
        search.setTextSize(14);
        search.setSingleLine(true);
        search.setText(query);
        search.setPadding(dp(14), dp(10), dp(14), dp(10));
        round(search, cChip, dp(12), 0);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) { query = e.toString().trim(); refresh(); }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.setMargins(dp(2), dp(8), dp(2), 0);
        fc.addView(search, slp);
        dash.addView(fc, cardLp(6));

        countLine = text("", 12, cDim, false);
        countLine.setPadding(dp(4), dp(8), dp(4), dp(4));
        dash.addView(countLine);
        h.addView(dash);
        return h;
    }

    private View buildFooter() {
        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(6), 0, 0);
        TextView credit = text("Developed by Abo Anas", 13, dark ? 0xFFBFD0FF : cAccent, true);
        if (dark) credit.setShadowLayer(dp(4), 0, 0, 0xFF5B8CFF);
        foot.addView(credit);
        foot.addView(socialIcon(SocialIcon.WHATSAPP, "https://wa.me/201555619244"));
        return foot;
    }

    // ---- small view helpers ----

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private void round(View v, int color, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        if (stroke != 0) g.setStroke(dp(1), stroke);
        v.setBackground(g);
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        round(c, cCard, dp(18), cCardEdge);
        if (!dark) c.setElevation(dp(2));
        return c;
    }

    private LinearLayout.LayoutParams cardLp(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(topDp), 0, dp(3));
        return lp;
    }

    private TextView iconSquare(String glyph, int color) {
        TextView t = new TextView(this);
        t.setText(glyph);
        t.setTextSize(17);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        round(t, (color & 0x00FFFFFF) | 0x26000000, dp(12), 0);
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(42), dp(42)));
        return t;
    }

    private View iconBtn(String glyph, boolean primary, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(glyph);
        t.setTextSize(18);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(primary ? Color.WHITE : cText);
        GradientDrawable g = primary
                ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{cAccent, cAccent2})
                : new GradientDrawable();
        if (!primary) { g.setColor(cChip); }
        g.setCornerRadius(dp(14));
        t.setBackground(g);
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
        lp.setMargins(dp(4), 0, 0, 0);
        t.setLayoutParams(lp);
        return t;
    }

    private View toolRow(String glyph, int color, String title, String sub, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(10), dp(9), dp(10), dp(9));
        round(r, cChip, dp(14), 0);
        r.addView(iconSquare(glyph, color));
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(dp(12), 0, 0, 0);
        tx.addView(text(title, 14, cText, true));
        tx.addView(text(sub, 11, cDim, false));
        r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(text("‹", 22, cDim, true));
        r.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(8), 0, 0);
        r.setLayoutParams(lp);
        return r;
    }

    private TextView dropdown(String label, View.OnClickListener l) {
        TextView t = text(label + "  ▾", 13, cText, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(11), dp(8), dp(11));
        t.setSingleLine(true);
        round(t, cChip, dp(12), 0);
        t.setOnClickListener(l);
        return t;
    }

    private void updateSeg() {
        for (int i = 0; i < 3; i++) {
            boolean on = i == kindFilter;
            seg[i].setTextColor(on ? Color.WHITE : cText);
            round(seg[i], on ? cChipOn : cChip, dp(12), 0);
        }
    }

    private void toggleTheme() {
        dark = !dark;
        selectMode = false;
        selected.clear();
        getSharedPreferences("ui", 0).edit().putBoolean("dark", dark).apply();
        buildUi();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private View socialIcon(int kind, final String url) {
        SocialIcon ic = new SocialIcon(this, kind);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(40), dp(40));
        lp.setMargins(dp(10), 0, 0, 0);
        ic.setLayoutParams(lp);
        ic.setContentDescription("WhatsApp");
        ic.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception e) {
                toast("مفيش تطبيق يفتح اللينك ده");
            }
        });
        return ic;
    }

    // ------------------------------------------------------------------ state

    private void updateHeader() {
        welcome.setVisibility(editor == null ? View.VISIBLE : View.GONE);
        dash.setVisibility(editor == null ? View.GONE : View.VISIBLE);
        if (editor == null) {
            for (TextView t : tileValue) t.setText("—");
            return;
        }
        int tv = 0, radio = 0, fav = 0, lock = 0;
        for (Editor.ChannelView c : editor.channels()) {
            if ("Radio".equals(c.getKind())) radio++; else tv++;
            if (c.isFavourite()) fav++;
            if (c.isScrambled()) lock++;
        }
        tileValue[0].setText(String.valueOf(tv));
        tileValue[1].setText(String.valueOf(radio));
        tileValue[2].setText(editor.supportsFavourites() ? String.valueOf(fav) : "؟");
        tileValue[3].setText(String.valueOf(lock));
        tileValue[4].setText(String.valueOf(satNames.size()));
        tileValue[5].setText(String.valueOf(tv + radio));
        fileLine.setText((fileName.isEmpty() ? "" : fileName + "\n") + "الصيغة: " + editor.getFormatName()
                + "\nاضغط على قناة لتعديلها • اضغط مطولاً لتحديد أكتر من قناة");
    }

    /** Manual ordering: move the channel at list position pos one step up/down among the rows shown. */
    private void moveRow(int pos, int dir) {
        if (editor == null || pos < 0 || pos >= shown.size()) return;
        int np = pos + dir;
        if (np < 0 || np >= shown.size()) { toast(dir < 0 ? "دي أول قناة في العرض" : "دي آخر قناة في العرض"); return; }
        final int from = shown.get(pos).flatIndex, to = shown.get(np).flatIndex;
        if ("Radio".equals(shown.get(pos).view.getKind()) != "Radio".equals(shown.get(np).view.getKind())) {
            toast("التلفزيون والإذاعة كل واحد في مجموعته"); return;
        }
        View first = list.getChildAt(0);
        final int firstPos = list.getFirstVisiblePosition();
        final int top = first == null ? 0 : first.getTop();
        undoStack.push(editor.save());
        while (undoStack.size() > 5) undoStack.removeLast();
        if (!editor.moveChannel(from, to)) { undoStack.pop(); return; }
        refresh();
        list.setSelectionFromTop(firstPos, top);
        showUndo("اتنقلت القناة " + (dir < 0 ? "لفوق" : "لتحت") + " ↕");
    }

    private void refresh() {
        shown.clear();
        if (editor != null) {
            List<Editor.ChannelView> all = editor.channels();
            String q = query.toLowerCase();
            for (int i = 0; i < all.size(); i++) {
                Editor.ChannelView c = all.get(i);
                if (kindFilter == 1 && "Radio".equals(c.getKind())) continue;
                if (kindFilter == 2 && !"Radio".equals(c.getKind())) continue;
                if (satFilter >= 0 && editor.satelliteOfChannel(i) != satFilter) continue;
                if (catFilter != null && Categories.detect(c.getName()) != catFilter) continue;
                if (!q.isEmpty() && !c.getName().toLowerCase().contains(q)
                        && !c.getName().replace("ـ", "").toLowerCase().contains(q)) continue;
                shown.add(new Item(i, c));
            }
            updateHeader();
            countLine.setText("القنوات المعروضة: " + shown.size() + " من " + editor.channelCount());
        } else {
            countLine.setText("");
        }
        adapter.notifyDataSetChanged();
    }

    // ------------------------------------------------------------------ undo

    /** Runs a change after saving a snapshot, then offers an undo bar. */
    private void mutate(String message, Runnable op) {
        undoStack.push(editor.save());
        while (undoStack.size() > 5) undoStack.removeLast();
        op.run();
        refresh();
        showUndo(message);
    }

    private void showUndo(String msg) {
        undoText.setText(msg);
        undoBar.setVisibility(View.VISIBLE);
        if (hideUndo != null) handler.removeCallbacks(hideUndo);
        hideUndo = () -> undoBar.setVisibility(View.GONE);
        handler.postDelayed(hideUndo, 7000);
    }

    private void undo() {
        if (undoStack.isEmpty()) { undoBar.setVisibility(View.GONE); return; }
        editor = Editor.open(undoStack.pop());
        satNames = editor.satelliteNames();
        satFilter = -1;
        satBtn.setText("القمر: الكل  ▾");
        refresh();
        showUndo("اتلغى آخر تعديل ↩");
    }

    // ------------------------------------------------------------------ file handling

    private void pickOpen() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_OPEN);
    }

    private void pickSave() {
        if (editor == null) { toast("افتح ملف الأول"); return; }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/octet-stream");
        i.putExtra(Intent.EXTRA_TITLE, (editor.getFormatName().startsWith("CHL") ? "channels_edited.chl" : "channels_edited.bin"));
        startActivityForResult(i, REQ_SAVE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        if (requestCode == REQ_OPEN) openFile(data.getData());
        else if (requestCode == REQ_SAVE) saveFile(data.getData());
    }

    private void openFile(final Uri uri) {
        loadingBox.setVisibility(View.VISIBLE);
        new Thread(() -> {
            Editor ed = null;
            String err = null;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] tmp = new byte[65536];
                int n;
                while ((n = in.read(tmp)) > 0) buf.write(tmp, 0, n);
                ed = Editor.open(buf.toByteArray());
            } catch (Exception e) {
                err = String.valueOf(e.getMessage());
            }
            final Editor fed = ed;
            final String ferr = err;
            runOnUiThread(() -> {
                loadingBox.setVisibility(View.GONE);
                if (fed == null) { toast("الملف ده مش مدعوم لسه: " + ferr); return; }
                editor = fed;
                undoStack.clear();
                exitSelect();
                satNames = editor.satelliteNames();
                satFilter = -1;
                catFilter = null;
                kindFilter = 0;
                updateSeg();
                String fn = uri.getLastPathSegment() == null ? "" : uri.getLastPathSegment();
                if (fn.contains("/")) fn = fn.substring(fn.lastIndexOf('/') + 1);
                fileName = fn;
                satBtn.setText("القمر: الكل  ▾");
                catBtn.setText("الفئة: الكل  ▾");
                refresh();
            });
        }).start();
    }

    private void saveFile(Uri uri) {
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            out.write(editor.save());
            toast("اتحفظ ✅ انسخ الملف على فلاشة وحمّله في الرسيفر من قائمة Upgrade");
        } catch (Exception e) {
            toast("مشكلة في الحفظ: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ filters

    private void pickSatellite() {
        if (editor == null) { toast("افتح ملف الأول"); return; }
        List<String> labels = new ArrayList<>();
        labels.add("كل الأقمار (" + editor.channelCount() + ")");
        int[] counts = new int[satNames.size()];
        for (int i = 0; i < editor.channelCount(); i++) {
            int s = editor.satelliteOfChannel(i);
            if (s >= 0 && s < counts.length) counts[s]++;
        }
        for (int i = 0; i < satNames.size(); i++) {
            labels.add(satNames.get(i) + " (" + counts[i] + ")");
        }
        new AlertDialog.Builder(this)
                .setTitle("اختار القمر")
                .setItems(labels.toArray(new String[0]), (d, which) -> {
                    satFilter = which - 1;
                    satBtn.setText((which == 0 ? "القمر: الكل" : "القمر: " + satNames.get(which - 1)) + "  ▾");
                    refresh();
                })
                .show();
    }

    private void pickSatToRename() {
        if (editor == null) { toast("افتح ملف الأول"); return; }
        final List<String> names = editor.satelliteNames();
        String[] labels = new String[names.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = (i + 1) + ".  " + names.get(i);
        new AlertDialog.Builder(this)
                .setTitle("اختار القمر اللي عايز تغير اسمه")
                .setItems(labels, (d, which) -> renameSat(which))
                .show();
    }

    private void renameSat(final int idx) {
        final EditText input = new EditText(this);
        input.setText(editor.satelliteNames().get(idx).replace("\u0640", ""));
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this)
                .setTitle("اسم القمر (لحد " + Editor.SAT_NAME_MAX + " حرف)")
                .setView(input)
                .setPositiveButton("حفظ", (d, w) -> mutate("اتغير اسم القمر ✔", () -> {
                    editor.setSatelliteName(idx, input.getText().toString());
                    afterSatChange();
                }))
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void chooseHdTag() {
        final String[] tags = {"HD", "[HD]", "(HD)", "*HD*"};
        final String[] labels = {"HD  (عادي، مضمون)", "[HD]  (بين أقواس مربعة)", "(HD)  (بين أقواس)", "*HD*  (بين نجمتين)"};
        new AlertDialog.Builder(this)
                .setTitle("شكل علامة HD بعد الاسم")
                .setItems(labels, (d, which) -> { Arabizer.HD_TAG = tags[which]; toast("علامة HD هتتكتب: " + tags[which]); })
                .show();
    }

    private void arabizeSats() {
        if (editor == null) { toast("افتح ملف الأول"); return; }
        final int[] n = {0};
        mutate("اتعربت أسماء الأقمار", () -> {
            n[0] = editor.arabizeSatellites();
            afterSatChange();
        });
        if (n[0] == 0) { undoStack.pop(); undoBar.setVisibility(View.GONE); toast("مفيش أسماء أقمار إنجليزي معروفة للتعريب"); }
        else undoText.setText("اتعرّب " + n[0] + " قمر 🛰");
    }

    private void afterSatChange() {
        satNames = editor.satelliteNames();
        satFilter = -1;
        satBtn.setText("القمر: الكل  ▾");
    }

    private void pickCategory() {
        if (editor == null) { toast("افتح ملف الأول"); return; }
        final List<Categories.Cat> present = new ArrayList<>();
        for (Categories.Cat c : Categories.ORDER) present.add(c);
        List<String> labels = new ArrayList<>();
        labels.add("كل الفئات");
        for (Categories.Cat c : present) labels.add(c.arabic);
        new AlertDialog.Builder(this)
                .setTitle("اختار الفئة")
                .setItems(labels.toArray(new String[0]), (d, which) -> {
                    catFilter = which == 0 ? null : present.get(which - 1);
                    catBtn.setText((which == 0 ? "الفئة: الكل" : "الفئة: " + catFilter.arabic) + "  ▾");
                    refresh();
                })
                .show();
    }

    // ------------------------------------------------------------------ edit tools

    // ---- preview-before-apply tools ----

    private void deleteTests() {
        if (editor == null) { toast("افتح ملف الأول"); return; }
        final List<Integer> idx = editor.findTestChannels();
        if (idx.isEmpty()) { toast("مفيش قنوات تجربة 👌"); return; }
        List<Editor.ChannelView> all = editor.channels();
        List<String> l1 = new ArrayList<>(), l2 = new ArrayList<>();
        for (int i : idx) {
            String n = all.get(i).getName();
            l1.add(n.isEmpty() ? "(بدون اسم)" : n);
            int sat = editor.satelliteOfChannel(i);
            l2.add(sat >= 0 && sat < satNames.size() ? satNames.get(sat).replace("\u0640", "") : "");
        }
        showSheet("تنظيف قنوات التجربة", "لقيت " + idx.size() + " قناة شكلها تجربة. شيل العلامة من أي قناة عايز تسيبها.",
                l1, l2, false, "احذف المحدد", RED, sel -> {
                    final List<Integer> del = new ArrayList<>();
                    for (int i = 0; i < sel.length; i++) if (sel[i]) del.add(idx.get(i));
                    if (del.isEmpty()) return;
                    mutate("اتحذفت " + del.size() + " قناة تجريبية 🗑", () -> editor.deleteChannels(del));
                });
    }

    private void arabize(boolean experimental) {
        if (editor == null) { toast("افتح ملف الأول"); return; }
        final List<Editor.Change> ch = editor.previewArabize(experimental);
        if (ch.isEmpty()) { toast("مفيش أسماء محتاجة تعريب"); return; }
        int unsure = 0;
        nextInitSel = new boolean[ch.size()];
        for (int i = 0; i < ch.size(); i++) { nextInitSel[i] = ch.get(i).confident; if (!ch.get(i).confident) unsure++; }
        showChangeSheet(experimental ? "تعريب ذكي (نطق الاسم)" : "تعريب الأسماء المعروفة",
                "هيتغير " + ch.size() + " اسم" + (unsure > 0 ? ". منهم " + unsure + " تخمين بالنطق (غير معلّم، راجعهم وعلّم اللي عاجبك)." : ". كلها من القاموس أو كلمات معروفة."),
                ch, "طبّق التعريب", "اتعربت %d قناة ✅");
    }

    private void stretchAll() {
        if (editor == null) { toast("افتح ملف الأول"); return; }
        final List<Editor.Change> ch = editor.previewStretch();
        if (ch.isEmpty()) { toast("كل الأسماء العربية متظبطة أصلاً"); return; }
        showChangeSheet("توحيد الأطوال (كشيدة)",
                "هيتعدّل " + ch.size() + " اسم. الكشيدة جوه الكلمات بس، مش بعد آخر حرف، والحد 40 حرف.",
                ch, "طبّق الكشيدة", "اتعدّلت %d قناة بالكشيدة");
    }

    private void showChangeSheet(String title, String summary, final List<Editor.Change> ch,
                                 String applyLabel, final String doneFmt) {
        List<String> l1 = new ArrayList<>(), l2 = new ArrayList<>();
        for (Editor.Change c : ch) { l1.add(c.newName); l2.add(c.oldName.replace("\u0640", "")); }
        showSheet(title, summary, l1, l2, true, applyLabel, cAccent, sel -> {
            final List<Editor.Change> pick = new ArrayList<>();
            for (int i = 0; i < sel.length; i++) if (sel[i]) pick.add(ch.get(i));
            if (pick.isEmpty()) return;
            mutate(String.format(doneFmt, pick.size()), () -> editor.applyChanges(pick));
        });
    }

    private void sortByCategory() {
        if (editor == null) { toast("افتح ملف الأول"); return; }
        final int[] cnt = new int[Categories.Cat.values().length];
        int radio = 0;
        for (Editor.ChannelView c : editor.channels()) {
            if ("Radio".equals(c.getKind())) { radio++; continue; }
            cnt[Categories.detect(c.getName()).ordinal()]++;
        }
        final int radioN = radio;
        final android.app.Dialog dlg = new android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(14), dp(14), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(dark ? Color.parseColor("#10173F") : Color.WHITE);
        g.setCornerRadii(new float[]{dp(24), dp(24), dp(24), dp(24), 0, 0, 0, 0});
        box.setBackground(g);
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(text("ترتيب حسب الفئة", 19, cText, true), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = text("✕", 18, cDim, true);
        close.setPadding(dp(10), dp(4), dp(10), dp(4));
        close.setOnClickListener(v -> dlg.dismiss());
        head.addView(close);
        box.addView(head);
        TextView sum = text("رتّب الفئات بالأسهم ▲▼ زي ما تحب، وبعدين دوس \"رتّب القنوات\". الترتيب بيتحفظ. القنوات جوه كل فئة بتفضل بترتيبها، والتصنيف حسب كلمات الاسم (تقريبي).", 12, cDim, false);
        sum.setPadding(0, dp(4), 0, dp(8));
        box.addView(sum);
        final LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            col.removeAllViews();
            for (int i = 0; i < Categories.ORDER.length; i++) {
                final int pos = i;
                final Categories.Cat cat = Categories.ORDER[i];
                LinearLayout r = new LinearLayout(this);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(dp(12), dp(6), dp(8), dp(6));
                round(r, cChip, dp(12), 0);
                LinearLayout tx = new LinearLayout(this);
                tx.setOrientation(LinearLayout.VERTICAL);
                tx.addView(text((i + 1) + ".  " + cat.arabic, 15, cText, true));
                tx.addView(text(cnt[cat.ordinal()] + " قناة", 11, cDim, false));
                r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView up = text("▲", 17, pos == 0 ? cDim : cAccent, true);
                TextView dn = text("▼", 17, pos == Categories.ORDER.length - 1 ? cDim : cAccent, true);
                for (TextView t : new TextView[]{up, dn}) {
                    t.setGravity(Gravity.CENTER);
                    t.setPadding(dp(14), dp(8), dp(14), dp(8));
                }
                up.setOnClickListener(v -> moveCat(pos, -1, rebuild[0]));
                dn.setOnClickListener(v -> moveCat(pos, 1, rebuild[0]));
                r.addView(up);
                r.addView(dn);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(0, dp(3), 0, dp(3));
                col.addView(r, lp);
            }
            LinearLayout rr = new LinearLayout(this);
            rr.setGravity(Gravity.CENTER_VERTICAL);
            rr.setPadding(dp(14), dp(10), dp(14), dp(10));
            round(rr, cChip, dp(12), 0);
            rr.addView(text("الإذاعات", 15, cText, true), new LinearLayout.LayoutParams(0, -2, 1f));
            rr.addView(text(radioN + " إذاعة (في الآخر)", 12, cDim, false));
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(-1, -2);
            lp2.setMargins(0, dp(3), 0, dp(3));
            col.addView(rr, lp2);
        };
        rebuild[0].run();
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(col);
        LinearLayout.LayoutParams svp = new LinearLayout.LayoutParams(-1, 0, 1f);
        svp.setMargins(0, dp(4), 0, dp(8));
        box.addView(sv, svp);
        TextView reset = chip("رجّع الترتيب الافتراضي");
        reset.setOnClickListener(v -> {
            Categories.setOrder(Categories.DEFAULT_ORDER.clone());
            getSharedPreferences("ui", 0).edit().putString("catOrder", Categories.orderToString()).apply();
            rebuild[0].run();
        });
        box.addView(reset, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout btns = new LinearLayout(this);
        TextView applyBtn = text("رتّب القنوات", 15, Color.WHITE, true);
        applyBtn.setGravity(Gravity.CENTER);
        round(applyBtn, cAccent, dp(14), 0);
        applyBtn.setPadding(0, dp(13), 0, dp(13));
        applyBtn.setOnClickListener(v -> {
            dlg.dismiss();
            mutate("اترتبت القنوات حسب الفئة ✅", () -> editor.sortByCategory());
        });
        btns.addView(applyBtn, new LinearLayout.LayoutParams(0, -2, 2f));
        TextView cancel = text("إلغاء", 15, cText, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, dp(13), 0, dp(13));
        round(cancel, cChip, dp(14), 0);
        cancel.setOnClickListener(v -> dlg.dismiss());
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
        cl.setMargins(dp(8), 0, 0, 0);
        btns.addView(cancel, cl);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.setMargins(0, dp(8), 0, 0);
        box.addView(btns, bp);
        FrameLayout wrap = new FrameLayout(this);
        wrap.setBackgroundColor(0x99000000);
        wrap.setOnClickListener(v -> dlg.dismiss());
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.86f), Gravity.BOTTOM);
        box.setClickable(true);
        wrap.addView(box, bl);
        dlg.setContentView(wrap);
        dlg.getWindow().setLayout(-1, -1);
        dlg.show();
    }

    private void moveCat(int pos, int dir, Runnable refresh) {
        int to = pos + dir;
        if (to < 0 || to >= Categories.ORDER.length) return;
        Categories.Cat[] o = Categories.ORDER.clone();
        Categories.Cat t = o[pos]; o[pos] = o[to]; o[to] = t;
        Categories.setOrder(o);
        getSharedPreferences("ui", 0).edit().putString("catOrder", Categories.orderToString()).apply();
        refresh.run();
    }

    private boolean[] nextInitSel;

    interface SheetApply { void apply(boolean[] selected); }

    private void showSheet(String title, String summary, List<String> l1, List<String> l2, boolean arrow,
                           String applyLabel, int applyColor, SheetApply onApply) {
        showSheet(title, summary, l1, l2, arrow, applyLabel, applyColor, onApply, false);
    }

    /** Bottom sheet: summary + per-row checkboxes (unless infoOnly) + apply/cancel. Nothing changes until apply. */
    private void showSheet(String title, final String summary, final List<String> l1, final List<String> l2,
                           final boolean arrow, String applyLabel, int applyColor,
                           final SheetApply onApply, final boolean infoOnly) {
        final android.app.Dialog dlg = new android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        final boolean[] sel = new boolean[l1.size()];
        java.util.Arrays.fill(sel, true);
        if (nextInitSel != null && nextInitSel.length == sel.length) { System.arraycopy(nextInitSel, 0, sel, 0, sel.length); }
        nextInitSel = null;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(14), dp(14), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(dark ? Color.parseColor("#10173F") : Color.WHITE);
        g.setCornerRadii(new float[]{dp(24), dp(24), dp(24), dp(24), 0, 0, 0, 0});
        box.setBackground(g);

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(text(title, 19, cText, true), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = text("✕", 18, cDim, true);
        close.setPadding(dp(10), dp(4), dp(10), dp(4));
        close.setOnClickListener(v -> dlg.dismiss());
        head.addView(close);
        box.addView(head);

        TextView sum = text(summary, 12, cDim, false);
        sum.setPadding(0, dp(4), 0, dp(8));
        box.addView(sum);

        final TextView applyBtn = text("", 15, Color.WHITE, true);
        applyBtn.setGravity(Gravity.CENTER);
        final String baseLabel = applyLabel;
        final Runnable refreshApply = () -> {
            int n = 0;
            for (boolean b : sel) if (b) n++;
            applyBtn.setText(infoOnly ? baseLabel : baseLabel + " (" + n + ")");
            applyBtn.setAlpha(n == 0 && !infoOnly ? 0.4f : 1f);
        };

        if (!infoOnly) {
            LinearLayout bar = new LinearLayout(this);
            TextView all = chip("تحديد الكل"), none = chip("إلغاء التحديد");
            bar.addView(all, new LinearLayout.LayoutParams(0, -2, 1f));
            LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(0, -2, 1f);
            nl.setMargins(dp(8), 0, 0, 0);
            bar.addView(none, nl);
            box.addView(bar);
            final ListView lv = new ListView(this);
            lv.setDivider(null);
            lv.setDividerHeight(dp(5));
            final BaseAdapter ad = new BaseAdapter() {
                public int getCount() { return l1.size(); }
                public Object getItem(int i) { return i; }
                public long getItemId(int i) { return i; }
                public View getView(final int i, View cv, ViewGroup p) {
                    LinearLayout r = new LinearLayout(MainActivity.this);
                    r.setGravity(Gravity.CENTER_VERTICAL);
                    r.setPadding(dp(10), dp(8), dp(10), dp(8));
                    round(r, cChip, dp(12), 0);
                    TextView ck = text(sel[i] ? "☑" : "☐", 22, sel[i] ? cAccent : cDim, true);
                    r.addView(ck, new LinearLayout.LayoutParams(dp(34), -2));
                    LinearLayout tx = new LinearLayout(MainActivity.this);
                    tx.setOrientation(LinearLayout.VERTICAL);
                    TextView a = text(l1.get(i), 15, cText, true);
                    a.setSingleLine(true);
                    tx.addView(a);
                    if (l2.get(i).length() > 0) {
                        TextView b = text((arrow ? "كان: " : "") + l2.get(i), 11, cDim, false);
                        b.setSingleLine(true);
                        tx.addView(b);
                    }
                    r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
                    return r;
                }
            };
            lv.setAdapter(ad);
            lv.setOnItemClickListener((pp, v, pos, id) -> { sel[pos] = !sel[pos]; ad.notifyDataSetChanged(); refreshApply.run(); });
            all.setOnClickListener(v -> { java.util.Arrays.fill(sel, true); ad.notifyDataSetChanged(); refreshApply.run(); });
            none.setOnClickListener(v -> { java.util.Arrays.fill(sel, false); ad.notifyDataSetChanged(); refreshApply.run(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1f);
            lp.setMargins(0, dp(8), 0, dp(8));
            box.addView(lv, lp);
        } else {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            for (int i = 0; i < l1.size(); i++) {
                LinearLayout r = new LinearLayout(this);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(dp(14), dp(10), dp(14), dp(10));
                round(r, cChip, dp(12), 0);
                r.addView(text(l1.get(i), 15, cText, true), new LinearLayout.LayoutParams(0, -2, 1f));
                r.addView(text(l2.get(i), 13, cDim, false));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(0, dp(3), 0, dp(3));
                col.addView(r, lp);
            }
            android.widget.ScrollView sv = new android.widget.ScrollView(this);
            sv.addView(col);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1f);
            lp.setMargins(0, dp(4), 0, dp(8));
            box.addView(sv, lp);
        }

        LinearLayout btns = new LinearLayout(this);
        round(applyBtn, applyColor, dp(14), 0);
        applyBtn.setPadding(0, dp(13), 0, dp(13));
        applyBtn.setOnClickListener(v -> {
            int n = 0;
            for (boolean b : sel) if (b) n++;
            if (n == 0 && !infoOnly) return;
            dlg.dismiss();
            onApply.apply(sel);
        });
        btns.addView(applyBtn, new LinearLayout.LayoutParams(0, -2, 2f));
        TextView cancel = text("إلغاء", 15, cText, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, dp(13), 0, dp(13));
        round(cancel, cChip, dp(14), 0);
        cancel.setOnClickListener(v -> dlg.dismiss());
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
        cl.setMargins(dp(8), 0, 0, 0);
        btns.addView(cancel, cl);
        box.addView(btns);
        refreshApply.run();

        FrameLayout wrap = new FrameLayout(this);
        wrap.setBackgroundColor(0x99000000);
        wrap.setOnClickListener(v -> dlg.dismiss());
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.82f), Gravity.BOTTOM);
        box.setClickable(true);
        wrap.addView(box, bl);
        dlg.setContentView(wrap);
        dlg.getWindow().setLayout(-1, -1);
        dlg.show();
    }

    private TextView selBtn(String t, View.OnClickListener l) {
        TextView b = text(t, 14, Color.WHITE, true);
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        b.setOnClickListener(l);
        return b;
    }

    private void updateSel() {
        selCount.setText("المحدد: " + selected.size());
        adapter.notifyDataSetChanged();
    }

    private void exitSelect() {
        selectMode = false;
        selected.clear();
        if (selBar != null) selBar.setVisibility(View.GONE);
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void deleteSelected() {
        if (selected.isEmpty()) { toast("حدد قنوات الأول"); return; }
        final List<Integer> del = new ArrayList<>(selected);
        new AlertDialog.Builder(this)
                .setTitle("حذف " + del.size() + " قناة؟")
                .setMessage("تقدر تتراجع بعدها.")
                .setPositiveButton("احذف", (d, w) -> {
                    exitSelect();
                    mutate("اتحذفت " + del.size() + " قناة 🗑", () -> editor.deleteChannels(del));
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    @Override
    public void onBackPressed() {
        if (selectMode) exitSelect(); else super.onBackPressed();
    }

    private TextView chip(String t) {
        TextView c = text(t, 13, cAccent, true);
        c.setGravity(Gravity.CENTER);
        c.setPadding(0, dp(9), 0, dp(9));
        round(c, cChip, dp(12), 0);
        return c;
    }

    private static final String[] FAV_LABELS = {"أخبار", "علوم", "رياضة", "أفلام", "أطفال", "موسيقى", "أزياء", "مال"};

    /** Channel edit sheet: name + favourite groups + delete. */
    private void editSheet(final int position) {
        final Item item = shown.get(position);
        final Editor.ChannelView c = item.view;
        final android.app.Dialog dlg = new android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(16), dp(16), dp(16), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setColor(dark ? Color.parseColor("#10173F") : Color.WHITE);
        g.setCornerRadii(new float[]{dp(24), dp(24), dp(24), dp(24), 0, 0, 0, 0});
        box.setBackground(g);
        box.setClickable(true);

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(text("تعديل القناة", 19, cText, true), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = text("✕", 18, cDim, true);
        close.setPadding(dp(10), dp(4), dp(10), dp(4));
        close.setOnClickListener(v -> dlg.dismiss());
        head.addView(close);
        box.addView(head);

        int sat = editor.satelliteOfChannel(item.flatIndex);
        String info = ("Radio".equals(c.getKind()) ? "إذاعة" : "تلفزيون")
                + (sat >= 0 && sat < satNames.size() ? "  •  " + satNames.get(sat).replace("\u0640", "") : "")
                + (c.isScrambled() ? "  •  مشفرة" : "");
        TextView inf = text(info, 12, cDim, false);
        inf.setPadding(0, dp(4), 0, dp(10));
        box.addView(inf);

        box.addView(text("اسم القناة", 12, cDim, true));
        final EditText input = new EditText(this);
        input.setText(c.getName());
        input.setTextColor(cText);
        input.setTextSize(16);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setPadding(dp(14), dp(10), dp(14), dp(10));
        round(input, cChip, dp(12), 0);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-1, -2);
        ilp.setMargins(0, dp(4), 0, dp(12));
        box.addView(input, ilp);

        final int[] mask = {c.getFavGroup()};
        if (mask[0] >= 0) {
            box.addView(text("قوائم المفضلة", 12, cDim, true));
            LinearLayout grid = new LinearLayout(this);
            grid.setOrientation(LinearLayout.VERTICAL);
            for (int r = 0; r < 2; r++) {
                LinearLayout row = new LinearLayout(this);
                for (int k = 0; k < 4; k++) {
                    final int bit = 1 << (r * 4 + k);
                    final TextView chipv = new TextView(this);
                    chipv.setGravity(Gravity.CENTER);
                    chipv.setTextSize(13);
                    chipv.setTypeface(Typeface.DEFAULT_BOLD);
                    chipv.setPadding(0, dp(9), 0, dp(9));
                    final String label = FAV_LABELS[r * 4 + k];
                    final Runnable paint = () -> {
                        boolean on = (mask[0] & bit) != 0;
                        chipv.setText((on ? "⭐ " : "") + label);
                        chipv.setTextColor(on ? Color.WHITE : cText);
                        round(chipv, on ? AMBER : cChip, dp(12), 0);
                    };
                    paint.run();
                    chipv.setOnClickListener(v -> { mask[0] ^= bit; paint.run(); });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                    lp.setMargins(dp(2), dp(4), dp(2), dp(2));
                    row.addView(chipv, lp);
                }
                grid.addView(row);
            }
            box.addView(grid);
        }

        LinearLayout btns = new LinearLayout(this);
        TextView save = text("حفظ", 15, Color.WHITE, true);
        save.setGravity(Gravity.CENTER);
        save.setPadding(0, dp(13), 0, dp(13));
        round(save, cAccent, dp(14), 0);
        save.setOnClickListener(v -> {
            final String nn = input.getText().toString();
            final int fm = mask[0];
            dlg.dismiss();
            mutate("اتحفظ تعديل القناة ✔", () -> {
                c.setName(nn);
                if (fm >= 0) c.setFavGroup(fm);
            });
        });
        btns.addView(save, new LinearLayout.LayoutParams(0, -2, 2f));
        TextView del = text("🗑", 18, Color.WHITE, true);
        del.setGravity(Gravity.CENTER);
        del.setPadding(0, dp(12), 0, dp(12));
        round(del, RED, dp(14), 0);
        del.setOnClickListener(v -> {
            dlg.dismiss();
            mutate("اتحذفت القناة 🗑", () -> editor.deleteChannel(item.flatIndex));
        });
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(0, -2, 1f);
        dl.setMargins(dp(8), 0, 0, 0);
        btns.addView(del, dl);
        LinearLayout.LayoutParams bl2 = new LinearLayout.LayoutParams(-1, -2);
        bl2.setMargins(0, dp(14), 0, 0);
        box.addView(btns, bl2);

        FrameLayout wrap = new FrameLayout(this);
        wrap.setBackgroundColor(0x99000000);
        wrap.setOnClickListener(v -> dlg.dismiss());
        wrap.addView(box, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        dlg.setContentView(wrap);
        dlg.getWindow().setLayout(-1, -1);
        dlg.show();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    // ------------------------------------------------------------------ list

    private int catColor(Categories.Cat c) {
        switch (c) {
            case QURAN:   return Color.parseColor("#16A34A");
            case NEWS:    return Color.parseColor("#2563EB");
            case SPORTS:  return Color.parseColor("#EA580C");
            case KIDS:    return Color.parseColor("#DB2777");
            case MOVIES:  return Color.parseColor("#7C3AED");
            case SERIES:  return Color.parseColor("#0891B2");
            case MUSIC:   return Color.parseColor("#CA8A04");
            default:      return Color.parseColor("#64748B");
        }
    }

    private class ChannelAdapter extends BaseAdapter {
        public int getCount() { return shown.size(); }
        public Object getItem(int i) { return shown.get(i); }
        public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Editor.ChannelView c = shown.get(position).view;
            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            round(row, cRow, dp(14), cCardEdge);

            if (selectMode) {
                boolean on = selected.contains(shown.get(position).flatIndex);
                row.addView(text(on ? "☑" : "☐", 22, on ? cAccent : cDim, true), new LinearLayout.LayoutParams(dp(32), -2));
            }
            TextView num = text(String.valueOf(position + 1), 12, cDim, false);
            row.addView(num, new LinearLayout.LayoutParams(dp(40), -2));

            TextView name = new TextView(MainActivity.this);
            String n = c.getName();
            name.setText(n.isEmpty() ? "(بدون اسم)" : n);
            name.setTextColor(cText);
            name.setTextSize(15);
            if (Tatweel.hasArabic(n)) name.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));

            if (!selectMode) {
                final int pos = position;
                LinearLayout mv = new LinearLayout(MainActivity.this);
                mv.setOrientation(LinearLayout.VERTICAL);
                mv.addView(moveBtn("▲", pos, -1), new LinearLayout.LayoutParams(dp(34), dp(26)));
                mv.addView(moveBtn("▼", pos, 1), new LinearLayout.LayoutParams(dp(34), dp(26)));
                LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-2, -2);
                mlp.setMargins(0, 0, dp(6), 0);
                row.addView(mv, 1, mlp);
            }
            row.addView(tag(Categories.detect(n).arabic, catColor(Categories.detect(n))));
            row.addView(tag("Radio".equals(c.getKind()) ? "إذاعة" : "تلفزيون",
                    "Radio".equals(c.getKind()) ? AMBER : TEAL));
            if (c.isFavourite()) row.addView(tag("⭐", 0xFFF59E0B));
            if (c.isScrambled()) row.addView(tag("مشفرة", RED));
            return row;
        }

        private TextView moveBtn(String label, final int pos, final int dir) {
            TextView t = text(label, 13, cAccent, true);
            t.setGravity(Gravity.CENTER);
            round(t, cCardEdge, dp(8), 0);
            t.setFocusable(false);
            t.setOnClickListener(v -> moveRow(pos, dir));
            return t;
        }

        private TextView tag(String text, int color) {
            TextView t = new TextView(MainActivity.this);
            t.setText(text);
            t.setTextColor(Color.WHITE);
            t.setTextSize(9);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            round(t, color, dp(8), 0);
            t.setPadding(dp(5), dp(2), dp(5), dp(2));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(dp(4), 0, 0, 0);
            t.setLayoutParams(lp);
            return t;
        }
    }
}
