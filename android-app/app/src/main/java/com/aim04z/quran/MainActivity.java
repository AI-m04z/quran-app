package com.aim04z.quran;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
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
    private static final String TZ_ID = "Africa/Cairo";

    private static final int BG = 0xFFF7F4EC;
    private static final int CARD = 0xFFFFFFFF;
    private static final int INK = 0xFF1C1B19;
    private static final int MUTED = 0xFF7A7469;
    private static final int ACCENT = 0xFF0E6B4F;
    private static final int GOLD = 0xFF9C7B33;
    private static final int STROKE = 0xFFE6DFD0;

    private static final float MIN_SCALE = 0.85f;
    private static final float MAX_SCALE = 1.8f;

    private Data data;
    private FrameLayout content;
    private TextView status;
    private TextView scaleLabel;
    private final Button[] tabs = new Button[4];
    private MediaPlayer player;
    private int tab = 0;
    private float scale = 1f;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("quran", MODE_PRIVATE);
        scale = prefs.getFloat("scale", 1f);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(BG);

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
        sub.setText("مصحف كامل · تلاوة · أذكار · مواقيت");
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(MUTED);
        titles.addView(sub);
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout sizeBox = new LinearLayout(this);
        sizeBox.setOrientation(LinearLayout.HORIZONTAL);
        sizeBox.setGravity(Gravity.CENTER_VERTICAL);
        Button minus = sizeButton("أ-");
        minus.setOnClickListener(v -> changeScale(-0.1f));
        Button plus = sizeButton("أ+");
        plus.setOnClickListener(v -> changeScale(0.1f));
        scaleLabel = new TextView(this);
        scaleLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        scaleLabel.setTextColor(MUTED);
        scaleLabel.setPadding(dp(6), 0, dp(6), 0);
        sizeBox.addView(minus);
        sizeBox.addView(scaleLabel);
        sizeBox.addView(plus);
        header.addView(sizeBox);
        root.addView(header);

        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setBackgroundColor(0xFFEFEAE0);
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
        content.addView(loading);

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
                                showTab(0);
                                status.setText(d.surahs.size() + " سورة · " + d.ayahTotal
                                        + " آية · أذكار " + d.adhkar.size() + " من " + d.adhkarTotal);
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
        return null;
    }

    private void showFatal(String msg) {
        content.removeAllViews();
        TextView tv = new TextView(this);
        tv.setText("التطبيق مش هيفتح لأن البيانات مش مطابقة للمتحقق منه.\n\n" + msg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setTextColor(0xFFB00020);
        tv.setPadding(dp(16), dp(24), dp(16), dp(16));
        content.addView(tv);
    }

    private void showTab(int i) {
        if (data == null) return;
        tab = i;
        for (int k = 0; k < tabs.length; k++) {
            tabs[k].setTextColor(k == i ? ACCENT : MUTED);
            tabs[k].setTypeface(k == i ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        content.removeAllViews();
        if (i == 0) buildRead();
        else if (i == 1) buildAdhkar();
        else if (i == 2) buildPrayer();
        else buildDays();
    }

    // ---------- mushaf ----------

    private void buildRead() {
        List<String[]> rows = new ArrayList<>();
        for (Data.Surah s : data.surahs) {
            rows.add(new String[]{s.ar, s.tr + " · " + s.ayahCount + " آية · "
                    + ("Meccan".equals(s.revelation) ? "مكية" : "مدنية"), String.valueOf(s.number)});
        }
        ListView lv = listOf(new CardAdapter(rows, true));
        lv.setOnItemClickListener((p, v, pos, id) -> showSurah(pos));
        content.addView(lv);
    }

    private void showSurah(int idx) {
        final Data.Surah s = data.surahs.get(idx);
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(10), dp(12), dp(28));

        Button back = sizeButton("رجوع للسور");
        back.setOnClickListener(v -> { stopAudio(); buildRead(); });
        col.addView(back);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setGravity(Gravity.CENTER);
        head.setPadding(dp(16), dp(16), dp(16), dp(16));
        head.setBackground(rounded(CARD, STROKE, 18));
        TextView name = new TextView(this);
        name.setText("سورة " + s.ar);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(24));
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(ACCENT);
        name.setGravity(Gravity.CENTER);
        head.addView(name);
        TextView meta = new TextView(this);
        meta.setText(s.tr + " · " + s.ayahCount + " آية · "
                + ("Meccan".equals(s.revelation) ? "مكية" : "مدنية"));
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(12));
        meta.setTextColor(MUTED);
        meta.setGravity(Gravity.CENTER);
        meta.setPadding(0, dp(4), 0, 0);
        head.addView(meta);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(10);
        col.addView(head, hlp);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(10), dp(16), dp(18));
        body.setBackground(rounded(CARD, STROKE, 18));

        if (s.number != 1 && s.number != 9) {
            TextView bas = new TextView(this);
            bas.setText(data.surahs.get(0).ayahs.get(0).text);
            bas.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(19));
            bas.setTextColor(GOLD);
            bas.setGravity(Gravity.CENTER);
            bas.setPadding(0, dp(6), 0, dp(14));
            body.addView(bas);
        }

        for (final Data.Ayah a : s.ayahs) {
            TextView tv = new TextView(this);
            tv.setText(a.text + "  ﴿" + arabicNumber(a.number) + "﴾");
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(23));
            tv.setTextColor(INK);
            tv.setLineSpacing(dp(8), 1.15f);
            tv.setPadding(0, dp(9), 0, dp(9));
            tv.setOnClickListener(v -> play(s, a));
            body.addView(tv);
        }
        col.addView(body);

        sv.addView(col);
        content.addView(sv);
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
        note.setText("من " + data.adhkarSource + " · " + data.adhkar.size() + " ذكر جاهز من "
                + data.adhkarTotal + " · الباقي موقوف لعدم وجود إسناد في المصدر");
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        note.setTextColor(MUTED);
        note.setPadding(dp(16), dp(10), dp(16), dp(4));
        wrap.addView(note);

        List<String[]> rows = new ArrayList<>();
        for (Integer key : keys) {
            List<Data.Dhikr> l = byChapter.get(key);
            rows.add(new String[]{l.get(0).chapterTitle, l.size() + " ذكر", ""});
        }
        ListView lv = listOf(new CardAdapter(rows, false));
        lv.setOnItemClickListener((p, v, pos, id) -> showChapter(byChapter.get(keys.get(pos))));
        wrap.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        content.addView(wrap);
    }

    private void showChapter(final List<Data.Dhikr> entries) {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(10), dp(12), dp(28));

        Button back = sizeButton("رجوع للأبواب");
        back.setOnClickListener(v -> buildAdhkar());
        col.addView(back);

        for (Data.Dhikr k : entries) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(16), dp(14), dp(16), dp(14));
            card.setBackground(rounded(CARD, STROKE, 18));

            TextView t = new TextView(this);
            t.setText(k.title);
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

            TextView ref = new TextView(this);
            ref.setText("المصدر: " + k.reference);
            ref.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(12));
            ref.setTextColor(MUTED);
            ref.setPadding(0, dp(6), 0, 0);
            card.addView(ref);

            TextView grade = new TextView(this);
            grade.setText("الدرجة: مش منشورة في المصدر، فمش بنخترعها");
            grade.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
            grade.setTextColor(MUTED);
            card.addView(grade);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            col.addView(card, lp);
        }
        sv.addView(col);
        content.addView(sv);
    }

    // ---------- prayer ----------

    private void buildPrayer() {
        Calendar now = Calendar.getInstance(TimeZone.getTimeZone(TZ_ID));
        int y = now.get(Calendar.YEAR), m = now.get(Calendar.MONTH) + 1, d = now.get(Calendar.DAY_OF_MONTH);
        double[] t = Prayer.times(y, m, d, LAT, LON, TZ, data.fajrAngle, data.ishaAngle);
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
        h1.setText("مواقيت اليوم · القاهرة");
        h1.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(19));
        h1.setTypeface(Typeface.DEFAULT_BOLD);
        h1.setTextColor(INK);
        head.addView(h1);
        TextView h2 = new TextView(this);
        h2.setText(data.methodName + " · فجر " + data.fajrAngle + "° / عشاء " + data.ishaAngle + "°");
        h2.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
        h2.setTextColor(MUTED);
        head.addView(h2);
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

        TextView countdown = new TextView(this);
        if (next >= 0) {
            int mins = (int) Math.round((t[next] - nowH) * 60);
            countdown.setText("باقي " + (mins / 60) + " ساعة و" + (mins % 60) + " دقيقة على " + Prayer.NAMES_AR[next]);
        } else {
            countdown.setText("خلصت مواقيت النهاردة");
        }
        countdown.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(15));
        countdown.setTextColor(ACCENT);
        countdown.setTypeface(Typeface.DEFAULT_BOLD);
        countdown.setPadding(dp(6), dp(10), dp(6), dp(4));
        col.addView(countdown);

        TextView note = new TextView(this);
        note.setText("المواقيت محسوبة، مش إعلان. المسجد المحلي ممكن يفرق دقايق.");
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(11));
        note.setTextColor(MUTED);
        note.setPadding(dp(6), 0, dp(6), 0);
        col.addView(note);

        sv.addView(col);
        content.addView(sv);
    }

    // ---------- days ----------

    private void buildDays() {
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
        note.setPadding(dp(6), 0, dp(6), dp(8));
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
        content.addView(sv);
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
            card.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            return card;
        }
    }

    private Button sizeButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTextColor(ACCENT);
        b.setPadding(dp(12), dp(4), dp(12), dp(4));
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

    private static String arabicNumber(int n) {
        String digits = "0123456789";
        String arabic = "٠١٢٣٤٥٦٧٨٩";
        StringBuilder sb = new StringBuilder();
        for (char c : String.valueOf(n).toCharArray()) {
            int i = digits.indexOf(c);
            sb.append(i >= 0 ? arabic.charAt(i) : c);
        }
        return sb.toString();
    }

    @Override
    protected void onDestroy() {
        stopAudio();
        super.onDestroy();
    }
}
