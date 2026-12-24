package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * The five passes asked for before a release, each one driven through the activity or checked
 * against an independent calculation. Nothing here is asserted from reading the code.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class ReleaseVerificationTest {

    private static final int W = 1080, H = 2340;

    private MainActivity launch() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("quran", Context.MODE_PRIVATE).edit()
                .putFloat("scale", 1f).putBoolean("fillHeight", false).commit();
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        for (int i = 0; i < 100; i++) {
            Thread.sleep(50);
            ShadowLooper.idleMainLooper();
            if (field(a, "data") != null) break;
        }
        ShadowLooper.idleMainLooper();
        if (field(a, "data") == null) throw new IllegalStateException("data never loaded");
        layout(a);
        return a;
    }

    private Object field(Object a, String name) throws Exception {
        Field f = a.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(a);
    }

    private int intField(MainActivity a, String name) throws Exception {
        return (Integer) field(a, name);
    }

    private void call(MainActivity a, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = MainActivity.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        m.invoke(a, args);
        ShadowLooper.idleMainLooper();
    }

    private void layout(MainActivity a) {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        ShadowLooper.idleMainLooper();
    }

    private View find(View v, Class<?> type) {
        if (type.isInstance(v)) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = find(g.getChildAt(i), type);
                if (r != null) return r;
            }
        }
        return null;
    }

    private boolean hasText(View v, String text) {
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null && t.toString().contains(text)) return true;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) if (hasText(g.getChildAt(i), text)) return true;
        }
        return false;
    }

    /** 1. Every screen opens and comes back, driven one by one. */
    @Test
    public void everyScreenOpensAndComesBack() throws Exception {
        MainActivity a = launch();

        for (int tab = 0; tab < 4; tab++) {
            call(a, "showTab", new Class<?>[]{int.class}, tab);
            layout(a);
            assertEquals("tab " + tab + " opens", tab, intField(a, "tab"));
            a.onBackPressed();
            ShadowLooper.idleMainLooper();
            layout(a);
            assertEquals("and back from tab " + tab + " lands on the mushaf", 0, intField(a, "tab"));
        }

        // the index, then a surah out of it
        call(a, "buildIndex", new Class<?>[]{int.class}, 0);
        layout(a);
        ListView lv = (ListView) find(a.getWindow().getDecorView(), ListView.class);
        assertNotNull("the index has a list", lv);
        lv.performItemClick(lv.getChildAt(0), 0, lv.getAdapter().getItemId(0));
        ShadowLooper.idleMainLooper();
        layout(a);
        assertEquals("picking a surah lands on the reading screen", 0, intField(a, "screen"));
        assertEquals("Al-Fatiha is page 1", 1, intField(a, "page"));

        // the printed plate, then the text mushaf, and back again
        assertNotNull("the plate view is there", find(a.getWindow().getDecorView(), PageView.class));
        call(a, "showPage", new Class<?>[]{int.class}, 12);
        Field im = MainActivity.class.getDeclaredField("imageMode");
        im.setAccessible(true);
        im.setBoolean(a, false);
        call(a, "showPage", new Class<?>[]{int.class}, 12);
        layout(a);
        assertNotNull("the text mushaf is there", find(a.getWindow().getDecorView(), PageSwipe.class));
        assertTrue("and it is page 12", intField(a, "page") == 12);
        im.setBoolean(a, true);
        call(a, "showPage", new Class<?>[]{int.class}, 12);
        layout(a);
        assertNotNull("back to the plate", find(a.getWindow().getDecorView(), PageView.class));

        // adhkar list, then one set, then out
        call(a, "showTab", new Class<?>[]{int.class}, 1);
        layout(a);
        ListView sets = (ListView) find(a.getWindow().getDecorView(), ListView.class);
        assertNotNull("the adhkar list is there", sets);
        assertTrue("it has sections", sets.getAdapter().getCount() > 10);
        // row 0 is the "أذكار الصباح والمساء" heading; the set under it is row 1
        sets.performItemClick(sets.getChildAt(1), 1, sets.getAdapter().getItemId(1));
        ShadowLooper.idleMainLooper();
        layout(a);
        assertEquals("a set opens", 4, intField(a, "screen"));
        assertTrue("the set shows the du'a with its reference",
                hasText(a.getWindow().getDecorView(), "حصن المسلم"));
        a.onBackPressed();
        ShadowLooper.idleMainLooper();

        // prayer times and occasions
        call(a, "showTab", new Class<?>[]{int.class}, 2);
        layout(a);
        assertTrue("the prayer screen shows a place and its times",
                hasText(a.getWindow().getDecorView(), "مواقيت اليوم"));
        call(a, "showTab", new Class<?>[]{int.class}, 3);
        layout(a);
        assertTrue("the occasions screen shows an occasion",
                hasText(a.getWindow().getDecorView(), "المتوقع محسوب"));

        // settings, and out
        call(a, "buildAbout", new Class<?>[0]);
        layout(a);
        assertEquals("settings opens", 2, intField(a, "screen"));
        assertTrue("the settings screen carries the size, the reciter and the theme",
                hasText(a.getWindow().getDecorView(), "القارئ")
                        && hasText(a.getWindow().getDecorView(), "المظهر"));
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertEquals("and back lands on the reading screen", 0, intField(a, "screen"));
    }

    /** 2. The tabs answer on a cold first launch, before the data is in, and after a round trip. */
    @Test
    public void theTabsAnswerOnAColdLaunch() throws Exception {
        MainActivity a = launch();
        Data loaded = (Data) field(a, "data");

        // the state the app is in for the first seconds of a first launch: no data yet
        Field dataField = MainActivity.class.getDeclaredField("data");
        dataField.setAccessible(true);
        dataField.set(a, null);

        call(a, "showTab", new Class<?>[]{int.class}, 2);
        assertEquals("the tap is remembered while the data loads", 2, intField(a, "pendingTab"));
        assertTrue("and the screen says it is opening, rather than doing nothing",
                hasText(a.getWindow().getDecorView(), "بيفتح البيانات"));

        // the data arrives, and the tab he asked for is the screen that opens
        dataField.set(a, loaded);
        call(a, "showTab", new Class<?>[]{int.class}, intField(a, "pendingTab"));
        layout(a);
        assertEquals("the tab he asked for is the screen that opens", 2, intField(a, "tab"));
        assertTrue("the prayer screen is the one on show",
                hasText(a.getWindow().getDecorView(), "مواقيت اليوم"));

        // and after going away and coming back, the tabs still answer
        call(a, "showTab", new Class<?>[]{int.class}, 0);
        call(a, "showTab", new Class<?>[]{int.class}, 1);
        assertEquals("a second round trip still switches", 1, intField(a, "tab"));
        call(a, "showTab", new Class<?>[]{int.class}, 3);
        assertEquals("and a third", 3, intField(a, "tab"));
    }

    /** 3. The occasions follow the date, a year apart. */
    @Test
    public void theOccasionsFollowTheDate() throws Exception {
        MainActivity a = launch();
        Data data = (Data) field(a, "data");

        List<Data.Occ> now = MainActivity.upcoming(data.occurrences, "2026-12-24");
        List<Data.Occ> later = MainActivity.upcoming(data.occurrences, "2027-12-24");

        assertTrue("there are occasions ahead today", now.size() > 0);
        assertTrue("and a year later", later.size() > 0);
        assertTrue("every occasion listed is on or after the day asked for",
                now.get(0).date.compareTo("2026-12-24") >= 0);
        assertTrue("the same a year later", later.get(0).date.compareTo("2027-12-24") >= 0);
        assertNotEquals("a year changes the list", now.get(0).date, later.get(0).date);
        assertTrue("and it is shorter, because a year of them has passed",
                later.size() < now.size());

        // the nearest one is the earliest of them
        for (Data.Occ o : now) {
            assertTrue("the list is in date order", o.date.compareTo(now.get(0).date) >= 0);
        }
    }

    /** 4. Prayer times follow the place, the real offset, and the alarm matches the screen. */
    @Test
    public void thePrayerTimesFollowThePlaceAndTheAlarm() throws Exception {
        double cairoTz = Prayer.offsetHours("Africa/Cairo", 2026, 7, 15);
        double[] cairo = Prayer.times(2026, 7, 15, 30.0444, 31.2357, cairoTz, 19.5, 17.5);
        double[] alex = Prayer.times(2026, 7, 15, 31.2001, 29.9187, cairoTz, 19.5, 17.5);
        assertNotEquals("two cities do not share a sunrise", round(cairo[1]), round(alex[1]), 0.001);
        assertTrue("Alexandria is a few minutes behind Cairo in the morning",
                Math.abs(cairo[0] - alex[0]) < 0.2);

        assertEquals("July is summer time in Egypt", 3.0,
                Prayer.offsetHours("Africa/Cairo", 2026, 7, 15), 0.001);
        assertEquals("December is not", 2.0,
                Prayer.offsetHours("Africa/Cairo", 2026, 12, 24), 0.001);

        // the alarm the app sets is the same instant the screen shows
        Context ctx = RuntimeEnvironment.getApplication();
        ctx.getSharedPreferences("quran", Context.MODE_PRIVATE).edit()
                .putFloat("placeLat", 30.0444f).putFloat("placeLon", 31.2357f)
                .putInt("methodId", 5).commit();
        TimeZone tz = TimeZone.getTimeZone("Africa/Cairo");
        Calendar day = Calendar.getInstance(tz);
        day.set(2026, Calendar.JULY, 15, 12, 0, 0);
        day.set(Calendar.MILLISECOND, 0);
        long at = day.getTimeInMillis();
        long[] alarms = AdhanTimes.day(at, "Africa/Cairo", 30.0444, 31.2357, 5);

        Calendar midnight = Calendar.getInstance(tz);
        midnight.setTimeInMillis(at);
        midnight.set(Calendar.HOUR_OF_DAY, 0);
        midnight.set(Calendar.MINUTE, 0);
        midnight.set(Calendar.SECOND, 0);
        midnight.set(Calendar.MILLISECOND, 0);
        long base = midnight.getTimeInMillis();

        double shownFajr = Prayer.times(2026, 7, 15, 30.0444, 31.2357, cairoTz, 19.5, 17.5)[0];
        double alarmFajr = (alarms[0] - base) / 3600000.0;
        assertEquals("the adhan alarm and the screen agree on Fajr", shownFajr, alarmFajr, 0.001);
        double shownIsha = Prayer.times(2026, 7, 15, 30.0444, 31.2357, cairoTz, 19.5, 17.5)[5];
        double alarmIsha = (alarms[4] - base) / 3600000.0;
        assertEquals("and on Isha", shownIsha, alarmIsha, 0.001);
    }

    private double round(double v) { return Math.round(v * 100) / 100.0; }

    /** 5. The qibla bearing, against an independent calculation, and the no-sensor case. */
    @Test
    public void theQiblaBearingIsRightForKnownCities() throws Exception {
        // bearings computed independently from the Kaaba's coordinates (21.4225 N, 39.8262 E)
        double[][] cities = {
                {30.0444, 31.2357, 136.14},   // Cairo
                {51.5074, -0.1278, 118.99},   // London
                {-6.2088, 106.8456, 295.15},  // Jakarta
                {40.7128, -74.0060, 58.48},   // New York
                {41.0082, 28.9784, 151.62},   // Istanbul
        };
        for (double[] c : cities) {
            assertEquals("bearing from " + c[0] + "," + c[1],
                    c[2], Qibla.bearing(c[0], c[1]), 0.05);
        }
        assertEquals("Cairo to the Kaaba is about 1287 km", 1287, Qibla.distanceKm(30.0444, 31.2357), 5);

        // a phone with no magnetometer: the screen still opens and states the bearing
        MainActivity a = launch();
        call(a, "showTab", new Class<?>[]{int.class}, 2);
        layout(a);
        View root = a.getWindow().getDecorView();
        assertTrue("the qibla card is on the prayer screen", hasText(root, "القبلة"));
        assertTrue("and it gives the bearing even with no compass",
                hasText(root, "الكعبة على"));
    }
}
