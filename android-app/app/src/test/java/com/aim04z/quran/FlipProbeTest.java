package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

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

/**
 * The third report on page turning, voice 256253582: "الصفحات لسه فيها مشاكل". The hang he saw in
 * 0.5.3 was two things, both pinned in SwipeStressTest. This asks whether anything is left, on the
 * paths that test never drove: the text page (which is a different screen build and rebuilds itself
 * from inside the touch handler, the very shape that used to wedge the plate), the ends of the book,
 * and a turn made while the page is zoomed in.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class FlipProbeTest {

    private static final int W = 1080, H = 2340;

    private MainActivity launch() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("quran", Context.MODE_PRIVATE).edit()
                .putFloat("scale", 1f)
                .putBoolean("fillHeight", false)
                .putInt("page", 10)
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

    /** One swipe with a finger's speed: ten steps over eighty milliseconds, then up. */
    private void swipe(View v, boolean forward) {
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
        ShadowLooper.idleMainLooper();
        if (v instanceof PageView) ((PageView) v).settleTurnNow();
        ShadowLooper.idleMainLooper();
    }

    /** The text page: does every swipe land, or does the first one work and the rest do nothing? */
    @Test
    public void theTextPageTakesSwipeAfterSwipe() throws Exception {
        MainActivity a = launch();
        setField(a, "imageMode", false);
        call(a, "showPage", new Class<?>[]{int.class}, 10);
        layout(a);

        int expected = 10;
        for (int i = 0; i < 8; i++) {
            boolean forward = (i % 2) == 0;
            View swipeView = find(a.getWindow().getDecorView(), PageSwipe.class);
            assertNotNull("the text page has a swipe surface (swipe " + i + ")", swipeView);
            swipe(swipeView, forward);
            expected += forward ? 1 : -1;
            assertEquals("text page swipe " + i + " (" + (forward ? "forward" : "back") + ") lands",
                    expected, intField(a, "page"));
        }
    }

    /** The ends of the book: a swipe past them changes nothing and wedges nothing. */
    @Test
    public void theEndsOfTheBookDoNotWedgeTheSurface() throws Exception {
        MainActivity a = launch();
        Data d = (Data) field(a, "data");
        int total = d.pageStart.length;
        call(a, "showPage", new Class<?>[]{int.class}, 1);
        layout(a);
        View page = find(a.getWindow().getDecorView(), PageView.class);
        assertNotNull(page);
        swipe(page, false);
        assertEquals("nothing before page 1", 1, intField(a, "page"));
        swipe(page, true);
        assertEquals("and the surface still turns forward", 2, intField(a, "page"));

        call(a, "showPage", new Class<?>[]{int.class}, total);
        layout(a);
        page = find(a.getWindow().getDecorView(), PageView.class);
        assertNotNull(page);
        swipe(page, true);
        assertEquals("nothing after the last page", total, intField(a, "page"));
        swipe(page, false);
        assertEquals("and it still turns back", total - 1, intField(a, "page"));
    }

    /** A reader who zoomed in and back out can still turn the page. */
    @Test
    public void aTurnStillWorksAfterZooming() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 10);
        layout(a);
        View page = find(a.getWindow().getDecorView(), PageView.class);
        assertNotNull(page);
        PageView pv = (PageView) page;

        setField(pv, "zoom", 2f);
        ShadowLooper.idleMainLooper();
        swipe(page, true);
        int afterZoomSwipe = intField(a, "page");
        assertTrue("a swipe while zoomed either pans or turns, never wedges", afterZoomSwipe >= 10);

        setField(pv, "zoom", 1f);
        ShadowLooper.idleMainLooper();
        int before = intField(a, "page");
        swipe(page, true);
        assertEquals("once back at 1x the page turns again", before + 1, intField(a, "page"));
    }

    /**
     * The defect behind "الصفحات لسه فيها مشاكل": a gesture that pans (a vertical drag, or a drag
     * while the page is zoomed in) left the view in pan mode, and every sideways swipe after it
     * panned instead of turning the page. The reader had to leave the page and come back. A
     * vertical drag is the commonest way to hit it: one attempt to scroll is enough.
     */
    @Test
    public void aVerticalDragDoesNotStopThePageTurning() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 10);
        layout(a);
        View page = find(a.getWindow().getDecorView(), PageView.class);
        assertNotNull(page);

        long t = SystemClock.uptimeMillis();
        page.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 500f, 400f, 0));
        for (int i = 1; i <= 10; i++) {
            t += 8;
            page.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_MOVE,
                    500f, 400f + 800f * i / 10f, 0));
        }
        t += 8;
        page.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_UP, 500f, 1200f, 0));
        ShadowLooper.idleMainLooper();
        assertEquals("a vertical drag is not a page turn", 10, intField(a, "page"));

        swipe(page, true);
        assertEquals("and the next sideways swipe still turns the page", 11, intField(a, "page"));
        swipe(page, false);
        assertEquals("both ways", 10, intField(a, "page"));
    }
}
