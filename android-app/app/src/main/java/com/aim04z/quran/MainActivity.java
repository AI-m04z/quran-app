package com.aim04z.quran;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.Manifest;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.location.Geocoder;
import java.util.Locale;
import android.os.Build;
import android.os.Bundle;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.style.ReplacementSpan;
import android.text.TextDirectionHeuristics;
import android.text.StaticLayout;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

public class MainActivity extends Activity {

    private static final double LAT = 30.0444;
    private static final double LON = 31.2357;
    private static final double TZ = 2.0;
    static final String TZ_ID = "Africa/Cairo";

    // the place the times are for: picked by hand, or taken from the phone
    private String placeName = "القاهرة";
    private double placeLat = LAT, placeLon = LON;
    private int methodId = 5;

    /** Egyptian cities for the manual pick, with their coordinates. */
    private static final String[][] CITIES = {
            {"القاهرة", "30.0444", "31.2357"},
            {"الجيزة", "30.0131", "31.2089"},
            {"الإسكندرية", "31.2001", "29.9187"},
            {"المنصورة", "31.0409", "31.3785"},
            {"طنطا", "30.7885", "31.0019"},
            {"الزقازيق", "30.5877", "31.5020"},
            {"دمياط", "31.4165", "31.8133"},
            {"بورسعيد", "31.2653", "32.3019"},
            {"الإسماعيلية", "30.5965", "32.2715"},
            {"السويس", "29.9668", "32.5498"},
            {"الفيوم", "29.3084", "30.8428"},
            {"بني سويف", "29.0661", "31.0994"},
            {"المنيا", "28.1099", "30.7503"},
            {"أسيوط", "27.1809", "31.1837"},
            {"سوهاج", "26.5591", "31.6957"},
            {"قنا", "26.1551", "32.7160"},
            {"الأقصر", "25.6872", "32.6396"},
            {"أسوان", "24.0889", "32.8998"},
            {"الغردقة", "27.2579", "33.8116"},
            {"شرم الشيخ", "27.9158", "34.3300"},
            {"مرسى مطروح", "31.3543", "27.2373"},
    };

    private static final int BG = 0xFFFFFFFF;
    private static final int LINE = 0xFFE9E4D8;
    private static final int CARD = 0xFFFFFFFF;
    private static final int INK = 0xFF1C1B19;
    private static final int MUTED = 0xFF7A7469;
    private static final int ACCENT = 0xFF0E6B4F;
    private static final int GOLD = 0xFF9C7B33;
    private static final int STROKE = 0xFFE6DFD0;

    private static final String PAGE_NOTE =
            "الصفحات ٦٠٤ زي مصحف المدينة (تقسيم الصفحات من بيانات تنزيل)، "
            + "لكن مواضع الأسطر جوه الصفحة مش بالضرورة زي المطبوع.";

    private static final float MIN_SCALE = 0.85f;
    private static final float MAX_SCALE = 1.8f;

    private Data data;
    private FrameLayout content;
    private TextView status;
    private TextView scaleLabel;
    private final Button[] tabs = new Button[4];
    private MediaPlayer player;
    /** KFGQPC HAFS Uthmanic Script, bundled unmodified under its own licence. */
    private Typeface quranFont;
    private int tab = 0;
    private int page = 1;
    /** true = printed page images, false = the flowing text page. */
    private boolean imageMode = true;
    private boolean barsHidden = false;
    private View headerBar, tabBar;
    // which screen inside the current tab, so Android back knows where it is
    private static final int SCREEN_READING = 0, SCREEN_INDEX = 1, SCREEN_ABOUT = 2,
            SCREEN_ADHKAR = 3, SCREEN_CHAPTER = 4, SCREEN_PRAYER = 5, SCREEN_DAYS = 6;
    private int screen = SCREEN_READING;
    private TextView adhanCountdown;
    private final android.os.Handler ticker = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        public void run() {
            updateCountdown();
            ticker.postDelayed(this, 1000);
        }
    };
    private TafsirStore tafsir;
    private static final int PANEL_ID = 0x7f0f0001;
    private float scale = 1f;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("quran", MODE_PRIVATE);
        loadPlace();
        tafsir = new TafsirStore(this);
        scale = prefs.getFloat("scale", 1f);
        try {
            quranFont = Typeface.createFromAsset(getAssets(), "fonts/uthmanic_hafs.ttf");
        } catch (Exception e) {
            quranFont = null;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(BG);

        // The header: the app's name, the line under it, and the text-size control. It stays on
        // every screen above the tabs, and hides with the rest of the chrome in immersive reading.
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(BG);
        header.setPadding(dp(16), dp(12), dp(12), dp(10));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView appTitle = new TextView(this);
        appTitle.setText("القرآن الكريم");
        appTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        appTitle.setTypeface(Typeface.DEFAULT_BOLD);
        appTitle.setTextColor(INK);
        appTitle.setTextDirection(View.TEXT_DIRECTION_RTL);
        appTitle.setGravity(Gravity.RIGHT);
        titles.addView(appTitle);
        TextView appSub = new TextView(this);
        appSub.setText("مصحف كامل · تلاوة · أذكار · مواقيت");
        appSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        appSub.setTextColor(MUTED);
        appSub.setTextDirection(View.TEXT_DIRECTION_RTL);
        appSub.setGravity(Gravity.RIGHT);
        appSub.setPadding(0, dp(2), 0, 0);
        titles.addView(appSub);
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout sizeBox = new LinearLayout(this);
        sizeBox.setOrientation(LinearLayout.HORIZONTAL);
        sizeBox.setGravity(Gravity.CENTER_VERTICAL);
        Button minus = sizeButton("أ-");
        minus.setOnClickListener(v -> changeScale(-0.1f));
        scaleLabel = new TextView(this);
        scaleLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        scaleLabel.setTextColor(MUTED);
        scaleLabel.setGravity(Gravity.CENTER);
        scaleLabel.setPadding(dp(5), 0, dp(5), 0);
        Button plus = sizeButton("أ+");
        plus.setOnClickListener(v -> changeScale(0.1f));
        sizeBox.addView(minus);
        sizeBox.addView(scaleLabel);
        sizeBox.addView(plus);
        header.addView(sizeBox);
        headerBar = header;
        root.addView(header);

        View headerRule = new View(this);
        headerRule.setBackgroundColor(LINE);
        root.addView(headerRule, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));

        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setBackground(new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{
                new android.graphics.drawable.ColorDrawable(0xFFFFFFFF),
                new android.graphics.drawable.ColorDrawable(LINE)}) {
            @Override public void setBounds(int l, int t, int r, int b) {
                super.setBounds(l, t, r, b);
                getDrawable(1).setBounds(l, b - Math.max(1, (int) (getResources().getDisplayMetrics().density)), r, b);
            }
        });
        tabBar = tabScroll;
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        String[] names = {"المصحف", "الأذكار", "الصلاة", "المناسبات"};
        for (int i = 0; i < names.length; i++) {
            Button b = new Button(this);
            b.setText(names[i]);
            b.setAllCaps(false);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            b.setBackgroundColor(Color.TRANSPARENT);
            b.setPadding(dp(14), dp(8), dp(14), dp(8));
            final int idx = i;
            b.setOnClickListener(v -> showTab(idx));
            bar.addView(b);
            tabs[i] = b;
        }
        tabScroll.addView(bar);
        root.addView(tabScroll);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        status = new TextView(this);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        status.setTextColor(MUTED);
        status.setPadding(dp(16), dp(6), dp(16), dp(10));
        status.setText("جاهز");
        status.setMaxLines(2);
        status.setEllipsize(TextUtils.TruncateAt.END);
        root.addView(status);

        setContentView(root);
        updateScaleLabel();

        final TextView loading = new TextView(this);
        loading.setText("بيفتح البيانات…");
        loading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        loading.setPadding(dp(16), dp(24), dp(16), dp(16));
        setContent(loading);

        new Thread(new Runnable() {
            public void run() {
                try {
                    final Data d = Data.load(MainActivity.this);
                    runOnUiThread(new Runnable() {
                        public void run() {
                            data = d;
                            content.removeAllViews();
                            String problem = validate(d);
                            if (problem != null) {
                                showFatal(problem);
                            } else {
                                AdhanService.channels(MainActivity.this);
                                AdhanSchedule.scheduleNext(MainActivity.this);
                                askNotifications();
                                showTab(0);
                                status.setText(arabicNumber(d.surahs.size()) + " سورة · "
                                        + arabicNumber(d.ayahTotal) + " آية · "
                                        + arabicNumber(d.adhkar.size()) + " ذكر من " + arabicNumber(d.adhkarTotal));
                            }
                        }
                    });
                } catch (final Exception ex) {
                    runOnUiThread(new Runnable() {
                        public void run() { showFatal("البيانات مش قابلة للقراءة: " + ex.getMessage()); }
                    });
                }
            }
        }).start();
    }

    private void setContent(View v) {
        // any navigation closes the tafsir panel
        View panel = findViewById(PANEL_ID);
        if (panel != null && panel.getParent() instanceof ViewGroup) {
            ((ViewGroup) panel.getParent()).removeView(panel);
        }
        content.removeAllViews();
        content.addView(v);
    }

    private void updateScaleLabel() {
        if (scaleLabel != null) {
            scaleLabel.setText(arabicNumber(Math.round(scale * 100)) + "٪");
        }
    }

    private void changeScale(float delta) {
        float next = Math.round((scale + delta) * 100f) / 100f;
        scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, next));
        prefs.edit().putFloat("scale", scale).apply();
        updateScaleLabel();
        showTab(tab);
    }

    private String validate(Data d) {
        if (d.surahs.size() != 114) return "عدد السور " + d.surahs.size() + " مش 114";
        int total = 0;
        for (Data.Surah s : d.surahs) {
            if (s.ayahs.size() != s.ayahCount)
                return "سورة " + s.number + ": " + s.ayahs.size() + " آية بدل " + s.ayahCount;
            total += s.ayahs.size();
        }
        if (total != 6236) return "إجمالي الآيات " + total + " مش 6236";
        if (d.adhkar.isEmpty()) return "مفيش أذكار مقروءة";
        if (d.pageStart.length != 604) return "عدد الصفحات " + d.pageStart.length + " مش 604";
        if (d.pageStart[0] != 1) return "الصفحة الأولى مش من أول آية";
        if (d.pageStart[d.pageStart.length - 1] != d.surahs.get(111).firstGlobal)
            return "الصفحة الأخيرة مش من أول سورة الإخلاص";
        for (int i = 1; i < d.pageStart.length; i++)
            if (d.pageStart[i] <= d.pageStart[i - 1]) return "ترقيم الصفحات مش متزايد عند " + i;
        return null;
    }

    private void showFatal(String msg) {
        content.removeAllViews();
        TextView tv = new TextView(this);
        tv.setText("التطبيق مش هيفتح لأن البيانات مش مطابقة للمتحقق منه.\n\n" + msg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setTextColor(0xFFB00020);
        tv.setPadding(dp(16), dp(24), dp(16), dp(16));
        setContent(tv);
    }

    /**
     * Back always lands on the reading page: from a panel, from the index, from another tab,
     * from a chapter. Only from the reading page itself does it leave the app, which is the one
     * place where leaving is what the reader means.
     */
    @Override
    public void onBackPressed() {
        if (closePanel()) return;
        if (ayahMenu != null) { dismissAyahMenu(); return; }
        if (tab != 0 || screen != SCREEN_READING) {
            showTab(0);
            return;
        }
        super.onBackPressed();
    }

    /** Closes the tafsir panel if one is open. Returns true when there was one. */
    private boolean closePanel() {
        View p = findViewById(PANEL_ID);
        if (p != null && p.getParent() instanceof ViewGroup) {
            ((ViewGroup) p.getParent()).removeView(p);
            return true;
        }
        return false;
    }

    private void showTab(int i) {
        if (data == null) return;
        tab = i;
        for (int k = 0; k < tabs.length; k++) {
            tabs[k].setTextColor(k == i ? ACCENT : MUTED);
            tabs[k].setTypeface(k == i ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        content.removeAllViews();
        stopTicking();
        if (i == 0) buildRead();
        else if (i == 1) buildAdhkar();
        else if (i == 2) buildPrayer();
        else buildDays();
    }

    // ---------- mushaf ----------

    private void buildRead() {
        showPage(prefs.getInt("page", 1));
    }

    /** The surah index: it only jumps into the page view, it is not the reading surface. */
    private void buildIndex() {
        screen = SCREEN_INDEX;
        List<String[]> rows = new ArrayList<>();
        for (Data.Surah s : data.surahs) {
            rows.add(new String[]{s.ar, s.tr + " · " + arabicNumber(s.ayahCount) + " آية · "
                    + ("Meccan".equals(s.revelation) ? "مكية" : "مدنية")
                    + " · صفحة " + arabicNumber(data.pageOfSurah(s.number)), arabicNumber(s.number)});
        }
        ListView lv = listOf(new CardAdapter(rows, true));
        lv.setOnItemClickListener((p, v, pos, id) -> showPage(data.pageOfSurah(pos + 1)));
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        Button about = navButton("عن التطبيق والمصادر");
        about.setOnClickListener(v -> buildAbout());
        wrap.addView(about);
        wrap.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContent(wrap);
    }

    /** Every source the app ships, with its licence, in one place. */
    public void buildAbout() {
        screen = SCREEN_ABOUT;
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setPadding(dp(16), dp(12), dp(16), dp(28));
        col.setBackgroundColor(BG);

        Button back = sizeButton("رجوع");
        back.setOnClickListener(v -> { if (imageMode) showPageImage(page); else buildIndex(); });
        col.addView(back);

        TextView h = new TextView(this);
        h.setText("المصادر والتراخيص");
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setTextColor(INK);
        h.setPadding(0, dp(10), 0, dp(6));
        col.addView(h);

        String[][] items = {
            {"صفحات المصحف", "نسخة رقمية كاملة من مصحف المدينة النبوية، إصدار ١٤٤١هـ، برواية حفص عن عاصم، من مجمع الملك فهد لطباعة المصحف الشريف. المستخدمة كما هي، بلا تعديل. والمجمع يتيحها للاستخدام المجاني في البرامج والمواقع والنشر الرقمي، داخل المملكة وخارجها، والحق الوحيد المحفوظ يتعلق بالطباعة الورقية والاستيراد لغرض البيع التجاري داخل المملكة."},
            {"الخط", "خط مجمع الملك فهد لطباعة المصحف الشريف (KFGQPC HAFS Uthmanic Script) © ٢٠١٠، مضاف بلا تعديل بموجب رخصته: الاستخدام والنسخ والتوزيع مجانًا، وممنوع بيعه أو تعديله. نص الرخصة كامل في ملف KFGQPC-UthmanicHafs-LICENSE.txt داخل التطبيق."},
            {"النص القرآني", "نص تنزيل (Tanzil.net) للرسم العثماني، برخصة CC BY 3.0، مع فواصل الصفحات الـ٦٠٤ من ملف بيانات تنزيل نفسه."},
            {"التفسير ومعاني الكلمات", "قاعدة بيانات مركز تفسير للدراسات القرآنية، برخصة CC BY 4.0. يجب ذكر المصدر: Tafsir Center for Quranic Studies، مع رابط الرخصة. البيانات المستخدمة هنا: التفسير الميسّر ومعاني الكلمات."},
            {"التلاوة", "تلاوات من everyayah.com. الملفات الصوتية تُبث من مصدرها ولا تُضمَّن في التطبيق."},
            {"الأذكار", "من OpenDua v0.0.5 (Hisn al-Muslim edition)، برخصة CC BY 4.0 للبيانات والتلاوة. المطلوب ذكره: Data: OpenDua (opendua.org). Recitation: Muhammad Jumah for OpenDua. ولا تدّعي OpenDua حقوقًا في النص الديني نفسه. التحميل: https://opendua.org/downloads"},
            {"ترقيم الأذكار ودرجاتها", "كل ذكر محفوظ في بيانات التطبيق برقمه في حصن المسلم (hisn_number) كما نشره المصدر، والرقم اللي على الكارت هو ترتيبه داخل الباب مش رقم الكتاب. أما الدرجة فالمصدر ما نشرش درجات، فالتطبيق ما بيعرضش أي درجة ولا بيخترعها، والأحاديث اللي بلا إسناد في المصدر موقوفة ومش داخلة التطبيق."},
        };
        for (String[] it : items) {
            TextView t = new TextView(this);
            t.setText(it[0]);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextColor(GOLD);
            t.setPadding(0, dp(10), 0, dp(2));
            col.addView(t);
            TextView b = new TextView(this);
            b.setText(it[1]);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            b.setTextColor(INK);
            b.setLineSpacing(dp(4), 1.25f);
            col.addView(b);
            if (it[0].startsWith("التفسير")) {
                TextView link = new TextView(this);
                link.setText("tafsir.net · creativecommons.org/licenses/by/4.0");
                link.setTextDirection(View.TEXT_DIRECTION_LTR);
                link.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                link.setTextColor(0xFF1F6F52);
                link.setAutoLinkMask(android.text.util.Linkify.WEB_URLS);
                link.setPadding(0, dp(4), 0, 0);
                col.addView(link);
            }
        }
        sv.addView(col);
        setContent(sv);
    }

    private void showPage(int p) {
        if (imageMode) showPageImage(p); else showTextPage(p);
    }

    /** The printed page of the Madinah Mushaf: the Complex's own artwork, nothing redrawn. */
    private void showPageImage(int p) {
        if (data == null) return;
        final int total = data.pageStart.length;
        page = Math.max(1, Math.min(total, p));
        prefs.edit().putInt("page", page).apply();
        stopAudio();

        // The bars sit above and below the page rather than on top of it, so the plate's own
        // printed header and footer are never covered. Hiding the bars lets the page fill the screen.
        LinearLayout frame = new LinearLayout(this);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setBackgroundColor(0xFFFFFFFF);

        final PageView pv = new PageView(this);
        final FrameLayout pageHost = new FrameLayout(this);
        pageHost.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        pageHost.addView(pv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        frame.addView(pageHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        ayahMenuHost = pageHost;
        screen = SCREEN_READING;
        ayahMenu = null;

        final LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(0xF7FFFFFF);
        top.setPadding(dp(8), dp(6), dp(8), dp(6));
        Button text = navButton("نص");
        text.setOnClickListener(v -> { imageMode = false; barsHidden = false; showBars(true); showPage(page); });
        top.addView(text);
        Button index = navButton("الفهرس");
        index.setOnClickListener(v -> { barsHidden = false; showBars(true); buildIndex(); });
        top.addView(index);
        Button info = navButton("؟");
        info.setOnClickListener(v -> { barsHidden = false; showBars(true); buildAbout(); });
        top.addView(info);
        TextView where = new TextView(this);
        where.setText("صفحة " + arabicNumber(page) + " من " + arabicNumber(total));
        where.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
        where.setTextColor(MUTED);
        where.setGravity(Gravity.CENTER);
        top.addView(where, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setBackgroundColor(0xF7FFFFFF);
        bottom.setPadding(dp(8), dp(4), dp(8), dp(4));
        Button prev = navButton("السابقة");
        prev.setEnabled(page > 1);
        prev.setAlpha(page > 1 ? 1f : 0.35f);
        prev.setOnClickListener(v -> showPage(page - 1));
        bottom.addView(prev);
        TextView num = new TextView(this);
        num.setText(arabicNumber(page));
        num.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(13));
        num.setTextColor(GOLD);
        num.setGravity(Gravity.CENTER);
        bottom.addView(num, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button next = navButton("التالية");
        next.setEnabled(page < total);
        next.setAlpha(page < total ? 1f : 0.35f);
        next.setOnClickListener(v -> showPage(page + 1));
        bottom.addView(next);

        frame.addView(top, 0, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        frame.addView(bottom, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        topBarRef = top;
        bottomBarRef = bottom;

        pv.onBackgroundTap = () -> {
            if (ayahMenu != null) { dismissAyahMenu(); return; }
            barsHidden = !barsHidden;
            showBars(!barsHidden);
        };
        pv.setOnAyahLongPress((surah, ayah, x, y) -> showAyahMenu(surah, ayah, x, y));
        pv.setOnAyahTap((surah, ayah) -> dismissAyahMenu());
        // a sideways swipe turns the page, the next page following the finger
        pv.setPager(new PageView.Pager() {
            @Override
            public Bitmap pageBitmap(int delta) { return neighbourPageBitmap(page + delta); }

            @Override
            public void onPageTurn(int delta) { showPage(page + delta); }
        });

        loadPageImage(pv);
        setContent(frame);
        showBars(!barsHidden);
    }

    private View topBarRef, bottomBarRef;

    /** Hide the chrome so the page is the whole screen. */
    public void setImmersive(boolean hide) {
        barsHidden = hide;
        showBars(!hide);
    }

    private void showBars(boolean visible) {
        int v = visible ? View.VISIBLE : View.GONE;
        if (topBarRef != null) topBarRef.setVisibility(v);
        if (bottomBarRef != null) bottomBarRef.setVisibility(v);
        if (headerBar != null) headerBar.setVisibility(v);
        if (tabBar != null) tabBar.setVisibility(v);
        if (status != null) status.setVisibility(v);
    }

    private Typeface markFont;

    /** A second face, used for one codepoint only: U+06DF, which KFGQPC Hafs draws as a dotted circle. */
    private Typeface markFont() {
        if (markFont == null) {
            try {
                markFont = Typeface.createFromAsset(getAssets(), "fonts/amiri_quran.ttf");
            } catch (Exception e) {
                markFont = null;
            }
        }
        return markFont;
    }

    /** Wraps every U+06DF in a run of its own so only that mark comes from the second face. */
    private void applyMarkFallback(SpannableStringBuilder sb) {
        Typeface f = markFont();
        if (f == null) return;
        for (int i = 0; i < sb.length(); i++) {
            if (sb.charAt(i) == '\u06DF') {
                sb.setSpan(new TypefaceOnlySpan(f), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }

    private static class TypefaceOnlySpan extends android.text.style.MetricAffectingSpan {
        private final Typeface tf;
        TypefaceOnlySpan(Typeface tf) { this.tf = tf; }
        @Override
        public void updateDrawState(TextPaint tp) { tp.setTypeface(tf); }
        @Override
        public void updateMeasureState(TextPaint tp) { tp.setTypeface(tf); }
    }

    // Pages 1 and 2 are the Complex's two illuminated opening plates, and text mode draws every
    // page. Both are composed in the same plain frame the other 602 plates use: a pale green band
    // round a white field, the surah and the juz above it, the text inside. The user's decision of
    // 11 Dec 2026 is that those two pages are ordinary pages like the rest, so the frame is drawn
    // here rather than taken from the plate, and the illuminated plates are never drawn.
    // See docs/pages-1-2.md.
    private static final int PAGE_W = 1080, PAGE_H = 1786;
    private static final int FRAME_COLOR = 0xFFC0E2C9;   // the band colour measured on plate 3
    private static final float BAND = 70f;               // band width measured on plate 3

    private void drawPlateFrame(Canvas c) {
        c.drawColor(0xFFFFFFFF);
        Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
        band.setStyle(Paint.Style.STROKE);
        band.setStrokeWidth(BAND);
        band.setColor(FRAME_COLOR);
        // the band sits on the same lines as plate 3: x 0..70 and 1010..1080, y 73..143 and 1657..1727
        c.drawRect(new android.graphics.RectF(BAND / 2f, 108f, PAGE_W - BAND / 2f, PAGE_H - 94f), band);
    }

    // the white field inside that band
    private static final float FIELD_L = 116f, FIELD_R = 964f, FIELD_T = 168f, FIELD_B = 1638f;

    /** One word, or one ayah marker, of a composed line. */
    private static class Tok {
        final String text;   // null for a marker
        final int ayah;
        final float width;
        Tok(String text, int ayah, float width) { this.text = text; this.ayah = ayah; this.width = width; }
    }

    private static class Line {
        final List<Tok> toks = new ArrayList<>();
        float width = 0f;
    }

    /**
     * The user's standing decision: pages 1 and 2 are ordinary pages. The Complex prints them as
     * illuminated medallions, and that plate must not come back for them. Any page listed here is
     * composed in the plain frame instead of drawn from its plate.
     */
    private static boolean isPlainPage(int p) {
        return p == 1 || p == 2;
    }

    /**
     * Pages 1 and 2 are the Complex's two illuminated opening plates; text mode draws every page.
     * Both are composed here in the plain frame the other 602 plates use, from the same text and
     * the same page breaks. The other 602 plates are drawn untouched. See docs/pages-1-2.md.
     */
    private Bitmap composeOpeningPage(int pageNo, List<float[]> outPolys, int[] outSurahs, int[] outAyahs) {
        Bitmap out = Bitmap.createBitmap(PAGE_W, PAGE_H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        drawPlateFrame(c);

        // pageStart[0] is ayah 1, so page p runs from pageStart[p-1] up to pageStart[p]-1
        int from = data.pageStart[pageNo - 1];
        int to = pageNo < data.pageStart.length ? data.pageStart[pageNo] - 1 : data.ayahTotal;
        int surahNo = data.flat.get(from - 1).surah;

        Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        ink.setTypeface(quranFont != null ? quranFont : Typeface.DEFAULT);
        ink.setColor(INK);
        ink.setTextSize(42f);
        ink.setTextAlign(Paint.Align.LEFT);
        c.drawText("سُورَةُ " + data.surahs.get(surahNo - 1).ar, 74f, 44f, ink);
        ink.setTextAlign(Paint.Align.RIGHT);
        c.drawText(juzArabic(data.juzOf(from)), PAGE_W - 74f, 44f, ink);

        // the font paints final letters outside their advance width, so the paragraph keeps a
        // margin of its own inside the field or the last word of a line is clipped
        float maxW = (FIELD_R - FIELD_L) * 0.92f;

        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(quranFont != null ? quranFont : Typeface.DEFAULT);
        tp.setColor(INK);

        // One shaped paragraph for the whole page: the same engine the text screen uses, so the
        // marks and the letter joins come out as the font intends. Each ayah's marker is a span.
        SpannableStringBuilder sb = new SpannableStringBuilder();
        int[] aStart = new int[to - from + 1];
        int[] aEnd = new int[to - from + 1];
        for (int g = from; g <= to; g++) {
            Data.Ayah a = data.flat.get(g - 1);
            if (sb.length() > 0) sb.append(' ');
            aStart[g - from] = sb.length();
            sb.append(a.text);
            aEnd[g - from] = sb.length();
            sb.append('\u00A0');
            int ms = sb.length();
            sb.append('\u2007');
            sb.setSpan(new MarkerSpan(arabicNumber(a.number), 1f), ms, sb.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        applyMarkFallback(sb);

        // The glyph size is chosen so the page fills the frame the way the printed page does:
        // the largest size whose paragraph still fits between the margins, edge to edge.
        float fieldH = FIELD_B - FIELD_T;
        float size = 72f;
        StaticLayout layout = null;
        for (int attempt = 0; attempt < 12; attempt++) {
            tp.setTextSize(size);
            StaticLayout.Builder builder = StaticLayout.Builder
                    .obtain(sb, 0, sb.length(), tp, (int) maxW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setTextDirection(TextDirectionHeuristics.RTL)
                    .setIncludePad(false)
                    .setLineSpacing(0f, 0.94f);
            layout = builder.build();
            float h = layout.getHeight();
            if (h > fieldH) { size *= 0.94f; continue; }
            if (h < fieldH * 0.96f && size < 104f) { size *= 1.05f; continue; }
            break;
        }
        // the marker spans need the final size before they are drawn
        for (int i = 0; i < sb.length(); i++) {
            if (sb.charAt(i) == '\u2007') {
                Object[] spans = sb.getSpans(i, i + 1, MarkerSpan.class);
                for (Object o : spans) ((MarkerSpan) o).size = size;
            }
        }

        float top = FIELD_T;
        float left = FIELD_L + (FIELD_R - FIELD_L) * 0.04f;
        tp.setTextSize(size);
        drawJustified(c, sb, tp, layout, left, left + maxW, top);

        // the ayah hit area: every line the ayah covers, edge to edge. Nothing is drawn for it.
        float[] bandTop = new float[to - from + 2];
        float[] bandBottom = new float[to - from + 2];
        java.util.Arrays.fill(bandTop, Float.MAX_VALUE);
        java.util.Arrays.fill(bandBottom, -Float.MAX_VALUE);
        for (int i = 0; i < layout.getLineCount(); i++) {
            int ls = layout.getLineStart(i), le = layout.getLineEnd(i);
            float lt = top + layout.getLineTop(i), lb = top + layout.getLineBottom(i);
            for (int idx = 0; idx < aStart.length; idx++) {
                if (le > aStart[idx] && ls < aEnd[idx] + 1) {
                    bandTop[idx] = Math.min(bandTop[idx], lt);
                    bandBottom[idx] = Math.max(bandBottom[idx], lb);
                }
            }
        }

        for (int g = from; g <= to; g++) {
            int idx = g - from;
            if (bandTop[idx] == Float.MAX_VALUE) continue;
            if (outPolys.size() >= outSurahs.length) break;
            Data.Ayah a = data.flat.get(g - 1);
            outPolys.add(new float[]{FIELD_L - 12f, bandTop[idx], FIELD_R + 12f, bandTop[idx],
                    FIELD_R + 12f, bandBottom[idx], FIELD_L - 12f, bandBottom[idx]});
            outSurahs[outPolys.size() - 1] = a.surah;
            outAyahs[outPolys.size() - 1] = a.number;
        }
        return out;
    }

    /**
     * Draws the page line by line so every line reaches both margins the way the printed page
     * does. The line breaks come from the paragraph layout; each line is then drawn on its own
     * and stretched horizontally by the little it falls short. Arabic letters join inside a word,
     * never across a space, so drawing a line on its own keeps the shaping the font intends. A
     * line that falls well short (the last line, a short opening line) is centred instead of
     * stretched, which is also what the plate does.
     */
    private void drawJustified(Canvas c, SpannableStringBuilder sb, TextPaint tp,
                               StaticLayout layout, float left, float right, float top) {
        float maxW = right - left;
        int n = layout.getLineCount();
        for (int i = 0; i < n; i++) {
            int s = layout.getLineStart(i);
            int e = layout.getLineEnd(i);
            while (e > s && Character.isWhitespace(sb.charAt(e - 1))) e--;
            if (e <= s) continue;
            CharSequence line = sb.subSequence(s, e);
            StaticLayout one = StaticLayout.Builder
                    .obtain(line, 0, line.length(), tp, (int) (maxW * 2f))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setTextDirection(TextDirectionHeuristics.RTL)
                    .setIncludePad(false)
                    .build();
            if (one.getLineCount() < 1) continue;
            float w = one.getLineWidth(0);
            // where the line sits inside its own layout, whatever alignment the platform chose
            float origin = one.getLineLeft(0) + w;
            float lineTop = top + layout.getLineTop(i);
            float scale = 1f;
            float edge;
            if (i < n - 1 && w > maxW * 0.80f && w < maxW) {
                scale = maxW / w;
                edge = right;
            } else {
                edge = left + (maxW + w) / 2f;
            }
            c.save();
            c.translate(edge, lineTop);
            c.scale(scale, 1f);
            c.translate(-origin, 0f);
            one.draw(c);
            c.restore();
        }
    }

    private static final String[] JUZ_AR = {
            "الْأَوَّلُ", "الثَّانِي", "الثَّالِثُ", "الرَّابِعُ", "الْخَامِسُ", "السَّادِسُ", "السَّابِعُ",
            "الثَّامِنُ", "التَّاسِعُ", "الْعَاشِرُ", "الْحَادِيَ عَشَرَ", "الثَّانِيَ عَشَرَ",
            "الثَّالِثَ عَشَرَ", "الرَّابِعَ عَشَرَ", "الْخَامِسَ عَشَرَ", "السَّادِسَ عَشَرَ",
            "السَّابِعَ عَشَرَ", "الثَّامِنَ عَشَرَ", "التَّاسِعَ عَشَرَ", "الْعِشْرُونَ",
            "الْحَادِيَ وَالْعِشْرُونَ", "الثَّانِيَ وَالْعِشْرُونَ", "الثَّالِثَ وَالْعِشْرُونَ",
            "الرَّابِعَ وَالْعِشْرُونَ", "الْخَامِسَ وَالْعِشْرُونَ", "السَّادِسَ وَالْعِشْرُونَ",
            "السَّابِعَ وَالْعِشْرُونَ", "الثَّامِنَ وَالْعِشْرُونَ", "التَّاسِعَ وَالْعِشْرُونَ",
            "الثَّلَاثُونَ"};

    private String juzArabic(int juz) {
        int i = Math.max(1, Math.min(JUZ_AR.length, juz)) - 1;
        return "الْجُزْءُ " + JUZ_AR[i];
    }

    /** The round ayah marker, drawn inline in the composed paragraph. */
    private static class MarkerSpan extends ReplacementSpan {
        private final String number;
        float size;

        MarkerSpan(String number, float size) { this.number = number; this.size = size; }

        @Override
        public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
            return Math.round(size * 1.5f);
        }

        @Override
        public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top, int y,
                         int bottom, Paint paint) {
            float w = size * 1.5f;
            float cx = x + w / 2f;
            float cy = y - size * 0.33f;
            float r = size * 0.44f;
            Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(2f);
            ring.setColor(0xFF6E9B7A);
            canvas.drawCircle(cx, cy, r, ring);
            Paint digit = new Paint(Paint.ANTI_ALIAS_FLAG);
            digit.setTypeface(Typeface.DEFAULT_BOLD);
            digit.setTextAlign(Paint.Align.CENTER);
            digit.setTextSize(r * 1.1f);
            digit.setColor(0xFF3F6B52);
            Paint.FontMetrics dm = digit.getFontMetrics();
            canvas.drawText(number, cx, cy - (dm.ascent + dm.descent) / 2f, digit);
        }
    }

    private FrameLayout ayahMenuHost;
    private View ayahMenu;

    public void dismissAyahMenu() {
        if (ayahMenu != null && ayahMenuHost != null) ayahMenuHost.removeView(ayahMenu);
        ayahMenu = null;
    }

    /**
     * Press and hold on an ayah: listen, or read the tafsir. The card sits where the finger was,
     * so the reader can see which ayah it belongs to. A plain tap does nothing.
     */
    public void showAyahMenu(final int surah, final int ayah, float x, float y) {
        if (surah < 1 || surah > data.surahs.size()) return;
        if (ayahMenuHost == null) return;
        dismissAyahMenu();

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFFFFFFF);
        bg.setCornerRadius(dp(14));
        bg.setStroke(2, 0x33000000);
        card.setBackground(bg);
        card.setElevation(dp(8));

        TextView listen = menuItem("اسمع التلاوة");
        listen.setOnClickListener(v -> {
            dismissAyahMenu();
            Data.Surah s = data.surahs.get(surah - 1);
            for (int k = 0; k < data.flat.size(); k++) {
                Data.Ayah a = data.flat.get(k);
                if (a.surah == surah && a.number == ayah) { play(s, a); return; }
            }
        });
        card.addView(listen);

        View rule = new View(this);
        rule.setBackgroundColor(0x14000000);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        rlp.leftMargin = dp(14);
        rlp.rightMargin = dp(14);
        card.addView(rule, rlp);

        TextView tafsir = menuItem("التفسير");
        tafsir.setOnClickListener(v -> {
            dismissAyahMenu();
            showAyahPanel(surah, ayah, 0);
        });
        card.addView(tafsir);

        int hostW = ayahMenuHost.getWidth(), hostH = ayahMenuHost.getHeight();
        int cw = Math.max(dp(120), Math.min(dp(168), hostW - dp(16)));
        card.measure(View.MeasureSpec.makeMeasureSpec(cw, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int ch = card.getMeasuredHeight();

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                cw, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        if (hostW > 0 && hostH > 0) {
            int left = Math.round(x - cw / 2f);
            int top = Math.round(y - ch - dp(12));
            if (top < dp(8)) top = Math.round(y + dp(12));
            left = Math.max(dp(8), Math.min(left, hostW - cw - dp(8)));
            top = Math.max(dp(8), Math.min(top, hostH - ch - dp(8)));
            lp.leftMargin = left;
            lp.topMargin = top;
        } else {
            lp.gravity = Gravity.CENTER;
        }
        ayahMenuHost.addView(card, lp);
        ayahMenu = card;
    }

    private TextView menuItem(String label) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(14));
        t.setTextColor(INK);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        t.setPadding(dp(18), dp(13), dp(18), dp(13));
        t.setBackgroundResource(0);
        return t;
    }

    /** The page next to this one, kept for the length of a swipe so it can follow the finger. */
    private Bitmap neighbourCache;
    private int neighbourPage = 0;

    private Bitmap neighbourPageBitmap(int p) {
        if (data == null) return null;
        int total = data.pageStart.length;
        if (p < 1 || p > total) return null;
        if (neighbourCache != null && neighbourPage == p) return neighbourCache;
        Bitmap b = pageBitmap(p);
        if (b != null) {
            neighbourCache = b;
            neighbourPage = p;
        }
        return b;
    }

    /** One page as a bitmap, without touching the view: the plate, or our text mode. */
    private Bitmap pageBitmap(int p) {
        try {
            if (isPlainPage(p) || !imageMode) {
                return composeOpeningPage(p, new ArrayList<>(), new int[0], new int[0]);
            }
            String name = p < 10 ? "00" + p : (p < 100 ? "0" + p : "" + p);
            return BitmapFactory.decodeStream(getAssets().open("pages/" + name + ".webp"));
        } catch (Exception e) {
            return null;
        }
    }

    private void loadPageImage(PageView pv) {
        try {
            if (isPlainPage(page) || !imageMode) {
                List<float[]> polys = new ArrayList<>();
                int n = data.pageStart.length;
                int count = (page < n ? data.pageStart[page] : data.ayahTotal + 1) - data.pageStart[page - 1];
                int[] surahs = new int[count];
                int[] ayahs = new int[count];
                Bitmap composed = composeOpeningPage(page, polys, surahs, ayahs);
                if (composed != null) {
                    pv.setPage(composed, polys, surahs, ayahs, 0f, 0f,
                            composed.getWidth(), composed.getHeight(),
                            composed.getWidth(), composed.getHeight(), 0f, 0f, composed.getWidth());
                    if (status != null) status.setText("");
                    return;
                }
            }
            String name = page < 10 ? "00" + page : (page < 100 ? "0" + page : "" + page);
            Bitmap bmp = BitmapFactory.decodeStream(getAssets().open("pages/" + name + ".webp"));
            String js = readAsset("pages/" + name + ".json");
            JSONArray arr = new JSONArray(js);
            List<float[]> polys = new ArrayList<>();
            int[] surahs = new int[arr.length()];
            int[] ayahs = new int[arr.length()];
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                surahs[i] = o.getInt("surahNumber");
                ayahs[i] = o.getInt("ayahNumber");
                // polygons come in two shapes: "x,y x,y" pairs and SVG path form "M x y L x y";
                // taking the numbers in order covers both
                java.util.regex.Matcher mm = java.util.regex.Pattern
                        .compile("-?\\d+(?:\\.\\d+)?").matcher(o.getString("polygon"));
                List<Float> nums = new ArrayList<>();
                while (mm.find()) nums.add(Float.parseFloat(mm.group()));
                float[] pts = new float[nums.size()];
                for (int k = 0; k < nums.size(); k++) pts[k] = nums.get(k);
                polys.add(pts);
            }
            float[] vb = viewBox(name);
            float[] cr = crop(name);
            pv.setPage(bmp, polys, surahs, ayahs, vb[0], vb[1], vb[2], vb[3],
                    cr[0], cr[1], cr[2], cr[3], cr[4]);
            if (status != null) status.setText("");
        } catch (Exception e) {
            status.setText("مش قادر أفتح الصفحة · جرّب تاني");
        }
    }

    private float[] crop(String name) {
        try {
            JSONObject all = new JSONObject(readAsset("pages/crop.json"));
            JSONArray v = all.optJSONArray(name);
            if (v != null && v.length() == 6) {
                return new float[]{(float) v.getDouble(0), (float) v.getDouble(1),
                        (float) v.getDouble(2), (float) v.getDouble(3), (float) v.getDouble(4)};
            }
        } catch (Exception ignored) { }
        return new float[]{1063f, 1520f, 0f, 0f, 1063f};
    }

    private float[] viewBox(String name) {
        try {
            JSONObject all = new JSONObject(readAsset("pages/viewbox.json"));
            JSONArray v = all.optJSONArray(name);
            if (v != null && v.length() == 4) {
                return new float[]{(float) v.getDouble(0), (float) v.getDouble(1),
                        (float) v.getDouble(2), (float) v.getDouble(3)};
            }
        } catch (Exception ignored) { }
        return new float[]{0f, 0f, 345f, 550f};
    }

    private String readAsset(String path) throws Exception {
        InputStream in = getAssets().open(path);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return new String(out.toByteArray(), "UTF-8");
    }

    private void showTextPage(int p) {
        // Text mode is a reconstruction of the plate, not a separate reader: the same frame,
        // the same header row, our own layout of the same ayahs, and a tap on an ayah plays it.
        imageMode = false;
        showPageImage(p);
    }

    private void showTextPageOld(int p) {
        if (data == null) return;
        final int total = data.pageStart.length;
        page = Math.max(1, Math.min(total, p));
        prefs.edit().putInt("page", page).apply();
        stopAudio();

        int from = data.pageStart[page - 1];
        int to = page < total ? data.pageStart[page] - 1 : data.ayahTotal;

        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(new PageFrame(dp(2), GOLD, 0xFFFDFBF2));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(16), dp(22), dp(16));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        Button index = navButton("الفهرس");
        index.setOnClickListener(v -> { stopAudio(); buildIndex(); });
        top.addView(index);
        Button info = navButton("؟");
        info.setOnClickListener(v -> status.setText(PAGE_NOTE));
        top.addView(info);
        TextView where = new TextView(this);
        where.setText("الجزء " + arabicNumber(data.juzOf(from)) + " · صفحة "
                + arabicNumber(page) + " من " + arabicNumber(total));
        where.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
        where.setTextColor(MUTED);
        where.setGravity(Gravity.CENTER);
        top.addView(where, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(top);

        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        // The KFGQPC font paints final letters outside their advance width, so the reading
        // area keeps an inset proportional to the text size or the last word is clipped.
        int hpad = Math.max(dp(6), Math.round(dp(19) * scale));
        col.setPadding(hpad, dp(6), hpad, dp(16));

        // One justified paragraph for the page, not one block per ayah: the plate runs its lines
        // edge to edge between the margins, and separate blocks left wide gaps between them.
        SpannableStringBuilder pageText = new SpannableStringBuilder();
        int i = from;
        while (i <= to) {
            int surahNo = data.flat.get(i - 1).surah;
            int j = i;
            while (j <= to && data.flat.get(j - 1).surah == surahNo) j++;
            if (data.flat.get(i - 1).number == 1) {
                col.addView(surahBand(data.surahs.get(surahNo - 1)));
                String bas = data.flat.get(i - 1).basmala;
                if (surahNo != 9 && bas != null && bas.length() > 0) col.addView(basmalaLine(bas));
            }
            appendAyahs(pageText, i, j - 1);
            i = j;
        }
        applyMarkFallback(pageText);

        TextView body = new TextView(this);
        body.setText(pageText);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(19));
        body.setTextColor(INK);
        body.setLineSpacing(0f, 0.94f);
        body.setGravity(Gravity.FILL_HORIZONTAL);
        if (Build.VERSION.SDK_INT >= 26) {
            body.setJustificationMode(android.text.Layout.JUSTIFICATION_MODE_INTER_WORD);
        }
        body.setTextDirection(View.TEXT_DIRECTION_RTL);
        if (quranFont != null) body.setTypeface(quranFont);
        body.setMovementMethod(LinkMovementMethod.getInstance());
        body.setPadding(0, dp(6), 0, dp(6));
        col.addView(body);

        sv.setFillViewport(true);
        sv.setVerticalFadingEdgeEnabled(true);
        sv.setFadingEdgeLength(dp(28));
        sv.addView(col);
        box.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setBackgroundColor(0xFFFFFFFF);
        bottom.setPadding(0, dp(6), 0, 0);
        Button prev = navButton("السابقة");
        prev.setEnabled(page > 1);
        prev.setAlpha(page > 1 ? 1f : 0.35f);
        prev.setOnClickListener(v -> showPage(page - 1));
        Button next = navButton("التالية");
        next.setEnabled(page < total);
        next.setAlpha(page < total ? 1f : 0.35f);
        next.setOnClickListener(v -> showPage(page + 1));
        TextView num = new TextView(this);
        num.setText(arabicNumber(page));
        num.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(13));
        num.setTextColor(GOLD);
        num.setGravity(Gravity.CENTER);
        num.setTypeface(Typeface.DEFAULT_BOLD);
        num.setPadding(dp(8), dp(2), dp(8), dp(2));
        GradientDrawable badge = new GradientDrawable();
        badge.setShape(GradientDrawable.OVAL);
        badge.setColor(0xFFF7F0DD);
        badge.setStroke(dp(1), GOLD);
        num.setBackground(badge);
        FrameLayout mid = new FrameLayout(this);
        mid.addView(num, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        bottom.addView(prev);
        bottom.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bottom.addView(next);
        box.addView(bottom);

        frame.addView(box);
        screen = SCREEN_READING;
        setContent(frame);
    }

    private View surahBand(Data.Surah s) {
        TextView tv = new TextView(this);
        tv.setText("سورة " + s.ar);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(17));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(ACCENT);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFF3EBD8);
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), GOLD);
        tv.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private View basmalaLine(String basmala) {
        TextView tv = new TextView(this);
        tv.setText(basmala);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(19));
        tv.setTextColor(GOLD);
        if (quranFont != null) tv.setTypeface(quranFont);
        tv.setGravity(Gravity.CENTER);
        tv.setTextDirection(View.TEXT_DIRECTION_RTL);
        tv.setPadding(0, dp(2), 0, dp(8));
        return tv;
    }

    /** One surah's run of ayahs on this page, justified, with a tappable marker per ayah. */
    /** Appends a run of ayahs to a page paragraph: clickable text plus the gold ayah marker. */
    private void appendAyahs(SpannableStringBuilder sb, int fromG, int toG) {
        for (int g = fromG; g <= toG; g++) {
            final Data.Ayah a = data.flat.get(g - 1);
            final Data.Surah s = data.surahs.get(a.surah - 1);
            int start = sb.length();
            sb.append(a.text);
            sb.append("\u2060");
            int markerStart = sb.length();
            sb.append(arabicNumber(a.number));
            int end = sb.length();
            sb.setSpan(new ClickableSpan() {
                @Override
                public void onClick(View w) { play(s, a); }
                @Override
                public void updateDrawState(TextPaint ds) {
                    ds.setColor(INK);
                    ds.setUnderlineText(false);
                }
            }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new ForegroundColorSpan(GOLD), markerStart, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.append(" ");
        }
    }

    private View ayahBlock(final int surahNo, int fromG, int toG) {
        final Data.Surah s = data.surahs.get(surahNo - 1);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (int g = fromG; g <= toG; g++) {
            final Data.Ayah a = data.flat.get(g - 1);
            int start = sb.length();
            sb.append(a.text);
            // Word joiner: the ayah marker stays on the same line as the words it closes.
            sb.append("\u2060");
            int markerStart = sb.length();
            // The ayah marker is the digits alone: the KFGQPC font folds the digit run
            // into one glyph holding the printed rosette and its number.
            sb.append(arabicNumber(a.number));
            int end = sb.length();
            sb.setSpan(new ClickableSpan() {
                @Override
                public void onClick(View w) { play(s, a); }
                @Override
                public void updateDrawState(TextPaint ds) {
                    ds.setColor(INK);
                    ds.setUnderlineText(false);
                }
            }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new ForegroundColorSpan(GOLD), markerStart, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.append(" ");
        }
        applyMarkFallback(sb);
        TextView tv = new TextView(this);
        tv.setText(sb);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(20));
        tv.setTextColor(INK);
        if (quranFont != null) tv.setTypeface(quranFont);
        tv.setLineSpacing(dp(12), 1.45f);
        tv.setGravity(Gravity.CENTER);
        tv.setMovementMethod(LinkMovementMethod.getInstance());
        tv.setHighlightColor(Color.TRANSPARENT);
        tv.setPadding(dp(6), dp(2), dp(6), dp(12));
        tv.setTextDirection(View.TEXT_DIRECTION_RTL);
        final List<int[]> spans = new ArrayList<>();
        for (int g = fromG; g <= toG; g++) {
            Data.Ayah a = data.flat.get(g - 1);
            spans.add(new int[]{a.surah, a.number});
        }
        tv.setTag(spans);
        final float[] touch = new float[2];
        tv.setOnTouchListener((v, ev) -> {
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                touch[0] = ev.getX();
                touch[1] = ev.getY();
            }
            return false;
        });
        tv.setOnLongClickListener(v -> {
            TextView t = (TextView) v;
            if (t.getLayout() == null) return false;
            int off = t.getOffsetForPosition(touch[0], touch[1]);
            CharSequence cs = t.getText();
            String full = cs.toString();
            // which ayah block does this offset fall in? walk the ayah texts in order
            int cursor = 0, wordNo = 1;
            for (int g = fromG; g <= toG; g++) {
                Data.Ayah a = data.flat.get(g - 1);
                int start = cursor;
                int end = start + a.text.length();
                if (off <= end) {
                    int inAyah = Math.max(0, Math.min(a.text.length(), off - start));
                    wordNo = 1;
                    for (int k = 0; k < inAyah; k++) if (a.text.charAt(k) == ' ') wordNo++;
                    showAyahPanel(a.surah, a.number, wordNo);
                    return true;
                }
                cursor = end + 1 + 1 + arabicNumber(a.number).length() + 1;
            }
            return false;
        });
        // Justification is applied only while the lines are wide enough to hold it:
        // at large text sizes the inter-word gaps push the last word past the frame.
        if (Build.VERSION.SDK_INT >= 26 && scale <= 1.15f) {
            tv.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD);
        }
        return tv;
    }

    /** Tafsir and word meaning over the page, so the reader never loses their place. */
    public void showAyahPanel(int surah, int ayah, int wordNo) {
        View old = findViewById(PANEL_ID);
        if (old != null && old.getParent() instanceof ViewGroup) {
            ((ViewGroup) old.getParent()).removeView(old);
        }
        LinearLayout card = new LinearLayout(this);
        card.setId(PANEL_ID);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        card.setBackgroundColor(0xFFFFFFFF);
        card.setPadding(dp(16), dp(10), dp(16), dp(14));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        String surahName = (surah >= 1 && surah <= data.surahs.size()) ? data.surahs.get(surah - 1).ar : "";
        title.setText(surahName + " · آية " + arabicNumber(ayah));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(INK);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button close = navButton("إغلاق");
        close.setOnClickListener(v -> {
            View p = findViewById(PANEL_ID);
            if (p != null && p.getParent() instanceof ViewGroup) ((ViewGroup) p.getParent()).removeView(p);
        });
        head.addView(close);
        card.addView(head);

        ScrollView sc = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        if (!tafsir.ready()) {
            TextView t = new TextView(this);
            t.setText("التفسير ومعاني الكلمات بيتنزّلوا مرة واحدة (حوالي ٥ ميجا) وبيفضلوا على الجهاز.");
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            t.setTextColor(MUTED);
            body.addView(t);
            final Button dl = navButton("نزّل التفسير");
            dl.setOnClickListener(v -> {
                dl.setEnabled(false);
                dl.setText("بينزل...");
                tafsir.download((ok, msg) -> runOnUiThread(() -> {
                    if (ok) { showAyahPanel(surah, ayah, wordNo); }
                    else { dl.setEnabled(true); dl.setText(msg); }
                }));
            });
            body.addView(dl);
        } else {
            if (wordNo > 0) {
                String m = tafsir.meaning(surah, ayah, wordNo);
                if (m != null) {
                    TextView h = new TextView(this);
                    h.setText("معنى الكلمة");
                    h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                    h.setTextColor(GOLD);
                    body.addView(h);
                    TextView t = new TextView(this);
                    t.setText(m);
                    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                    t.setTextColor(INK);
                    t.setPadding(0, dp(2), 0, dp(10));
                    body.addView(t);
                }
            }
            String tx = tafsir.tafsir(surah, ayah);
            TextView h = new TextView(this);
            h.setText("التفسير الميسّر");
            h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            h.setTextColor(GOLD);
            body.addView(h);
            TextView t = new TextView(this);
            t.setText(tx != null ? tx : "مفيش تفسير للآية دي");
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            t.setTextColor(INK);
            t.setLineSpacing(dp(4), 1.25f);
            body.addView(t);
        }
        sc.addView(body);
        card.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(240)));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        addContentView(card, lp);
    }

    private void play(final Data.Surah s, final Data.Ayah a) {
        stopAudio();
        status.setText("بيتشغل: " + s.ar + " · آية " + a.number);
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA).build());
            player.setOnPreparedListener(MediaPlayer::start);
            player.setOnCompletionListener(mp -> status.setText("خلصت الآية · اضغط آية تانية"));
            player.setOnErrorListener((mp, what, extra) -> {
                status.setText("مش قادر أشغّل الصوت · اتأكد من الإنترنت");
                return true;
            });
            player.setDataSource(Data.audioUrl(s.number, a.number));
            player.prepareAsync();
        } catch (Exception ex) {
            status.setText("مش قادر أشغّل الصوت · اتأكد من الإنترنت");
        }
    }

    private void stopAudio() {
        if (player != null) {
            try { player.release(); } catch (Exception ignored) { }
            player = null;
        }
    }

    // ---------- adhkar ----------

    private void buildAdhkar() {
        screen = SCREEN_ADHKAR;
        final Map<Integer, List<Data.Dhikr>> byChapter = new LinkedHashMap<>();
        for (Data.Dhikr k : data.adhkar) {
            List<Data.Dhikr> l = byChapter.get(k.chapter);
            if (l == null) { l = new ArrayList<>(); byChapter.put(k.chapter, l); }
            l.add(k);
        }
        final List<Integer> keys = new ArrayList<>(byChapter.keySet());

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);

        TextView note = new TextView(this);
        note.setText(arabicNumber(data.adhkar.size()) + " ذكر جاهز من " + arabicNumber(data.adhkarTotal)
                + " · الباقي موقوف لعدم وجود إسناد في المصدر · المصدر وترقيمه في «عن التطبيق والمصادر»");
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        note.setTextColor(MUTED);
        note.setPadding(dp(16), dp(10), dp(16), dp(4));
        wrap.addView(note);

        List<String[]> rows = new ArrayList<>();
        for (Integer key : keys) {
            List<Data.Dhikr> l = byChapter.get(key);
            rows.add(new String[]{"الباب " + arabicNumber(key),
                    arabicNumber(l.size()) + " ذكر", "", l.get(0).chapterTitle});
        }
        ListView lv = listOf(new CardAdapter(rows, false));
        lv.setOnItemClickListener((p, v, pos, id) -> showChapter(byChapter.get(keys.get(pos))));
        wrap.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContent(wrap);
    }

    private void showChapter(final List<Data.Dhikr> entries) {
        screen = SCREEN_CHAPTER;
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(10), dp(12), dp(28));

        Button back = sizeButton("رجوع للأبواب");
        back.setOnClickListener(v -> buildAdhkar());
        col.addView(back);

        int idx = 0;
        for (Data.Dhikr k : entries) {
            idx++;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(16), dp(14), dp(16), dp(14));
            card.setBackground(rounded(CARD, STROKE, 18));

            TextView t = new TextView(this);
            t.setText("الباب " + arabicNumber(k.chapter) + "، الذكر " + arabicNumber(idx)
                    + " من " + arabicNumber(entries.size()));
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(14));
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextColor(ACCENT);
            card.addView(t);

            TextView body = new TextView(this);
            body.setText(k.arabic);
            body.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(21));
            body.setTextColor(INK);
            body.setLineSpacing(dp(7), 1.15f);
            body.setPadding(0, dp(8), 0, 0);
            card.addView(body);

            if (!k.repeatText.isEmpty()) {
                TextView r = new TextView(this);
                r.setText(k.repeatText);
                r.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(13));
                r.setTextColor(GOLD);
                r.setTypeface(Typeface.DEFAULT_BOLD);
                r.setPadding(0, dp(8), 0, 0);
                card.addView(r);
            }

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            col.addView(card, lp);
        }
        sv.addView(col);
        setContent(sv);
    }

    // ---------- prayer ----------

    private void buildPrayer() {
        screen = SCREEN_PRAYER;
        Calendar now = Calendar.getInstance(TimeZone.getTimeZone(TZ_ID));
        int y = now.get(Calendar.YEAR), m = now.get(Calendar.MONTH) + 1, d = now.get(Calendar.DAY_OF_MONTH);
        Qibla.Method method = Qibla.method(methodId);
        double[] t = Prayer.times(y, m, d, placeLat, placeLon, TZ, method.fajr, method.isha);
        double nowH = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;

        int next = -1;
        for (int i = 0; i < t.length; i++) {
            if (!Double.isNaN(t[i]) && t[i] > nowH) { next = i; break; }
        }

        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(10), dp(12), dp(28));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(16), dp(14), dp(16), dp(14));
        head.setBackground(rounded(CARD, STROKE, 18));
        TextView h1 = new TextView(this);
        h1.setText("مواقيت اليوم · " + placeName);
        h1.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(19));
        h1.setTypeface(Typeface.DEFAULT_BOLD);
        h1.setTextColor(INK);
        head.addView(h1);
        TextView h2 = new TextView(this);
        h2.setText("طريقة الحساب: " + method.ar + " · فجر " + arabicDecimal((float) method.fajr)
                + "° · عشاء " + arabicDecimal((float) method.isha) + "°");
        h2.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
        h2.setTextColor(MUTED);
        head.addView(h2);

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        tools.setPadding(0, dp(10), 0, 0);
        Button changePlace = navButton("تغيير المكان");
        changePlace.setOnClickListener(v -> pickPlace());
        tools.addView(changePlace);
        Button changeMethod = navButton("طريقة الحساب");
        changeMethod.setOnClickListener(v -> pickMethod());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = dp(8);
        tools.addView(changeMethod, clp);
        head.addView(tools);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(10);
        col.addView(head, hlp);

        for (int i = 0; i < t.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(14), dp(16), dp(14));
            row.setBackground(rounded(i == next ? 0xFFEFF6F1 : CARD, i == next ? ACCENT : STROKE, 16));

            TextView name = new TextView(this);
            name.setText(Prayer.NAMES_AR[i]);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(17));
            name.setTextColor(i == next ? ACCENT : INK);
            if (i == next) name.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView time = new TextView(this);
            time.setText(Prayer.clock(t[i]));
            time.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(17));
            time.setTextColor(i == next ? ACCENT : INK);
            if (i == next) time.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(time);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            col.addView(row, lp);
        }

        adhanCountdown = new TextView(this);
        adhanCountdown.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(15));
        adhanCountdown.setTextColor(ACCENT);
        adhanCountdown.setTypeface(Typeface.DEFAULT_BOLD);
        adhanCountdown.setPadding(dp(6), dp(10), dp(6), dp(4));
        col.addView(adhanCountdown);
        updateCountdown();
        startTicking();

        TextView note = new TextView(this);
        note.setText("المواقيت محسوبة، مش إعلان. المسجد المحلي ممكن يفرق دقايق.");
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
        note.setTextColor(MUTED);
        note.setPadding(dp(6), 0, dp(6), 0);
        col.addView(note);

        col.addView(qiblaCard(), lp());
        col.addView(adhanCard(), lp());

        sv.addView(col);
        setContent(sv);
        startCompass();
    }

    private void startTicking() {
        ticker.removeCallbacks(tick);
        ticker.post(tick);
    }

    private void stopTicking() {
        ticker.removeCallbacks(tick);
        adhanCountdown = null;
    }

    /** The countdown to the next adhan, kept current while the prayer screen is open. */
    private void updateCountdown() {
        if (adhanCountdown == null) return;
        long now = System.currentTimeMillis();
        long[] next = AdhanTimes.next(this, now);
        if (next == null) {
            adhanCountdown.setText("مفيش مواقيت متاحة");
            return;
        }
        long ms = Math.max(0, next[0] - now);
        long h = ms / 3600000L, m = (ms / 60000L) % 60, sec = (ms / 1000L) % 60;
        String name = AdhanTimes.NAMES_AR[(int) next[1]];
        String clock = Prayer.clock(AdhanTimes.hoursOf(next[0]));
        adhanCountdown.setText("باقي " + h + ":" + two((int) m) + ":" + two((int) sec)
                + " على أذان " + name + " · " + clock);
    }

    /** Latin digits, two places, so the countdown reads like the prayer times next to it. */
    private static String two(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    /** The adhan settings: a master switch, one switch per prayer, the reminder, and a test. */
    private View adhanCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(rounded(CARD, STROKE, 18));

        TextView title = new TextView(this);
        title.setText("الأذان");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(17));
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(INK);
        card.addView(title);

        TextView sub = new TextView(this);
        sub.setText("بيشتغل في معاده حتى لو التطبيق مقفول");
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
        sub.setTextColor(MUTED);
        sub.setPadding(0, dp(3), 0, dp(10));
        card.addView(sub);

        card.addView(switchRow("الأذان", AdhanPrefs.master(this), on -> {
            AdhanPrefs.setMaster(this, on);
            if (on) {
                askNotifications();
                AdhanSchedule.scheduleNext(this);
            } else {
                AdhanSchedule.cancelAll(this);
                stopService(new Intent(this, AdhanService.class));
            }
            buildPrayer();
        }));

        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(4), 0, dp(4));
        for (int i = 0; i < AdhanTimes.NAMES_AR.length; i++) {
            final int idx = i;
            list.addView(switchRow(AdhanTimes.NAMES_AR[i], AdhanPrefs.prayer(this, i), on -> {
                AdhanPrefs.setPrayer(this, idx, on);
                AdhanSchedule.scheduleNext(this);
            }));
        }
        list.setAlpha(AdhanPrefs.master(this) ? 1f : 0.45f);
        card.addView(list);

        TextView reminderLabel = new TextView(this);
        reminderLabel.setText("تنبيه قبل الأذان");
        reminderLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(13));
        reminderLabel.setTextColor(INK);
        reminderLabel.setPadding(0, dp(12), 0, dp(6));
        card.addView(reminderLabel);

        LinearLayout choices = new LinearLayout(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        choices.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int current = AdhanPrefs.reminder(this);
        for (int minutes : AdhanPrefs.REMINDER_CHOICES) {
            final int mins = minutes;
            Button b = navButton(mins == 0 ? "بدون" : arabicNumber(mins) + " د");
            boolean on = current == mins;
            b.setTextColor(on ? 0xFFFFFFFF : ACCENT);
            b.setBackground(rounded(on ? ACCENT : 0xFFF1EEE5, on ? ACCENT : STROKE, 14));
            b.setOnClickListener(v -> {
                AdhanPrefs.setReminder(this, mins);
                AdhanSchedule.scheduleNext(this);
                buildPrayer();
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.leftMargin = dp(6);
            choices.addView(b, cp);
        }
        card.addView(choices);

        if (!AdhanSchedule.canBeExact(this)) {
            TextView warn = new TextView(this);
            warn.setText("أندرويد مش سامح بالمنبه الدقيق، فالوقت ممكن يتأخر شوية.");
            warn.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
            warn.setTextColor(GOLD);
            warn.setPadding(0, dp(10), 0, dp(2));
            card.addView(warn);
            Button allow = navButton("اسمح بالمنبه الدقيق");
            allow.setOnClickListener(v -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try {
                        startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                android.net.Uri.parse("package:" + getPackageName())));
                    } catch (Exception ignored) { }
                }
            });
            card.addView(allow);
        }

        if (AdhanService.playing()) {
            Button stop = navButton("إيقاف الأذان");
            stop.setTextColor(0xFFFFFFFF);
            stop.setBackground(rounded(ACCENT, ACCENT, 14));
            stop.setOnClickListener(v -> {
                stopService(new Intent(this, AdhanService.class));
                buildPrayer();
            });
            card.addView(stop);
        } else {
            Button test = navButton("جرّب الأذان");
            test.setOnClickListener(v -> {
                askNotifications();
                Intent i = new Intent(this, AdhanService.class)
                        .setAction(AdhanSchedule.ACTION_ADHAN).putExtra("prayer", 1);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i);
                else startService(i);
                card.postDelayed(this::buildPrayer, 600);
            });
            card.addView(test);
        }
        return card;
    }

    /** One labelled switch. The label stays readable; the switch sits at the far edge. */
    private View switchRow(String label, boolean on, java.util.function.Consumer<Boolean> changed) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(15));
        t.setTextColor(INK);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final ToggleView sw = new ToggleView(this);
        sw.setOn(on);
        sw.setOnToggle(() -> changed.accept(sw.isOn()));
        row.addView(sw);
        return row;
    }

    private void askNotifications() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 42);
        }
    }

    private LinearLayout.LayoutParams lp() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(12);
        return p;
    }

    private CompassView compass;
    private TextView compassLine;

    /** The qibla: the bearing from this place, on a dial that turns with the phone. */
    private View qiblaCard() {
        float bearing = (float) Qibla.bearing(placeLat, placeLon);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(rounded(CARD, STROKE, 18));

        TextView title = new TextView(this);
        title.setText("القبلة");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(17));
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(INK);
        card.addView(title);

        TextView sub = new TextView(this);
        sub.setText("الكعبة على " + arabicNumber((int) Math.round(bearing)) + "° من الشمال · "
                + arabicNumber((int) Math.round(Qibla.distanceKm(placeLat, placeLon))) + " كم");
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
        sub.setTextColor(MUTED);
        sub.setPadding(0, dp(3), 0, dp(8));
        card.addView(sub);

        compass = new CompassView(this);
        compass.setQibla(bearing);
        boolean hasSensor = compassAvailable();
        compass.setLive(hasSensor);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(210), dp(210));
        cp.gravity = Gravity.CENTER_HORIZONTAL;
        card.addView(compass, cp);

        compassLine = new TextView(this);
        compassLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(12));
        compassLine.setGravity(Gravity.CENTER);
        compassLine.setPadding(0, dp(8), 0, 0);
        compassLine.setTextColor(MUTED);
        if (!hasSensor) {
            // No magnetometer: no needle, no pretending. The bearing is the answer.
            compassLine.setText("البوصلة مش متاحة على الجهاز · القبلة على "
                    + arabicNumber((int) Math.round(bearing)) + "° من الشمال");
        } else {
            compassLine.setText("وجّه الموبايل لحد ما السهم الأخضر يجي عند العلامة");
        }
        card.addView(compassLine);
        return card;
    }

    private boolean compassAvailable() {
        SensorManager sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sm == null) return false;
        return sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null
                || (sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
                && sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null);
    }

    private SensorManager sensors;
    private float[] gravity, geomagnetic;

    private void startCompass() {
        stopCompass();
        if (!compassAvailable()) return;
        sensors = (SensorManager) getSystemService(SENSOR_SERVICE);
        Sensor rot = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if (rot != null) {
            sensors.registerListener(compassListener, rot, SensorManager.SENSOR_DELAY_UI);
        } else {
            sensors.registerListener(compassListener, sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
                    SensorManager.SENSOR_DELAY_UI);
            sensors.registerListener(compassListener, sensors.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD),
                    SensorManager.SENSOR_DELAY_UI);
        }
    }

    private void stopCompass() {
        if (sensors != null) sensors.unregisterListener(compassListener);
        sensors = null;
        gravity = null;
        geomagnetic = null;
    }

    private final SensorEventListener compassListener = new SensorEventListener() {
        @Override
        public void onSensorChanged(SensorEvent e) {
            if (compass == null) return;
            float deg = Float.NaN;
            if (e.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
                float[] r = new float[9], o = new float[3];
                SensorManager.getRotationMatrixFromVector(r, e.values);
                SensorManager.getOrientation(r, o);
                deg = (float) Math.toDegrees(o[0]);
            } else if (e.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
                gravity = e.values.clone();
            } else if (e.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
                geomagnetic = e.values.clone();
            }
            if (Float.isNaN(deg) && gravity != null && geomagnetic != null) {
                float[] r = new float[9], o = new float[3];
                if (SensorManager.getRotationMatrix(r, null, gravity, geomagnetic)) {
                    SensorManager.getOrientation(r, o);
                    deg = (float) Math.toDegrees(o[0]);
                }
            }
            if (Float.isNaN(deg)) return;
            compass.setHeading(deg);
            if (compassLine != null) {
                compassLine.setText(compass.facing()
                        ? "أنت في اتجاه القبلة"
                        : "أنت على " + arabicNumber((int) Math.round((deg + 360) % 360)) + "°");
                compassLine.setTextColor(compass.facing() ? ACCENT : MUTED);
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) { }
    };

    // ---------- place and method ----------

    private void savePlace() {
        prefs.edit().putString("placeName", placeName)
                .putFloat("placeLat", (float) placeLat)
                .putFloat("placeLon", (float) placeLon)
                .putInt("methodId", methodId).apply();
    }

    private void loadPlace() {
        placeName = prefs.getString("placeName", "القاهرة");
        placeLat = prefs.getFloat("placeLat", (float) LAT);
        placeLon = prefs.getFloat("placeLon", (float) LON);
        methodId = prefs.getInt("methodId", 5);
    }

    private void pickPlace() {
        final String[] items = new String[CITIES.length + 1];
        items[0] = "موقعي الحالي (GPS)";
        for (int i = 0; i < CITIES.length; i++) items[i + 1] = CITIES[i][0];
        new android.app.AlertDialog.Builder(this)
                .setTitle("المكان اللي المواقيت تتحسب له")
                .setItems(items, (d, which) -> {
                    if (which == 0) { useMyLocation(); return; }
                    String[] c = CITIES[which - 1];
                    placeName = c[0];
                    placeLat = Double.parseDouble(c[1]);
                    placeLon = Double.parseDouble(c[2]);
                    savePlace();
                    buildPrayer();
                })
                .show();
    }

    private void pickMethod() {
        final String[] items = new String[Qibla.METHODS.length];
        for (int i = 0; i < Qibla.METHODS.length; i++) items[i] = Qibla.METHODS[i].ar;
        new android.app.AlertDialog.Builder(this)
                .setTitle("طريقة الحساب")
                .setItems(items, (d, which) -> {
                    methodId = Qibla.METHODS[which].id;
                    savePlace();
                    buildPrayer();
                })
                .show();
    }

    /** Asks for the location permission the first time, then takes one fix. */
    private void useMyLocation() {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 41);
            return;
        }
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (lm == null) return;
        Location last = null;
        try {
            last = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            if (last == null) last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
        } catch (SecurityException ignored) { }
        if (last != null) { takeFix(last); return; }
        try {
            lm.requestSingleUpdate(LocationManager.NETWORK_PROVIDER, new LocationListener() {
                @Override public void onLocationChanged(Location l) { takeFix(l); }
                @Override public void onStatusChanged(String p, int s, android.os.Bundle b) { }
                @Override public void onProviderEnabled(String p) { }
                @Override public void onProviderDisabled(String p) { }
            }, getMainLooper());
        } catch (SecurityException ignored) { }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == 41) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) useMyLocation();
            else if (status != null) status.setText("من غير إذن الموقع، اختار مدينتك من القايمة");
        }
    }

    private void takeFix(Location l) {
        placeLat = l.getLatitude();
        placeLon = l.getLongitude();
        placeName = "موقعي الحالي";
        try {
            if (Geocoder.isPresent()) {
                List<android.location.Address> a = new Geocoder(this, new Locale("ar")).getFromLocation(placeLat, placeLon, 1);
                if (a != null && !a.isEmpty()) {
                    android.location.Address ad = a.get(0);
                    String city = ad.getLocality() != null ? ad.getLocality() : ad.getSubAdminArea();
                    if (city != null && city.length() > 0) placeName = city;
                }
            }
        } catch (Exception ignored) { }
        savePlace();
        buildPrayer();
    }

    // ---------- days ----------

    private void buildDays() {
        screen = SCREEN_DAYS;
        Calendar now = Calendar.getInstance(TimeZone.getTimeZone(TZ_ID));
        String today = String.format(java.util.Locale.US, "%04d-%02d-%02d",
                now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));

        List<Data.Occ> upcoming = new ArrayList<>();
        for (Data.Occ o : data.occurrences) {
            if (o.date.compareTo(today) >= 0) upcoming.add(o);
        }
        upcoming.sort((a, b) -> a.date.compareTo(b.date));

        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(10), dp(12), dp(28));

        TextView note = new TextView(this);
        note.setText("المتوقع محسوب · والمؤكد بس اللي دار الإفتاء أعلنته");
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
        note.setTextColor(MUTED);
        note.setPadding(dp(6), dp(6), dp(6), dp(8));
        col.addView(note);

        int shown = 0;
        for (Data.Occ o : upcoming) {
            if (shown++ >= 30) break;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(16), dp(12), dp(16), dp(12));
            card.setBackground(rounded(CARD, STROKE, 16));

            TextView name = new TextView(this);
            name.setText(o.nameAr);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(16));
            name.setTextColor(INK);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            card.addView(name);

            TextView when = new TextView(this);
            when.setText(o.date + " · " + ("confirmed".equals(o.label) ? "مؤكد" : "متوقع"));
            when.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(12));
            when.setTextColor("confirmed".equals(o.label) ? ACCENT : MUTED);
            when.setPadding(0, dp(3), 0, 0);
            card.addView(when);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            col.addView(card, lp);
        }
        if (shown == 0) {
            TextView tv = new TextView(this);
            tv.setText("مفيش مناسبات في المدى المحسوب.");
            tv.setTextColor(MUTED);
            col.addView(tv);
        }
        sv.addView(col);
        setContent(sv);
    }

    // ---------- building blocks ----------

    private ListView listOf(BaseAdapter adapter) {
        ListView lv = new ListView(this);
        lv.setDivider(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        lv.setDividerHeight(dp(8));
        lv.setClipToPadding(false);
        lv.setPadding(dp(12), dp(10), dp(12), dp(20));
        lv.setAdapter(adapter);
        return lv;
    }

    /** Two-line card row: title, muted subtitle, optional badge number. */
    private class CardAdapter extends BaseAdapter {
        private final List<String[]> rows;
        private final boolean badge;
        CardAdapter(List<String[]> rows, boolean badge) {
            this.rows = rows;
            this.badge = badge;
        }
        public int getCount() { return rows.size(); }
        public Object getItem(int i) { return rows.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int i, View convertView, ViewGroup parent) {
            String[] r = rows.get(i);
            LinearLayout card = new LinearLayout(MainActivity.this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            card.setBackground(rounded(CARD, STROKE, 16));

            if (badge && r.length > 2 && !r[2].isEmpty()) {
                TextView num = new TextView(MainActivity.this);
                num.setText(r[2]);
                num.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(13));
                num.setTextColor(GOLD);
                num.setGravity(Gravity.CENTER);
                num.setPadding(0, 0, dp(12), 0);
                card.addView(num);
            }

            LinearLayout text = new LinearLayout(MainActivity.this);
            text.setOrientation(LinearLayout.VERTICAL);
            TextView t = new TextView(MainActivity.this);
            t.setText(r[0]);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(18));
            t.setTextColor(INK);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            text.addView(t);
            TextView s = new TextView(MainActivity.this);
            s.setText(r[1]);
            s.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(12));
            s.setTextColor(MUTED);
            s.setPadding(0, dp(2), 0, 0);
            text.addView(s);
            if (r.length > 3 && !r[3].isEmpty()) {
                TextView e = new TextView(MainActivity.this);
                e.setText(r[3]);
                e.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
                e.setTextColor(MUTED);
                e.setTextDirection(View.TEXT_DIRECTION_LTR);
                e.setGravity(Gravity.LEFT);
                e.setPadding(0, dp(3), 0, 0);
                text.addView(e);
            }
            card.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            return card;
        }
    }

    private Button navButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
        b.setTextColor(ACCENT);
        b.setPadding(dp(10), dp(2), dp(10), dp(2));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setBackground(rounded(0xFFF3EDE0, STROKE, 12));
        return b;
    }

    private Button sizeButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setTextColor(ACCENT);
        b.setPadding(dp(10), dp(3), dp(10), dp(3));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setBackground(rounded(0xFFF1EEE5, STROKE, 14));
        return b;
    }

    private GradientDrawable rounded(int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        g.setStroke(dp(1), stroke);
        return g;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    /** base is in sp so the phone's own font scale still applies on top of the in-app control. */
    private float sp(float base) {
        return base * scale;
    }

    private String methodArabic() {
        if (data.methodName.toLowerCase(java.util.Locale.US).contains("egyptian"))
            return "الهيئة المصرية العامة للمساحة";
        return data.methodName;
    }

    public static String arabicNumber(int n) {
        return arabicNumberStr(String.valueOf(n));
    }

    private static String arabicDecimal(double v) {
        return arabicNumberStr(String.format(java.util.Locale.US, "%.1f", v));
    }

    private static String arabicNumberStr(String s) {
        String digits = "0123456789";
        String arabic = "٠١٢٣٤٥٦٧٨٩";
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            int i = digits.indexOf(c);
            sb.append(i >= 0 ? arabic.charAt(i) : c);
        }
        return sb.toString();
    }

    @Override
    protected void onPause() {
        stopCompass();
        stopTicking();
        super.onPause();
    }

    protected void onDestroy() {
        stopCompass();
        stopTicking();
        stopAudio();
        super.onDestroy();
    }
}
