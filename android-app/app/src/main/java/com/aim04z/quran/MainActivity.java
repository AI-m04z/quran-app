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

    // One set of names, two sets of values: the day palette the reader knows, and a night palette
    // for a dark room. The printed plate itself is never touched; see applyTheme().
    private int BG = 0xFFFFFFFF;
    private int LINE = 0xFFE9E4D8;
    private int CARD = 0xFFFFFFFF;
    private int INK = 0xFF1C1B19;
    private int MUTED = 0xFF7A7469;
    private int ACCENT = 0xFF0E6B4F;
    private int GOLD = 0xFF9C7B33;
    private int STROKE = 0xFFE6DFD0;
    private int BAR = 0xF7FFFFFF;      // the bars above and below the page
    private int CHIP = 0xFFF3EDE0;     // buttons and badges
    private int FIELD = 0xFFF7F3E9;    // the search field
    private int RULE = 0x14000000;     // hairlines inside cards
    private boolean night = false;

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
    /** The recitation, with its own controls, audio focus and a copy of each ayah on the device. */
    private Recitation recitation;
    /** The bar that shows what is playing, with pause and stop. */
    private LinearLayout playerBar;
    private TextView playerLabel;
    private Button playerToggle;
    private Button playerContinuous;
    /** KFGQPC HAFS Uthmanic Script, bundled unmodified under its own licence. */
    private Typeface quranFont;
    private int tab = 0;
    /** The tab he asked for while the data was still loading, applied as soon as it is in. */
    private int pendingTab = 0;
    private int page = 1;
    /** true = printed page images, false = the flowing text page. */
    private boolean imageMode = true;
    private boolean barsHidden = false;
    private View headerBar, tabBar;
    /** The reading screen runs without the app's title block, the way a printed mushaf is read. */
    private boolean headerAllowed = true;
    private int indexMode = 0;
    private String indexQuery = "";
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
        applyTheme();
        loadPlace();
        tafsir = new TafsirStore(this);
        tafsir.ensurePack();
        recitation = new Recitation(this);
        recitation.setListener(state -> runOnUiThread(() -> updatePlayerBar()));
        recitation.setContinuous(prefs.getBoolean("continuous", true));
        recitation.setQueue(this::neighbourAyah);
        scale = prefs.getFloat("scale", 1f);
        checkForUpdate();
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
        header.setPadding(dp(16), dp(14), dp(12), dp(4));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("القرآن الكريم");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(INK);
        titles.addView(title);
        TextView sub = new TextView(this);
        sub.setText("مصحف · أذكار · مواقيت");
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(MUTED);
        titles.addView(sub);
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(header);
        headerBar = header;

        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setBackground(new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{
                new android.graphics.drawable.ColorDrawable(BAR),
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
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, chromeSp(14));
            b.setBackgroundColor(Color.TRANSPARENT);
            b.setPadding(dp(14), dp(8), dp(14), dp(8));
            // a tab is a touch target before it is a label: 48dp tall, whatever the text size
            b.setMinHeight(dp(48));
            b.setMinimumHeight(dp(48));
            b.setMinWidth(dp(48));
            b.setMinimumWidth(dp(48));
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
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, chromeSp(12));
        status.setTextColor(MUTED);
        status.setPadding(dp(16), dp(6), dp(16), dp(10));
        status.setText("جاهز");
        status.setMaxLines(2);
        status.setEllipsize(TextUtils.TruncateAt.END);
        root.addView(status);

        setContentView(root);
        // Android 15 draws every app edge to edge whatever the app asks for, so the bars and the
        // status line would sit under the system status bar and the navigation bar. The tab row
        // is the first thing under the status bar on the reading screen, and a tab whose top half
        // is under the clock is a tab that does not answer a touch. Inset the whole root once.
        applyWindowInsets(root);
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
                                showTab(pendingTab);
                                refreshCalendar();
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

    /**
     * Day or night, following the phone by default with a manual override in the sources screen.
     * The page image is drawn exactly as printed in both: night darkens the chrome and the surface
     * around the plate, and nothing is inverted, tinted or recoloured.
     */
    private void applyTheme() {
        clearNeighbourPages();
        String mode = prefs.getString("theme", "auto");
        if ("night".equals(mode)) night = true;
        else if ("day".equals(mode)) night = false;
        else night = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        if (night) {
            BG = 0xFF131110; CARD = 0xFF1C1917; INK = 0xFFEDE7DA; MUTED = 0xFFA09889;
            ACCENT = 0xFF5FB894; GOLD = 0xFFC9A24A; STROKE = 0xFF332E27; LINE = 0xFF2B2721;
            BAR = 0xF214110F; CHIP = 0xFF262119; FIELD = 0xFF1E1A16; RULE = 0x22FFFFFF;
        } else {
            BG = 0xFFFFFFFF; CARD = 0xFFFFFFFF; INK = 0xFF1C1B19; MUTED = 0xFF7A7469;
            ACCENT = 0xFF0E6B4F; GOLD = 0xFF9C7B33; STROKE = 0xFFE6DFD0; LINE = 0xFFE9E4D8;
            BAR = 0xF7FFFFFF; CHIP = 0xFFF3EDE0; FIELD = 0xFFF7F3E9; RULE = 0x14000000;
        }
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
            scaleLabel.setText(Math.round(scale * 100) + "%");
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

    /** The tab bar shows which of the four screens is underneath, index and sources included. */
    private void highlightTab(int i) {
        for (int k = 0; k < tabs.length; k++) {
            if (tabs[k] == null) continue;
            tabs[k].setTextColor(k == i ? ACCENT : MUTED);
            tabs[k].setTypeface(k == i ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private void showTab(int i) {
        if (data == null) {
            // The data is still being read on the first launch. The tab still answers: it marks
            // itself and says what it is waiting for, instead of swallowing the touch.
            tab = i;
            pendingTab = i;
            highlightTab(i);
            TextView wait = new TextView(this);
            wait.setText("بيفتح البيانات…");
            wait.setTextSize(TypedValue.COMPLEX_UNIT_SP, chromeSp(16));
            wait.setTextColor(MUTED);
            wait.setPadding(dp(16), dp(24), dp(16), dp(16));
            setContent(wait);
            return;
        }
        pendingTab = i;
        tab = i;
        highlightTab(i);
        // The player bar lives inside the content the tab owns, so leaving the reading screen takes
        // the controls off screen while the recitation keeps playing: audio with no visible way to
        // pause or stop it. Reading is not a background player, so leaving the tab ends it, the
        // same way opening the index does. Turning a page does not, which is what he asked for.
        if (i != 0) stopAudio();
        content.removeAllViews();
        stopTicking();
        if (i == 0) buildRead();
        else if (i == 1) buildAdhkar();
        else if (i == 2) buildPrayer();
        else buildDays();
        // the title block belongs to every screen but the reading screen
        showBars(true);
    }

    // ---------- mushaf ----------

    private void buildRead() {
        showPage(prefs.getInt("page", 1));
    }

    /** The surah index: it only jumps into the page view, it is not the reading surface. */
    private void buildIndex() { buildIndex(indexMode); }

    /**
     * The way into the text, the way every leading mushaf app does it: jump by surah, by juz or by
     * page, the places the reader marked, and a search over the ayah text itself.
     */
    private void buildIndex(final int mode) {
        if (data == null) return;
        screen = SCREEN_INDEX;
        headerAllowed = true;
        highlightTab(0);
        indexMode = mode;

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        wrap.setBackgroundColor(BG);
        wrap.setPadding(dp(10), dp(8), dp(10), 0);

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);

        final android.widget.EditText search = new android.widget.EditText(this);
        search.setSingleLine(true);
        search.setHint("ابحث في القرآن");
        search.setText(indexQuery);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        search.setTextColor(INK);
        search.setBackground(rounded(FIELD, STROKE, 14));
        search.setPadding(dp(12), dp(8), dp(12), dp(8));
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v, actionId, ev) -> {
            indexQuery = search.getText().toString().trim();
            if (!indexQuery.isEmpty()) buildIndex(4);
            return true;
        });
        searchRow.addView(search, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button go = navButton("ابحث");
        go.setOnClickListener(v -> {
            indexQuery = search.getText().toString().trim();
            if (!indexQuery.isEmpty()) buildIndex(4);
        });
        LinearLayout.LayoutParams goLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        goLp.setMargins(dp(6), 0, 0, 0);
        searchRow.addView(go, goLp);
        wrap.addView(searchRow);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        String[] labels = {"السور", "الأجزاء", "الصفحات", "العلامات"};
        for (int k = 0; k < labels.length; k++) {
            final int m = k;
            Button b = navButton(labels[k]);
            if (k == mode) { b.setTextColor(ACCENT); b.setTypeface(Typeface.DEFAULT_BOLD); }
            b.setOnClickListener(v -> { indexQuery = ""; buildIndex(m); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(2), dp(6), dp(2), dp(6));
            row.addView(b, lp);
        }
        wrap.addView(row);

        List<String[]> rows = new ArrayList<>();
        final List<Integer> target = new ArrayList<>();
        if (mode == 0) {
            for (Data.Surah su : data.surahs) {
                rows.add(new String[]{su.ar, su.tr + " · " + arabicNumber(su.ayahCount) + " آية · "
                        + ("Meccan".equals(su.revelation) ? "مكية" : "مدنية")
                        + " · صفحة " + arabicNumber(data.pageOfSurah(su.number)), arabicNumber(su.number)});
                target.add(data.pageOfSurah(su.number));
            }
        } else if (mode == 1) {
            for (int j = 0; j < data.juzStart.length; j++) {
                int pg = data.pageOf(data.juzStart[j]);
                String surah = data.surahs.get(data.flat.get(data.juzStart[j] - 1).surah - 1).ar;
                rows.add(new String[]{"الجزء " + arabicNumber(j + 1),
                        "يبدأ في صفحة " + arabicNumber(pg) + " · " + surah, arabicNumber(j + 1)});
                target.add(pg);
            }
        } else if (mode == 2) {
            for (int pg = 1; pg <= data.pageStart.length; pg++) {
                String surah = data.surahs.get(data.flat.get(data.pageStart[pg - 1] - 1).surah - 1).ar;
                rows.add(new String[]{"صفحة " + arabicNumber(pg), surah, arabicNumber(pg)});
                target.add(pg);
            }
        } else if (mode == 3) {
            List<Integer> saved = new ArrayList<>();
            for (String k : bookmarks()) {
                int c = k.indexOf(':');
                if (c <= 0) continue;
                try {
                    int su = Integer.parseInt(k.substring(0, c));
                    int ay = Integer.parseInt(k.substring(c + 1));
                    if (su >= 1 && su <= data.surahs.size()) {
                        saved.add(data.surahs.get(su - 1).firstGlobal + ay - 1);
                    }
                } catch (NumberFormatException ignored) { }
            }
            java.util.Collections.sort(saved);
            for (int g : saved) {
                Data.Ayah a = data.flat.get(g - 1);
                rows.add(new String[]{data.surahs.get(a.surah - 1).ar + " · " + arabicNumber(a.number),
                        "صفحة " + arabicNumber(data.pageOf(g)), ""});
                target.add(data.pageOf(g));
            }
        } else {
            String q = fold(indexQuery);
            if (!q.isEmpty()) {
                for (Data.Ayah a : data.flat) {
                    if (fold(a.text).contains(q)) {
                        rows.add(new String[]{data.surahs.get(a.surah - 1).ar + " · "
                                + arabicNumber(a.surah) + ":" + arabicNumber(a.number),
                                a.text.length() > 90 ? a.text.substring(0, 90) + "…" : a.text, ""});
                        target.add(data.pageOf(a.global));
                        if (rows.size() >= 200) break;
                    }
                }
            }
        }

        if (rows.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(mode == 4 ? (indexQuery.isEmpty() ? "اكتب كلمة وابحث" : "مفيش نتيجة للبحث")
                    : "مفيش علامات محفوظة · اضغط مطولًا على آية واختار حفظ علامة");
            none.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            none.setTextColor(MUTED);
            none.setGravity(Gravity.CENTER);
            none.setPadding(dp(16), dp(28), dp(16), 0);
            wrap.addView(none);
        }

        ListView lv = listOf(new CardAdapter(rows, true));
        // the list stops above the sources bar and keeps its own bottom padding blank
        lv.setClipToPadding(true);
        lv.setOnItemClickListener((pa, v, pos, id) -> showPage(target.get(pos)));
        wrap.addView(lv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Button about = navButton("عن التطبيق والمصادر");
        about.setOnClickListener(v -> buildAbout());
        LinearLayout.LayoutParams aboutLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aboutLp.setMargins(0, dp(10), 0, dp(8));
        wrap.addView(about, aboutLp);
        setContent(wrap);
        showBars(true);
    }

    /** The places the reader marked, as "surah:ayah". */
    private java.util.Set<String> bookmarks() {
        return new java.util.HashSet<>(prefs.getStringSet("bookmarks", new java.util.HashSet<>()));
    }

    private void toggleBookmark(int surah, int ayah) {
        java.util.Set<String> set = bookmarks();
        String key = surah + ":" + ayah;
        if (!set.remove(key)) set.add(key);
        prefs.edit().putStringSet("bookmarks", set).apply();
    }

    private boolean isBookmarked(int surah, int ayah) {
        return bookmarks().contains(surah + ":" + ayah);
    }

    /** Arabic folded to the letters a reader types: no marks, and the alef and hamza forms unified. */
    private static String fold(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x064B && c <= 0x0652) continue;
            if (c >= 0x06D6 && c <= 0x06ED) continue;
            if (c == 0x0670 || c == 0x0640) continue;
            if (c == '\u0623' || c == '\u0625' || c == '\u0622' || c == '\u0671') c = '\u0627';
            else if (c == '\u0649') c = '\u064A';
            else if (c == '\u0629') c = '\u0647';
            else if (c == '\u0624') c = '\u0648';
            else if (c == '\u0626') c = '\u064A';
            b.append(c);
        }
        return b.toString();
    }

    public void buildAbout() {
        screen = SCREEN_ABOUT;
        headerAllowed = true;
        // Settings belongs to the reading screen, which is where it is opened from. Highlighting
        // المناسبات here made the tab bar claim a screen that was not on the phone.
        highlightTab(0);
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setPadding(dp(16), dp(12), dp(16), dp(28));
        col.setBackgroundColor(BG);

        Button back = sizeButton("رجوع");
        back.setOnClickListener(v -> { if (imageMode) showPageImage(page); else buildIndex(); });
        col.addView(back);

        LinearLayout sizeRow = new LinearLayout(this);
        sizeRow.setOrientation(LinearLayout.HORIZONTAL);
        sizeRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        sizeRow.setGravity(Gravity.CENTER_VERTICAL);
        sizeRow.setPadding(0, dp(12), 0, 0);
        TextView sizeTitle = new TextView(this);
        sizeTitle.setText("حجم خط الأذكار والتفسير");
        sizeTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sizeTitle.setTextColor(INK);
        sizeRow.addView(sizeTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView sizeValue = new TextView(this);
        sizeValue.setText(Math.round(scale * 100) + "%");
        sizeValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sizeValue.setTextColor(MUTED);
        sizeValue.setPadding(dp(6), 0, dp(6), 0);
        Button smaller = sizeButton("أ-");
        smaller.setOnClickListener(v -> {
            changeScale(-0.1f);
            sizeValue.setText(Math.round(scale * 100) + "%");
        });
        Button bigger = sizeButton("أ+");
        bigger.setOnClickListener(v -> {
            changeScale(0.1f);
            sizeValue.setText(Math.round(scale * 100) + "%");
        });
        sizeRow.addView(smaller);
        sizeRow.addView(sizeValue);
        sizeRow.addView(bigger);
        col.addView(sizeRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout reciterRow = new LinearLayout(this);
        reciterRow.setOrientation(LinearLayout.VERTICAL);
        reciterRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        reciterRow.setPadding(0, dp(10), 0, 0);
        TextView reciterTitle = new TextView(this);
        reciterTitle.setText("القارئ");
        reciterTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, chromeSp(14));
        reciterTitle.setTextColor(INK);
        reciterRow.addView(reciterTitle);
        LinearLayout reciterButtons = new LinearLayout(this);
        reciterButtons.setOrientation(LinearLayout.HORIZONTAL);
        reciterButtons.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        String currentReciter = prefs.getString("reciter", "Alafasy_128kbps");
        for (String[] r : Data.RECITERS) {
            final String id = r[0];
            Button b = sizeButton(r[1]);
            boolean on = id.equals(currentReciter);
            b.setTextColor(on ? (night ? 0xFF131110 : 0xFFFFFFFF) : ACCENT);
            b.setBackground(rounded(on ? ACCENT : CHIP, on ? ACCENT : STROKE, 14));
            b.setOnClickListener(v -> {
                prefs.edit().putString("reciter", id).apply();
                recitation.stop();
                buildAbout();
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.setMargins(dp(4), dp(6), 0, 0);
            reciterButtons.addView(b, rlp);
        }
        // Five reciters do not fit across a phone, and a row that clips its last buttons is a row
        // that cannot be used. They scroll sideways instead.
        HorizontalScrollView reciterScroll = new HorizontalScrollView(this);
        reciterScroll.setHorizontalScrollBarEnabled(false);
        reciterScroll.addView(reciterButtons);
        reciterRow.addView(reciterScroll);
        col.addView(reciterRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout fillRow = new LinearLayout(this);
        fillRow.setOrientation(LinearLayout.HORIZONTAL);
        fillRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        fillRow.setGravity(Gravity.CENTER_VERTICAL);
        fillRow.setPadding(0, dp(10), 0, 0);
        TextView fillTitle = new TextView(this);
        fillTitle.setText("الصفحة تملأ الشاشة");
        fillTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, chromeSp(14));
        fillTitle.setTextColor(INK);
        fillRow.addView(fillTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final boolean fillOn = prefs.getBoolean("fillHeight", false);
        for (int m = 0; m < 2; m++) {
            final boolean on = m == 0;
            Button b = sizeButton(on ? "مقصوصة" : "كاملة");
            boolean chosen = on == fillOn;
            b.setTextColor(chosen ? (night ? 0xFF131110 : 0xFFFFFFFF) : ACCENT);
            b.setBackground(rounded(chosen ? ACCENT : CHIP, chosen ? ACCENT : STROKE, 14));
            b.setOnClickListener(v -> {
                prefs.edit().putBoolean("fillHeight", on).apply();
                buildAbout();
            });
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.setMargins(dp(4), 0, 0, 0);
            fillRow.addView(b, flp);
        }
        col.addView(fillRow);

        LinearLayout themeRow = new LinearLayout(this);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        themeRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        themeRow.setGravity(Gravity.CENTER_VERTICAL);
        themeRow.setPadding(0, dp(10), 0, 0);
        TextView themeTitle = new TextView(this);
        themeTitle.setText("المظهر");
        themeTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        themeTitle.setTextColor(INK);
        themeRow.addView(themeTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final String[] modes = {"auto", "day", "night"};
        final String[] modeLabels = {"تلقائي", "نهاري", "ليلي"};
        String current = prefs.getString("theme", "auto");
        for (int m = 0; m < modes.length; m++) {
            final String mode = modes[m];
            Button b = sizeButton(modeLabels[m]);
            boolean on = mode.equals(current);
            b.setTextColor(on ? (night ? 0xFF131110 : 0xFFFFFFFF) : ACCENT);
            b.setBackground(rounded(on ? ACCENT : CHIP, on ? ACCENT : STROKE, 14));
            b.setOnClickListener(v -> {
                prefs.edit().putString("theme", mode).apply();
                applyTheme();
                buildAbout();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(4), 0, 0, 0);
            themeRow.addView(b, lp);
        }
        col.addView(themeRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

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
            {"ترقيم الأذكار ودرجاتها", "كل ذكر محفوظ في بيانات التطبيق برقمه في حصن المسلم (hisn_number) كما نشره المصدر، والرقم اللي على الكارت هو ترتيبه داخل الباب مش رقم الكتاب. والدرجة اللي على الكارت منقولة من مصدر نشرها باسمه ورقمه، ومتحقّق منها في ناشر تانٍ بنفس الرقم. والذكر اللي ما اتحققش من مصدرين مش داخل التطبيق خالص، وما فيش ذكر على الكارت من غير مرجع."},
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
                link.setTextColor(ACCENT);
                link.setAutoLinkMask(android.text.util.Linkify.WEB_URLS);
                link.setPadding(0, dp(4), 0, 0);
                col.addView(link);
            }
        }
        sv.addView(col);
        setContent(sv);
        showBars(true);
    }

    private void showPage(int p) {
        if (imageMode && plateAvailable(p)) { showPageImage(p); return; }
        // A page whose printed plate is not in the app yet opens as text, with a plain line saying
        // so, rather than as a blank page. Nothing is drawn to fill the gap.
        showTextPage(p, imageMode ? MISSING_PLATE : null);
    }

    static final String MISSING_PLATE =
            "الصفحة المطبوعة مش متاحة للتطبيق لسه · النص كامل ومظبوط، بس الوش المطبوع مش متضاف.";

    /** True when this page's printed plate is actually in the app. */
    private boolean plateAvailable(int p) {
        String name = p < 10 ? "00" + p : (p < 100 ? "0" + p : "" + p);
        try (InputStream in = getAssets().open("pages/" + name + ".webp")) {
            byte[] head = new byte[12];
            int n = in.read(head);
            // a WebP file starts with RIFF....WEBP; a zero-byte placeholder does not
            return n == 12 && head[0] == 'R' && head[1] == 'I' && head[2] == 'F' && head[3] == 'F'
                    && head[8] == 'W' && head[9] == 'E' && head[10] == 'B' && head[11] == 'P';
        } catch (Exception e) {
            return false;
        }
    }

    /** The printed page of the Madinah Mushaf: the Complex's own artwork, nothing redrawn. */
    private void showPageImage(int p) {
        if (data == null) return;
        headerAllowed = false;
        final int total = data.pageStart.length;
        page = Math.max(1, Math.min(total, p));
        prefs.edit().putInt("page", page).apply();
        // The recitation is not stopped here. A reader who starts a surah and then turns the page
        // to follow it was losing the audio on the first turn; the page is where he is reading,
        // not a reason to stop what he pressed play on. It stops when he leaves the reading
        // surface, changes the reciter, or presses stop.

        // The bars sit above and below the page rather than on top of it, so the plate's own
        // printed header and footer are never covered. Hiding the bars lets the page fill the screen.
        LinearLayout frame = new LinearLayout(this);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setBackgroundColor(BG);

        final PageView pv = new PageView(this);
        // the app's own size control applies to the plate too, from 100% up
        pv.setZoomSeed(Math.max(1f, scale));
        pv.setFillHeight(prefs.getBoolean("fillHeight", false));
        pv.setBackgroundColor(BG);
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
        top.setBackgroundColor(BAR);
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
        Button smaller = navButton("أ-");
        smaller.setOnClickListener(v -> changeScale(-0.1f));
        top.addView(smaller);
        Button bigger = navButton("أ+");
        bigger.setOnClickListener(v -> changeScale(0.1f));
        top.addView(bigger);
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
        bottom.setBackgroundColor(BAR);   // themed, so the footer is dark at night too
        bottom.setPadding(dp(8), dp(4), dp(8), dp(4));
        Button prev = navButton("السابقة");
        prev.setEnabled(page > 1);
        prev.setAlpha(page > 1 ? 1f : 0.35f);
        prev.setOnClickListener(v -> openPage(page - 1));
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
        next.setOnClickListener(v -> openPage(page + 1));
        bottom.addView(next);

        frame.addView(top, 0, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        playerBar = (LinearLayout) playerBarView();
        frame.addView(playerBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        // One quiet line, only when a newer release exists. Tapping it opens the release page.
        updateLine = new TextView(this);
        updateLine.setText("فيه إصدار أحدث: " + (newerTag == null ? "" : newerTag));
        updateLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
        updateLine.setTextColor(GOLD);
        updateLine.setGravity(Gravity.CENTER);
        updateLine.setPadding(dp(8), dp(4), dp(8), dp(4));
        updateLine.setVisibility(newerTag == null ? View.GONE : View.VISIBLE);
        updateLine.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(UpdateCheck.RELEASES_URL)));
            } catch (Exception ignored) { }
        });
        frame.addView(updateLine, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        frame.addView(bottom, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        updatePlayerBar();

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
            public void onPageTurn(int delta) {
                // Turn the page in the surface that asked for it. Rebuilding the screen from
                // inside its own draw pass left the new view without touch, which is why the
                // first swipe worked and the next one did nothing on a real phone.
                openPage(page + delta);
            }
        });

        pageView = pv;
        pageWhere = where;
        pageNum = num;
        pagePrev = prev;
        pageNext = next;
        openPage(page);
        setContent(frame);
        showBars(!barsHidden);
    }

    /**
     * Opens a page in the reading surface that is already on screen: same view, same listeners,
     * new plate. Everything a page turn needs, and nothing that detaches the view mid-draw.
     */
    private void openPage(int p) {
        if (data == null || pageView == null) return;
        int total = data.pageStart.length;
        int next = Math.max(1, Math.min(total, p));
        page = next;
        prefs.edit().putInt("page", page).apply();
        loadInto(pageView, page);
        if (pageWhere != null) {
            pageWhere.setText("صفحة " + arabicNumber(page) + " من " + arabicNumber(total));
        }
        if (pageNum != null) pageNum.setText(arabicNumber(page));
        if (pagePrev != null) {
            pagePrev.setEnabled(page > 1);
            pagePrev.setAlpha(page > 1 ? 1f : 0.35f);
        }
        if (pageNext != null) {
            pageNext.setEnabled(page < total);
            pageNext.setAlpha(page < total ? 1f : 0.35f);
        }
        // Keep a few plates, not only this page's two neighbours. Swiping right and left again
        // and again asks for the same handful of pages over and over; dropping everything but the
        // immediate neighbours on every turn meant the page the finger had just left was thrown
        // away and had to be decoded on the drawing thread on the way back, which is what made the
        // gesture stall. The trim below keeps six and never drops the page or either neighbour.
        trimNeighbourPages(page);
        decodeInBackground(page - 1);
        decodeInBackground(page + 1);
    }

    private View topBarRef, bottomBarRef;
    /** Set only when the releases API reported a newer version than the one installed. */
    private String newerTag = null;
    private TextView updateLine;

    /**
     * The version installed, read from the package, so no build flag is needed. Null when it cannot
     * be read: a fallback of "0" makes every release look newer than the installed build, so the
     * newest build would offer an update to itself.
     */
    private String installedVersion() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return (v == null || v.trim().isEmpty()) ? null : v;
        } catch (Exception e) {
            return null;
        }
    }

    /** Shows the quiet line for a newer release. Called on the main thread. */
    private void offerUpdate(String tag) {
        newerTag = tag;
        if (updateLine != null) {
            updateLine.setText("فيه إصدار أحدث: " + tag);
            updateLine.setVisibility(View.VISIBLE);
        }
    }

    /**
     * Asks the public releases API, once, whether a newer version exists. Offline, slow or
     * unexpected answers change nothing and show nothing.
     */
    /**
     * Asks the published calendar file for the current dates and, if they changed, reloads them and
     * redraws the occasions screen. Offline or a bad reply changes nothing and says nothing.
     */
    private void refreshCalendar() {
        CalendarSync.refresh(this, body -> {
            try {
                Data d = Data.load(this);
                data.occurrences = d.occurrences;
                data.calendarLive = d.calendarLive;
                if (screen == SCREEN_DAYS) buildDays();
            } catch (Exception ignored) { }
        });
    }

    private void checkForUpdate() {
        final String installed = installedVersion();
        // Nothing to compare against: say nothing rather than guess.
        if (!UpdateCheck.known(installed)) return;
        UpdateCheck.check(this, installed, this::offerUpdate);
    }
    /** The reading surface, built once and reused for every page turn. */
    private PageView pageView;
    private TextView pageWhere, pageNum;
    private Button pagePrev, pageNext;

    /** Hide the chrome so the page is the whole screen. */
    public void setImmersive(boolean hide) {
        barsHidden = hide;
        showBars(!hide);
    }

    private void showBars(boolean visible) {
        int v = visible ? View.VISIBLE : View.GONE;
        if (topBarRef != null) topBarRef.setVisibility(v);
        if (bottomBarRef != null) bottomBarRef.setVisibility(v);
        if (headerBar != null) headerBar.setVisibility(visible && headerAllowed ? View.VISIBLE : View.GONE);
        if (tabBar != null) tabBar.setVisibility(v);
        if (status != null) status.setVisibility(v);
    }


    /** A second face, used for one codepoint only: U+06DF, which KFGQPC Hafs draws as a dotted circle. */

    /** Wraps every U+06DF in a run of its own so only that mark comes from the second face. */


    // page. Both are composed in the frame the other 602 plates use: the Complex's own border taken

    /** The plate's border with its text taken out: same scallop, same band, same white field. */

    // where the frame's white field sits in pages/frame.webp, in pixels

    /** One word, or one ayah marker, of a composed line. */


    /**
     * The user's standing decision: pages 1 and 2 are ordinary pages. The Complex prints them as
     * illuminated medallions, and that plate must not come back for them. Any page listed here is
     * composed in the plain frame instead of drawn from its plate.
     */

    /**
     * Both are composed here in the plain frame the other 602 plates use, from the same text and
     */

    /**
     * Draws the page line by line so every line reaches both margins the way the printed page
     * does. The line breaks come from the paragraph layout; each line is then drawn on its own
     * and stretched horizontally by the little it falls short. Arabic letters join inside a word,
     * never across a space, so drawing a line on its own keeps the shaping the font intends. A
     * line that falls well short (the last line, a short opening line) is centred instead of
     * stretched, which is also what the plate does.
     */



    /** The round ayah marker, drawn inline in the composed paragraph. */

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
        bg.setColor(CARD);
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
        rule.setBackgroundColor(RULE);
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

        View rule2 = new View(this);
        rule2.setBackgroundColor(RULE);
        LinearLayout.LayoutParams rlp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        rlp2.leftMargin = dp(14);
        rlp2.rightMargin = dp(14);
        card.addView(rule2, rlp2);

        TextView mark = menuItem(isBookmarked(surah, ayah) ? "إزالة العلامة" : "حفظ علامة");
        mark.setOnClickListener(v -> {
            toggleBookmark(surah, ayah);
            dismissAyahMenu();
        });
        card.addView(mark);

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

    /**
     * The pages either side of this one, decoded away from the drawing thread so the first frame
     * of a swipe is not a stall. Two at most: the page before and the page after.
     */
    private final java.util.Map<Integer, Bitmap> neighbourPages =
            new java.util.LinkedHashMap<Integer, Bitmap>();
    private final java.util.Set<Integer> decoding = new java.util.HashSet<>();

    private Bitmap neighbourPageBitmap(int p) {
        if (data == null) return null;
        int total = data.pageStart.length;
        if (p < 1 || p > total) return null;
        synchronized (neighbourPages) {
            Bitmap ready = neighbourPages.get(p);
            if (ready != null) return ready;
        }
        // Not ready yet: decode it now, on this thread. A swipe that the reader has already
        // started must not be refused because a prefetch had not finished; a page decode is
        // short, and the prefetch still covers the usual case.
        Bitmap b = pageBitmap(p);
        if (b != null && night) b = NightPlate.apply(b);
        if (b != null) {
            synchronized (neighbourPages) { neighbourPages.put(p, b); }
            trimNeighbourPages(page);
        }
        return b;
    }

    /** Decodes a page off the drawing thread and keeps it ready for the next swipe. */
    private void decodeInBackground(final int p) {
        if (data == null || p < 1 || p > data.pageStart.length) return;
        synchronized (neighbourPages) {
            if (neighbourPages.containsKey(p) || decoding.contains(p)) return;
            decoding.add(p);
        }
        final boolean dark = night;
        new Thread(() -> {
            Bitmap b = pageBitmap(p);
            if (b != null && dark) b = NightPlate.apply(b);
            if (b == null) {
                synchronized (neighbourPages) { decoding.remove(p); }
                return;
            }
            synchronized (neighbourPages) {
                decoding.remove(p);
                neighbourPages.put(p, b);
            }
            trimNeighbourPages(page);
        }).start();
    }

    /** Keeps a small window of prepared pages, never the one on screen or either neighbour. */
    private void trimNeighbourPages(int keep) {
        synchronized (neighbourPages) {
            java.util.Iterator<Integer> it = neighbourPages.keySet().iterator();
            while (neighbourPages.size() > 6 && it.hasNext()) {
                int k = it.next();
                if (k == keep || k == keep - 1 || k == keep + 1) continue;
                it.remove();
            }
        }
    }

    /** Drops the prepared pages, because day and night plates are not interchangeable. */
    private void clearNeighbourPages() {
        synchronized (neighbourPages) { neighbourPages.clear(); }
    }

    /** One page as a bitmap, without touching the view: the printed plate, exactly as shipped. */
    private Bitmap pageBitmap(int p) {
        try {
            String name = p < 10 ? "00" + p : (p < 100 ? "0" + p : "" + p);
            return BitmapFactory.decodeStream(getAssets().open("pages/" + name + ".webp"));
        } catch (Exception e) {
            return null;
        }
    }

    private void loadInto(PageView pv, int p) {
        String name = p < 10 ? "00" + p : (p < 100 ? "0" + p : "" + p);
        try {
            // The plate was very likely decoded already for the swipe that brought us here. Use
            // that bitmap instead of decoding the same WebP again on the drawing thread.
            Bitmap bmp = null;
            synchronized (neighbourPages) { bmp = neighbourPages.get(p); }
            if (bmp == null) {
                bmp = BitmapFactory.decodeStream(getAssets().open("pages/" + name + ".webp"));
                // night mode is a transform on the plate itself, so the page is dark, not just the chrome
                if (night && bmp != null) bmp = NightPlate.apply(bmp);
            }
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
            // The artwork's own viewBox is all the mapping needs; the crop table assumed every
            // plate was the same size as the artwork file, which none of them are.
            pv.setPage(bmp, polys, surahs, ayahs, vb[0], vb[1], vb[2], vb[3],
                    0f, 0f, 0f, 0f, 0f);
            if (status != null) status.setText("");
        } catch (Exception e) {
            if (status != null) status.setText("مش قادر أفتح الصفحة · جرّب تاني");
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

    private JSONObject viewBoxAll = null;

    private float[] viewBox(String name) {
        try {
            if (viewBoxAll == null) viewBoxAll = new JSONObject(readAsset("pages/viewbox.json"));
            JSONObject all = viewBoxAll;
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

    private void showTextPage(int p) { showTextPage(p, null); }

    private void showTextPage(int p, String notice) {
        if (data == null) return;
        final int total = data.pageStart.length;
        page = Math.max(1, Math.min(total, p));
        prefs.edit().putInt("page", page).apply();

        int from = data.pageStart[page - 1];
        int to = page < total ? data.pageStart[page] - 1 : data.ayahTotal;

        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(new PageFrame(dp(2), GOLD, BG));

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
        // and back to the printed plate, the same way he came: both directions work
        Button plate = navButton("مصحف");
        plate.setOnClickListener(v -> { imageMode = true; showPage(page); });
        top.addView(plate);
        if (notice != null) {
            TextView note = new TextView(this);
            note.setText(notice);
            note.setTextSize(TypedValue.COMPLEX_UNIT_SP, chromeSp(12));
            note.setTextColor(GOLD);
            note.setPadding(dp(2), dp(8), dp(2), 0);
            box.addView(note, 0);
        }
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
            col.addView(ayahBlock(surahNo, i, j - 1));
            i = j;
        }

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
        bottom.setBackgroundColor(BAR);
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
        badge.setColor(CHIP);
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

        // A sideways swipe turns the page here too, and a pinch asks for a different text size.
        PageSwipe swipe = new PageSwipe(this);
        swipe.addView(box, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        swipe.setOnSwipe(dir -> showPage(page + dir));
        swipe.setOnPinch(dir -> changeScale(dir > 0 ? 0.1f : -0.1f));
        frame.addView(swipe, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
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
        bg.setColor(CHIP);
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
        card.setBackgroundColor(CARD);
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

        if (!tafsir.ready() && tafsir.bundled()) {
            // the pack is inside the app; it only has to be unpacked, which takes a moment
            TextView t = new TextView(this);
            t.setText("التفسير بيتجهز على الجهاز… ثانية واحدة.");
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, chromeSp(13));
            t.setTextColor(MUTED);
            body.addView(t);
            final int surah0 = surah, ayah0 = ayah, word0 = wordNo;
            body.postDelayed(() -> showAyahPanel(surah0, ayah0, word0), 700);
        } else if (!tafsir.ready()) {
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
        body.setPadding(0, 0, 0, dp(10));
        sc.addView(body);
        sc.setVerticalScrollBarEnabled(true);
        sc.setScrollbarFadingEnabled(false);
        // A soft edge instead of a hard cut: the last line fades out at the sheet's edge and the
        // scrollbar stays put, so it reads as "there is more below", not as a broken line.
        FrameLayout holder = new FrameLayout(this);
        holder.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        holder.addView(sc, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        View fade = new View(this);
        fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{CARD, CARD & 0x00FFFFFF}));
        fade.setClickable(false);
        fade.setFocusable(false);
        fade.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        holder.addView(fade, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(26), Gravity.BOTTOM));
        card.addView(holder, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(240)));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        addContentView(card, lp);
    }

    private void play(final Data.Surah s, final Data.Ayah a) {
        recitation.play(s.number, a.number);
        updatePlayerBar();
    }

    /** The ayah one step away in mushaf order, or null at the ends of the book. */
    private int[] neighbourAyah(int surah, int ayah, int step) {
        if (data == null || surah < 1 || surah > data.surahs.size()) return null;
        int global = data.surahs.get(surah - 1).firstGlobal + ayah - 1 + step;
        if (global < 1 || global > data.flat.size()) return null;
        Data.Ayah a = data.flat.get(global - 1);
        return new int[]{a.surah, a.number};
    }

    /** Shows what is playing and gives it a pause and a stop, on the reading screen itself. */
    private void updatePlayerBar() {
        if (playerBar == null) return;
        boolean active = recitation.isActive() || recitation.isPaused();
        playerBar.setVisibility(active ? View.VISIBLE : View.GONE);
        if (!active) return;
        playerLabel.setText("سورة " + arabicNumber(recitation.surah()) + " · آية "
                + arabicNumber(recitation.ayah()));
        playerToggle.setText(recitation.isPlaying() ? "إيقاف مؤقت" : "تشغيل");
        if (playerContinuous != null) {
            boolean on = recitation.isContinuous();
            playerContinuous.setText(on ? "متواصل" : "آية بس");
            playerContinuous.setTextColor(on ? ACCENT : MUTED);
        }
    }

    /** The bar itself, built once per reading screen. */
    private View playerBarView() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(CHIP);
        bar.setPadding(dp(10), dp(4), dp(10), dp(4));
        bar.setVisibility(View.GONE);

        playerLabel = new TextView(this);
        playerLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, chromeSp(13));
        playerLabel.setTextColor(INK);
        bar.addView(playerLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button before = navButton("قبلها");
        before.setOnClickListener(v -> { recitation.step(-1); updatePlayerBar(); });
        bar.addView(before);
        Button after = navButton("بعدها");
        after.setOnClickListener(v -> { recitation.step(1); updatePlayerBar(); });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.leftMargin = dp(6);
        bar.addView(after, alp);

        playerToggle = navButton("إيقاف مؤقت");
        playerToggle.setOnClickListener(v -> { recitation.toggle(); updatePlayerBar(); });
        bar.addView(playerToggle);

        final Button cont = navButton("متواصل");
        cont.setOnClickListener(v -> {
            recitation.setContinuous(!recitation.isContinuous());
            prefs.edit().putBoolean("continuous", recitation.isContinuous()).apply();
            updatePlayerBar();
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = dp(6);
        bar.addView(cont, clp);
        playerContinuous = cont;

        Button stop = navButton("إيقاف");
        stop.setOnClickListener(v -> { recitation.stop(); updatePlayerBar(); });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = dp(6);
        bar.addView(stop, slp);
        return bar;
    }

    private void stopAudio() {
        if (recitation != null) recitation.stop();
        updatePlayerBar();
    }

    // ---------- adhkar ----------

    private void buildAdhkar() {
        screen = SCREEN_ADHKAR;
        headerAllowed = true;
        sectionTitle = null;

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);

        TextView heading = new TextView(this);
        heading.setText("حصن المسلم");
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, chromeSp(21));
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setTextColor(INK);
        heading.setPadding(dp(16), dp(10), dp(16), dp(2));
        wrap.addView(heading);

        TextView note = new TextView(this);
        note.setText(arabicNumber(data.adhkar.size()) + " ذكر · المصدر وترقيمه في «عن التطبيق والمصادر»");
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, chromeSp(11));
        note.setTextColor(MUTED);
        note.setPadding(dp(16), 0, dp(16), dp(6));
        wrap.addView(note);

        // The list is built from the ordered groups in Data: morning, evening, for yourself,
        // for other people, then the rest of the book. A heading row is a plain label, a row
        // under it opens that set of dhikr.
        final List<List<Data.Dhikr>> open = new ArrayList<>();
        List<String[]> rows = new ArrayList<>();
        if (!data.adhkarGroups.isEmpty()) {
            for (Data.AdhkarGroup g : data.adhkarGroups) {
                if (g.heading != null) {
                    rows.add(new String[]{g.heading, "", "h", ""});
                }
                rows.add(new String[]{g.title, arabicNumber(g.entries.size()) + " ذكر", "", ""});
                open.add(g.entries);
            }
        } else {
            Map<Integer, List<Data.Dhikr>> byChapter = new LinkedHashMap<>();
            for (Data.Dhikr k : data.adhkar) {
                List<Data.Dhikr> l = byChapter.get(k.chapter);
                if (l == null) { l = new ArrayList<>(); byChapter.put(k.chapter, l); }
                l.add(k);
            }
            for (Map.Entry<Integer, List<Data.Dhikr>> e : byChapter.entrySet()) {
                List<Data.Dhikr> l = e.getValue();
                String name = l.get(0).chapterAr == null || l.get(0).chapterAr.isEmpty()
                        ? "الباب " + arabicNumber(e.getKey()) : l.get(0).chapterAr;
                rows.add(new String[]{name, arabicNumber(l.size()) + " ذكر", "", ""});
                open.add(l);
            }
        }
        ListView lv = listOf(new CardAdapter(rows, false));
        lv.setOnItemClickListener((p, v, pos, id) -> {
            int idx = 0;
            for (int i = 0; i < pos; i++) if (!"h".equals(rows.get(i)[2])) idx++;
            if ("h".equals(rows.get(pos)[2])) return;   // a heading is a label, not a button
            if (idx < open.size()) {
                // The heading is the row the reader tapped, so أذكار المساء opens as أذكار المساء
                // and not as the book's combined chapter title.
                sectionTitle = rows.get(pos)[0];
                showChapter(open.get(idx));
            }
        });
        wrap.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContent(wrap);
    }

    /** The name of the section being opened, taken from the row the reader tapped. */
    private String sectionTitle = null;

    /** One muted line on an adhkar card. */
    private TextView line(String text, int color, boolean bold, int topDp) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, chromeSp(12));
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(topDp), 0, 0);
        return t;
    }

    private void showChapter(final List<Data.Dhikr> entries) {
        headerAllowed = true;
        highlightTab(1);
        screen = SCREEN_CHAPTER;
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        // Room at the bottom so the last card clears the stats bar instead of sliding under it.
        col.setPadding(dp(12), dp(10), dp(12), dp(72));

        Button back = sizeButton("رجوع للأبواب");
        back.setOnClickListener(v -> buildAdhkar());
        col.addView(back);

        if (!entries.isEmpty()) {
            TextView heading = new TextView(this);
            String name = sectionTitle != null && !sectionTitle.isEmpty()
                    ? sectionTitle
                    : (entries.get(0).chapterAr == null || entries.get(0).chapterAr.isEmpty()
                        ? "الباب " + arabicNumber(entries.get(0).chapter) : entries.get(0).chapterAr);
            heading.setText(name);
            heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, chromeSp(19));
            heading.setTypeface(Typeface.DEFAULT_BOLD);
            heading.setTextColor(INK);
            heading.setPadding(dp(6), dp(10), dp(6), dp(4));
            col.addView(heading);
        }

        for (Data.Dhikr k : entries) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(16), dp(14), dp(16), dp(14));
            card.setBackground(rounded(CARD, STROKE, 18));

            TextView body = new TextView(this);
            body.setText(k.arabic);
            body.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(21));
            body.setTextColor(INK);
            body.setLineSpacing(dp(7), 1.15f);
            body.setPadding(0, 0, 0, 0);
            card.addView(body);

            // The card, in the order he asked for: the du'a, how many times, when it is said, what
            // it earns, who narrated it and with what grade, then the reference. Every line is
            // printed only when the verified record carries it; nothing is written by the app and
            // no line is left as a placeholder.
            if (k.count > 1) {
                card.addView(line("تُقال " + arabicNumber(k.count) + " مرة", GOLD, true, 8));
            }
            if (k.timing != null && !k.timing.isEmpty()) {
                card.addView(line("وقت القول · " + k.timing, MUTED, false, 9));
            }
            if (k.virtue != null && !k.virtue.isEmpty()) {
                card.addView(line("فضله · " + k.virtue
                        + (k.virtueRef.isEmpty() ? "" : "\n(" + k.virtueRef + ")"), MUTED, false, 9));
            }
            if (k.origin != null && !k.origin.isEmpty()) {
                card.addView(line("المصدر · " + k.origin, MUTED, false, 9));
            }
            if (k.narrator != null && !k.narrator.isEmpty()) {
                card.addView(line("الراوي · " + k.narrator, MUTED, false, 9));
            }
            if (k.grade != null && !k.grade.isEmpty()) {
                card.addView(line("الدرجة · " + k.grade
                        + (k.gradeRef.isEmpty() ? "" : " · " + k.gradeRef), MUTED, false, 6));
            }
            if (k.narration != null && !k.narration.isEmpty()) {
                card.addView(line(k.narration, MUTED, false, 8));
            }
            if (k.hisn > 0) {
                card.addView(line("حصن المسلم · رقم " + arabicNumber(k.hisn), MUTED, false, 8));
            }

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            col.addView(card, lp);
        }

        // One way out, at the top. A second one at the end of the set was drawn right under a
        // single-card section and read as a duplicate.

        sv.addView(col);
        setContent(sv);
        showBars(true);
    }

    // ---------- prayer ----------

    private void buildPrayer() {
        screen = SCREEN_PRAYER;
        headerAllowed = true;
        // ask where the reason is on screen, not on the first launch out of nowhere
        askNotifications();
        Calendar now = Calendar.getInstance(TimeZone.getTimeZone(TZ_ID));
        int y = now.get(Calendar.YEAR), m = now.get(Calendar.MONTH) + 1, d = now.get(Calendar.DAY_OF_MONTH);
        Qibla.Method method = Qibla.method(methodId);
        double[] t = Prayer.times(y, m, d, placeLat, placeLon,
                Prayer.offsetHours(TZ_ID, y, m, d), method.fajr, method.isha);
        double nowH = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;

        int next = -1;
        for (int i = 0; i < t.length; i++) {
            if (!Double.isNaN(t[i]) && t[i] > nowH) { next = i; break; }
        }

        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        // Room at the bottom so the last card clears the stats bar instead of sliding under it.
        col.setPadding(dp(12), dp(10), dp(12), dp(72));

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
            row.setBackground(rounded(i == next ? (night ? 0xFF20302A : 0xFFEFF6F1) : CARD, i == next ? ACCENT : STROKE, 16));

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
        long h = ms / 3600000L, m = (ms / 60000L) % 60;
        String name = AdhanTimes.NAMES_AR[(int) next[1]];
        String clock = Prayer.clock(AdhanTimes.hoursOf(next[0]));
        String left = h > 0 ? arabicNumber((int) h) + " س " + two((int) m) + " د"
                : arabicNumber((int) m) + " د";
        adhanCountdown.setText("باقي " + left + " على أذان " + name + " · " + clock);
    }

    private static String two(int v) {
        String s = arabicNumber(v);
        return s.length() < 2 ? "٠" + s : s;
    }

    /** A row of choices for one sound setting. */
    private View soundChips(String[] keys, String[] labels, String current,
                            java.util.function.Consumer<String> pick) {
        android.widget.HorizontalScrollView sc = new android.widget.HorizontalScrollView(this);
        sc.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (int i = 0; i < keys.length; i++) {
            final String key = keys[i];
            Button b = navButton(labels[i]);
            boolean on = key.equals(current);
            b.setTextColor(on ? (night ? 0xFF131110 : 0xFFFFFFFF) : ACCENT);
            b.setBackground(rounded(on ? ACCENT : CHIP, on ? ACCENT : STROKE, 14));
            b.setOnClickListener(v -> pick.accept(key));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.leftMargin = dp(6);
            row.addView(b, cp);
        }
        sc.addView(row);
        return sc;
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
            b.setTextColor(on ? (night ? 0xFF131110 : 0xFFFFFFFF) : ACCENT);
            b.setBackground(rounded(on ? ACCENT : CHIP, on ? ACCENT : STROKE, 14));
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

        TextView soundLabel = new TextView(this);
        soundLabel.setText("صوت الأذان");
        soundLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(13));
        soundLabel.setTextColor(INK);
        soundLabel.setPadding(0, dp(12), 0, dp(6));
        card.addView(soundLabel);
        card.addView(soundChips(AdhanSounds.ADHAN_KEYS, AdhanSounds.ADHAN_LABELS,
                AdhanSounds.adhanKey(this), key -> {
                    AdhanSounds.setAdhanKey(this, key);
                    buildPrayer();
                }));

        TextView iqamaLabel = new TextView(this);
        iqamaLabel.setText("الإقامة");
        iqamaLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(13));
        iqamaLabel.setTextColor(INK);
        iqamaLabel.setPadding(0, dp(12), 0, dp(6));
        card.addView(iqamaLabel);
        card.addView(soundChips(AdhanSounds.IQAMA_KEYS, AdhanSounds.IQAMA_LABELS,
                AdhanSounds.iqamaKey(this), key -> {
                    AdhanSounds.setIqamaKey(this, key);
                    buildPrayer();
                }));

        TextView delayLabel = new TextView(this);
        delayLabel.setText("الإقامة بعد الأذان");
        delayLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(13));
        delayLabel.setTextColor(INK);
        delayLabel.setPadding(0, dp(10), 0, dp(6));
        card.addView(delayLabel);
        LinearLayout delays = new LinearLayout(this);
        delays.setOrientation(LinearLayout.HORIZONTAL);
        delays.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int currentDelay = AdhanSounds.iqamaDelay(this);
        for (int minutes : AdhanSounds.IQAMA_DELAYS) {
            final int mins = minutes;
            Button b = navButton(mins == 0 ? "بدون" : arabicNumber(mins) + " د");
            boolean on = currentDelay == mins;
            b.setTextColor(on ? (night ? 0xFF131110 : 0xFFFFFFFF) : ACCENT);
            b.setBackground(rounded(on ? ACCENT : CHIP, on ? ACCENT : STROKE, 14));
            b.setOnClickListener(v -> {
                AdhanSounds.setIqamaDelay(this, mins);
                AdhanSchedule.scheduleNext(this);
                buildPrayer();
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.leftMargin = dp(6);
            delays.addView(b, cp);
        }
        card.addView(delays);

        TextView soundNote = new TextView(this);
        soundNote.setText("التسجيلات المختارة مسجّلة لمؤذنين معروفين، ومفيش ترخيص بيسمح بإعادة توزيعها؛ "
                + "التفاصيل والمصادر في «عن التطبيق والمصادر». التسجيل اللي عليه ترخيص مفتوح متاح كاختيار، "
                + "وبيشتغل من غير إنترنت.");
        soundNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(10));
        soundNote.setTextColor(MUTED);
        soundNote.setPadding(0, dp(8), 0, 0);
        card.addView(soundNote);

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

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            TextView nw = new TextView(this);
            nw.setText("الإشعارات مقفولة، فمش هتشوف تنبيه الأذان ولا التنبيه اللي قبله.");
            nw.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
            nw.setTextColor(GOLD);
            nw.setPadding(0, dp(10), 0, dp(2));
            card.addView(nw);
            Button allowNotes = navButton("اسمح بالإشعارات");
            allowNotes.setOnClickListener(v -> {
                askNotifications();
                card.postDelayed(this::buildPrayer, 800);
            });
            card.addView(allowNotes);
        }

        if (AdhanService.playing()) {
            Button stop = navButton("إيقاف الأذان");
            stop.setTextColor(night ? 0xFF131110 : 0xFFFFFFFF);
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
        headerAllowed = true;
        Calendar now = Calendar.getInstance(TimeZone.getTimeZone(TZ_ID));
        String today = String.format(java.util.Locale.US, "%04d-%02d-%02d",
                now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));

        List<Data.Occ> upcoming = upcoming(data.occurrences, today);

        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        // Room at the bottom so the last card clears the stats bar instead of sliding under it.
        col.setPadding(dp(12), dp(10), dp(12), dp(72));

        TextView note = new TextView(this);
        note.setText(data.calendarLive
                ? "الأحدث اللي نزل من النت · المتوقع محسوب · والمؤكد بس اللي دار الإفتاء أعلنته"
                : "المتوقع محسوب · والمؤكد بس اللي دار الإفتاء أعلنته");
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

    /**
     * The occasions still ahead on a given day, soonest first. Pure, so the occasions screen can be
     * checked for two different days without moving the clock.
     */
    static List<Data.Occ> upcoming(List<Data.Occ> all, String today) {
        List<Data.Occ> out = new ArrayList<>();
        for (Data.Occ o : all) {
            if (o.date != null && o.date.compareTo(today) >= 0) out.add(o);
        }
        out.sort((a, b) -> a.date.compareTo(b.date));
        return out;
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
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, chromeSp(12));
        b.setTextColor(ACCENT);
        b.setPadding(dp(10), dp(4), dp(10), dp(4));
        // A control is tappable before it is pretty: 44dp of height, and never smaller text than
        // the reading scale would allow. At 85% these used to drop to about 9sp and the two dots
        // of the ت in التالية merged into one, which read as النالية.
        b.setMinHeight(dp(44));
        b.setMinimumHeight(dp(44));
        b.setMinWidth(dp(44));
        b.setMinimumWidth(dp(44));
        b.setBackground(rounded(CHIP, STROKE, 12));
        return b;
    }

    private Button sizeButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, chromeSp(13));
        b.setMinHeight(dp(44));
        b.setMinimumHeight(dp(44));
        b.setTextColor(ACCENT);
        b.setPadding(dp(12), dp(4), dp(12), dp(4));
        b.setBackground(rounded(CHIP, STROKE, 14));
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

    /**
     * Chrome, not reading text: buttons, the tab row and the status line. The in-app control may
     * make the reading text smaller, but a control keeps its own size, because a letterform that
     * loses a dot stops being a letter. Enlarging still applies.
     */
    private float chromeSp(float base) {
        return base * Math.max(1f, scale);
    }

    /** Keeps the whole app out from under the system status bar and navigation bar. */
    private void applyWindowInsets(View root) {
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top, bottom, left, right;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets bars = insets.getInsets(
                        android.view.WindowInsets.Type.systemBars()
                                | android.view.WindowInsets.Type.displayCutout());
                left = bars.left; top = bars.top; right = bars.right; bottom = bars.bottom;
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(left, top, right, bottom);
            return insets;
        });
        root.requestApplyInsets();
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

    /** Leaving the app stops the recitation: it is reading, not a background player. */
    @Override
    protected void onStop() {
        stopAudio();
        super.onStop();
    }

    protected void onDestroy() {
        stopCompass();
        stopTicking();
        stopAudio();
        super.onDestroy();
    }
}
