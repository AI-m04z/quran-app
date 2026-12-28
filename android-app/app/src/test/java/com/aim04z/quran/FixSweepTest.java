package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowMediaPlayer;
import org.robolectric.shadows.util.DataSource;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * The sweep over the 0.5.5 fixes, done the way the defects showed up rather than by reading the
 * diff: audio state across page changes, the gesture after a turn, zoom, and the text page.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class FixSweepTest {

    private static final int W = 1080, H = 2340;

    private MainActivity launch() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("quran", Context.MODE_PRIVATE).edit()
                .putFloat("scale", 1f)
                .putBoolean("fillHeight", false)
                .putInt("page", 10)
                .putString("reciter", "Alafasy_128kbps")
                .commit();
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

    private void setField(Object a, String name, Object v) throws Exception {
        Field f = a.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(a, v);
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

    private boolean hasText(View v, String needle) {
        if (v instanceof TextView && ((TextView) v).getText() != null
                && ((TextView) v).getText().toString().contains(needle)) return true;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) if (hasText(g.getChildAt(i), needle)) return true;
        }
        return false;
    }

    private void swipe(View v, boolean forward) {
        swipe(v, forward, true);
    }

    /** One swipe. {@code finish} false leaves the turn exactly where the finger left it. */
    private void swipe(View v, boolean forward, boolean finish) {
        long t = SystemClock.uptimeMillis();
        float from = forward ? 200f : 900f, to = forward ? 900f : 200f;
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, from, 900f, 0));
        for (int i = 1; i <= 10; i++) {
            t += 8;
            v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_MOVE,
                    from + (to - from) * i / 10f, 900f, 0));
        }
        t += 8;
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_UP, to, 900f, 0));
        if (!finish) return;
        ShadowLooper.idleMainLooper();
        if (v instanceof PageView) ((PageView) v).settleTurnNow();
        ShadowLooper.idleMainLooper();
    }

    private void doubleTap(View v, float x, float y) {
        long t = SystemClock.uptimeMillis();
        for (int i = 0; i < 2; i++) {
            v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0));
            v.dispatchTouchEvent(MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, x, y, 0));
            t += 120;
        }
        ShadowLooper.idleMainLooper();
    }

    /** The bar still names the ayah, and pause still works, after the page has been turned. */
    @Test
    public void thePlayerBarSurvivesAPageTurn() throws Exception {
        MainActivity a = launch();
        Data data = (Data) field(a, "data");
        Data.Surah s = data.surahs.get(1);
        Data.Ayah ay = s.ayahs.get(19);
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(Data.audioUrl(s.number, ay.number)),
                new ShadowMediaPlayer.MediaInfo(4000, 0));
        call(a, "play", new Class<?>[]{Data.Surah.class, Data.Ayah.class}, s, ay);
        layout(a);
        assertTrue("the bar names the ayah", hasText(a.getWindow().getDecorView(), "سورة ٢ · آية ٢٠"));

        call(a, "showPage", new Class<?>[]{int.class}, intField(a, "page") + 1);
        layout(a);
        Recitation r = (Recitation) field(a, "recitation");
        assertTrue("still playing after the turn", r.isActive());
        assertTrue("the bar is still on screen and still names the ayah",
                hasText(a.getWindow().getDecorView(), "سورة ٢ · آية ٢٠"));
        assertTrue("and it still offers pause", hasText(a.getWindow().getDecorView(), "إيقاف مؤقت"));

        // pause from the bar after a turn, then resume: the audio is still a live player
        r.pause();
        call(a, "updatePlayerBar", new Class<?>[0]);
        assertTrue("paused", r.isPaused());
        assertTrue("the bar offers to resume", hasText(a.getWindow().getDecorView(), "تشغيل"));
        r.resume();
        assertTrue("playing again", r.isPlaying());
        r.stop();
    }

    /** Stepping to the next ayah still works after the page has been turned under the player. */
    @Test
    public void steppingToTheNextAyahWorksAfterAPageTurn() throws Exception {
        MainActivity a = launch();
        Data data = (Data) field(a, "data");
        Data.Surah s = data.surahs.get(1);
        Data.Ayah ay = s.ayahs.get(19);
        for (int n = 20; n <= 22; n++) {
            ShadowMediaPlayer.addMediaInfo(
                    DataSource.toDataSource(Data.audioUrl(s.number, n)),
                    new ShadowMediaPlayer.MediaInfo(4000, 0));
        }
        call(a, "play", new Class<?>[]{Data.Surah.class, Data.Ayah.class}, s, ay);
        call(a, "showPage", new Class<?>[]{int.class}, intField(a, "page") + 1);
        layout(a);

        Recitation r = (Recitation) field(a, "recitation");
        r.step(1);
        ShadowLooper.idleMainLooper();
        call(a, "updatePlayerBar", new Class<?>[0]);
        assertEquals("the next ayah", 21, r.ayah());
        assertTrue("and it is playing, not stopped", r.isActive());
        assertTrue("the bar follows it", hasText(a.getWindow().getDecorView(), "سورة ٢ · آية ٢١"));
        r.stop();
    }

    /** Two swipes with no pause between them: both turns land, in order. */
    @Test
    public void twoSwipesBackToBackBothLand() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 10);
        layout(a);
        View page = find(a.getWindow().getDecorView(), PageView.class);
        assertNotNull(page);
        int before = intField(a, "page");
        swipe(page, true, false);
        swipe(page, true, false);
        ShadowLooper.idleMainLooper();
        ((PageView) page).settleTurnNow();
        ShadowLooper.idleMainLooper();
        assertEquals("two swipes, two pages", before + 2, intField(a, "page"));
        swipe(page, false);
        assertEquals("and back", before + 1, intField(a, "page"));
    }

    /** The text page: two swipes with no pause, and the surface still live afterwards. */
    @Test
    public void theTextPageTakesTwoSwipesBackToBack() throws Exception {
        MainActivity a = launch();
        setField(a, "imageMode", false);
        call(a, "showPage", new Class<?>[]{int.class}, 10);
        layout(a);
        int before = intField(a, "page");
        for (int i = 0; i < 2; i++) {
            View swipeView = find(a.getWindow().getDecorView(), PageSwipe.class);
            assertNotNull("swipe surface " + i, swipeView);
            swipe(swipeView, true, false);
            // The text page rebuilds itself when it turns, so the surface the next swipe lands on
            // is a new view. A hand cannot swipe twice inside one frame; a frame is what attaches
            // the new surface, so this is the shortest gap a real reader can produce.
            layout(a);
        }
        assertEquals("two swipes on the text page", before + 2, intField(a, "page"));
        View swipeView = find(a.getWindow().getDecorView(), PageSwipe.class);
        swipe(swipeView, false);
        assertEquals("and it still takes a swipe the other way", before + 1, intField(a, "page"));
    }

    /** Zoom survives a page turn, and the page still turns once the reader is back at 1x. */
    @Test
    public void zoomSurvivesAPageTurnAndThePageStillTurns() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 10);
        layout(a);
        View page = find(a.getWindow().getDecorView(), PageView.class);
        assertNotNull(page);
        PageView pv = (PageView) page;

        doubleTap(page, 500f, 900f);
        assertTrue("the double tap zoomed in", pv.zoomLevel() > 1.5f);
        int before = intField(a, "page");
        swipe(page, true);
        assertEquals("a sideways drag while zoomed pans, it does not turn", before, intField(a, "page"));

        doubleTap(page, 500f, 900f);
        assertEquals("the second double tap is back at 1x", 1f, pv.zoomLevel(), 0.01f);
        swipe(page, true);
        assertEquals("and the page turns again", before + 1, intField(a, "page"));
    }

    /**
     * Leaving the reading screen for another tab used to keep the recitation playing with the bar
     * gone with the content it lived in: audio with no visible way to pause or stop it. Reading is
     * not a background player, so the tab change ends it, and no silent playback is left behind.
     */
    @Test
    public void leavingTheReadingTabStopsTheRecitation() throws Exception {
        MainActivity a = launch();
        Data data = (Data) field(a, "data");
        Data.Surah s = data.surahs.get(1);
        Data.Ayah ay = s.ayahs.get(19);
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(Data.audioUrl(s.number, ay.number)),
                new ShadowMediaPlayer.MediaInfo(4000, 0));
        call(a, "play", new Class<?>[]{Data.Surah.class, Data.Ayah.class}, s, ay);
        Recitation r = (Recitation) field(a, "recitation");
        assertTrue("playing on the reading screen", r.isActive());

        call(a, "showTab", new Class<?>[]{int.class}, 1);   // the adhkar tab
        layout(a);
        assertFalse("leaving the reading tab ends it, so nothing plays without a control",
                r.isActive());
        assertFalse("and the bar is gone with it",
                hasText(a.getWindow().getDecorView(), "سورة ٢ · آية ٢٠"));

        // coming back to the reading screen is a clean state, not a resumed one
        call(a, "showTab", new Class<?>[]{int.class}, 0);
        layout(a);
        assertFalse("still nothing playing", r.isActive());
    }
}