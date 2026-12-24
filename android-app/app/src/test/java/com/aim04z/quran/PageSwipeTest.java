package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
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

/**
 * Turning the page and changing the size, in both views, and getting into and out of every
 * screen. These drive the real activity through the views.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class PageSwipeTest {

    private static final int W = 1080, H = 2340;

    private MainActivity launch() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("quran", Context.MODE_PRIVATE).edit()
                .putFloat("scale", 1f).commit();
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

    /** A real drag across the view, from one x to another, in the given number of steps. */
    private void drag(View v, float fromX, float toX, float y) {
        long t = SystemClock.uptimeMillis();
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, fromX, y, 0));
        int steps = 8;
        for (int i = 1; i <= steps; i++) {
            float x = fromX + (toX - fromX) * i / steps;
            t += 16;
            v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_MOVE, x, y, 0));
        }
        t += 16;
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_UP, toX, y, 0));
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void aRightwardSwipeInTheTextMushafTurnsToTheNextPage() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 5);
        Field im = MainActivity.class.getDeclaredField("imageMode");
        im.setAccessible(true);
        im.setBoolean(a, false);
        call(a, "showPage", new Class<?>[]{int.class}, 5);
        layout(a);

        View swipe = find(a.getWindow().getDecorView(), PageSwipe.class);
        assertNotNull("the text page has no swipe layer", swipe);
        // the printed page is turned to the right: the next page
        drag(swipe, 200f, 900f, 900f);
        assertEquals("a rightward swipe goes to the next page", 6, intField(a, "page"));
    }

    @Test
    public void aLeftwardSwipeInTheTextMushafTurnsToThePreviousPage() throws Exception {
        MainActivity a = launch();
        Field im = MainActivity.class.getDeclaredField("imageMode");
        im.setAccessible(true);
        im.setBoolean(a, false);
        call(a, "showPage", new Class<?>[]{int.class}, 9);
        layout(a);

        View swipe = find(a.getWindow().getDecorView(), PageSwipe.class);
        assertNotNull("the text page has no swipe layer", swipe);
        drag(swipe, 900f, 200f, 900f);
        assertEquals("a leftward swipe goes to the previous page", 8, intField(a, "page"));
    }

    @Test
    public void aRightwardSwipeInTheImageMushafTurnsToTheNextPage() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 5);
        layout(a);
        View page = find(a.getWindow().getDecorView(), PageView.class);
        assertNotNull("no page view", page);
        // the page either side is decoded off the drawing thread, so wait for it the way a reader
        // waits: a moment, not a frame
        java.util.Map<?, ?> ready = (java.util.Map<?, ?>) field(a, "neighbourPages");
        for (int i = 0; i < 60; i++) {
            synchronized (ready) {
                if (ready.containsKey(6)) break;
            }
            Thread.sleep(50);
            ShadowLooper.idleMainLooper();
        }
        synchronized (ready) {
            assertTrue("the next page is prepared before the swipe", ready.containsKey(6));
        }
        drag(page, 200f, 900f, 900f);
        // the swipe animates: finish it the way the frame callback would
        PageView pv = (PageView) page;
        pv.settleTurnNow();
        ShadowLooper.idleMainLooper();
        assertEquals("a rightward swipe in the image mushaf goes to the next page",
                6, intField(a, "page"));
    }

    @Test
    public void aPinchInTheTextViewAsksForLargerText() throws Exception {
        MainActivity a = launch();
        Field im = MainActivity.class.getDeclaredField("imageMode");
        im.setAccessible(true);
        im.setBoolean(a, false);
        call(a, "showPage", new Class<?>[]{int.class}, 3);
        layout(a);

        PageSwipe swipe = (PageSwipe) find(a.getWindow().getDecorView(), PageSwipe.class);
        assertNotNull("the text page has no pinch layer", swipe);
        float before = (Float) field(a, "scale");
        // the pinch layer is wired to the app's own size control
        Field f = PageSwipe.class.getDeclaredField("pinch");
        f.setAccessible(true);
        ((PageSwipe.OnPinch) f.get(swipe)).onPinch(1);
        ShadowLooper.idleMainLooper();
        float after = (Float) field(a, "scale");
        assertTrue("a pinch out raises the text size, from " + before + " to " + after, after > before);
    }

    @Test
    public void everyScreenOpensAndLeavesCleanly() throws Exception {
        MainActivity a = launch();
        String[] tabs = {"الأذكار", "الصلاة", "المناسبات", "المصحف"};
        for (String t : tabs) {
            call(a, "showTab", new Class<?>[]{int.class},
                    t.equals("الأذكار") ? 1 : t.equals("الصلاة") ? 2 : t.equals("المناسبات") ? 3 : 0);
            layout(a);
            assertNotNull("the " + t + " screen has no content", a.findViewById(android.R.id.content));
            // back always lands on the reading page
            a.onBackPressed();
            ShadowLooper.idleMainLooper();
            layout(a);
            assertEquals("back from " + t + " lands on the mushaf", 0, intField(a, "tab"));
            assertEquals("and on the reading screen", 0, intField(a, "screen"));
        }

        // the index, and out of it again
        call(a, "buildIndex", new Class<?>[]{int.class}, 0);
        layout(a);
        assertEquals("the index opens", 1, intField(a, "screen"));
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertEquals("back leaves the index", 0, intField(a, "screen"));

        // the sources screen, and out of it again
        call(a, "buildAbout", new Class<?>[0]);
        layout(a);
        assertEquals("the sources screen opens", 2, intField(a, "screen"));
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertEquals("back leaves the sources screen", 0, intField(a, "screen"));

        // an adhkar section, and out of it again
        call(a, "showTab", new Class<?>[]{int.class}, 1);
        layout(a);
        ListView lv = (ListView) find(a.getWindow().getDecorView(), ListView.class);
        assertNotNull("the adhkar list is missing", lv);
        assertTrue("the adhkar list is empty", lv.getAdapter().getCount() > 0);
        // row 0 is the "أذكار الصباح والمساء" heading; the set under it is the first row that opens
        lv.performItemClick(lv.getChildAt(1), 1, lv.getAdapter().getItemId(1));
        ShadowLooper.idleMainLooper();
        assertEquals("an adhkar section opens", 4, intField(a, "screen"));
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertEquals("back from a section lands on the mushaf", 0, intField(a, "tab"));
    }
}
