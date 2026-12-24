package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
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
import java.util.Map;

/**
 * The phone reported that the first screen turned one way only: a swipe worked once, then the
 * next one did nothing. The cause was that every page turn rebuilt the whole reading screen,
 * including the view that was drawing the turn at that moment. These tests pin the fix: the
 * reading surface is one view, and it keeps taking swipes in both directions.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class SwipeBothWaysTest {

    private static final int W = 1080, H = 2340;

    private MainActivity launch() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("quran", Context.MODE_PRIVATE).edit()
                .putFloat("scale", 1f)
                .putBoolean("fillHeight", false)
                .putInt("page", 1)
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

    /** Waits for the plate either side to be decoded, the way a reader waits: a moment. */
    private void awaitNeighbour(MainActivity a, int wanted) throws Exception {
        Map<?, ?> ready = (Map<?, ?>) field(a, "neighbourPages");
        for (int i = 0; i < 60; i++) {
            synchronized (ready) {
                if (ready.containsKey(wanted)) break;
            }
            Thread.sleep(50);
            ShadowLooper.idleMainLooper();
        }
        synchronized (ready) {
            assertTrue("page " + wanted + " is prepared before the swipe", ready.containsKey(wanted));
        }
    }

    /** A rightward drag in the plate mushaf, finished the way the frame callback finishes it. */
    private void turnForward(MainActivity a) throws Exception {
        View page = find(a.getWindow().getDecorView(), PageView.class);
        assertNotNull("no page view", page);
        awaitNeighbour(a, intField(a, "page") + 1);
        drag(page, 200f, 900f, 900f);
        ((PageView) page).settleTurnNow();
        ShadowLooper.idleMainLooper();
        layout(a);
    }

    private void turnBackward(MainActivity a) throws Exception {
        View page = find(a.getWindow().getDecorView(), PageView.class);
        assertNotNull("no page view", page);
        awaitNeighbour(a, intField(a, "page") - 1);
        drag(page, 900f, 200f, 900f);
        ((PageView) page).settleTurnNow();
        ShadowLooper.idleMainLooper();
        layout(a);
    }

    @Test
    public void theReadingSurfaceSurvivesAPageTurn() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 1);
        layout(a);
        Object first = field(a, "pageView");
        assertNotNull("the reading surface exists", first);
        turnForward(a);
        assertEquals("the page turned", 2, intField(a, "page"));
        assertSame("the same view is still on screen after the turn",
                first, field(a, "pageView"));
        assertSame("and it is still the view in the window",
                first, find(a.getWindow().getDecorView(), PageView.class));
    }

    @Test
    public void fromTheFirstScreenThePageTurnsForwardThenBackThenForward() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 1);
        layout(a);
        assertEquals("starting on the first page", 1, intField(a, "page"));

        turnForward(a);
        assertEquals("first swipe turns to page 2", 2, intField(a, "page"));

        turnBackward(a);
        assertEquals("second swipe, the other way, returns to page 1", 1, intField(a, "page"));

        turnForward(a);
        assertEquals("third swipe turns forward again", 2, intField(a, "page"));
    }

    @Test
    public void aDragWithNoPageBehindItDoesNotSwallowTheNextSwipe() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 1);
        layout(a);
        // on the first page there is nothing to the right; the drag must not latch
        View page = find(a.getWindow().getDecorView(), PageView.class);
        drag(page, 900f, 200f, 900f);
        ((PageView) page).settleTurnNow();
        ShadowLooper.idleMainLooper();
        layout(a);
        assertEquals("a drag past the first page leaves the page alone", 1, intField(a, "page"));

        // and the next swipe, the other way, still works
        turnForward(a);
        assertEquals("the next swipe still turns the page", 2, intField(a, "page"));
    }

    @Test
    public void tenTurnsInARowAllLand() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 10);
        layout(a);
        for (int i = 0; i < 5; i++) {
            turnForward(a);
            assertEquals("forward turn " + (i + 1), 11 + i, intField(a, "page"));
        }
        for (int i = 0; i < 5; i++) {
            turnBackward(a);
            assertEquals("backward turn " + (i + 1), 14 - i, intField(a, "page"));
        }
        assertSame("one surface served every turn",
                field(a, "pageView"), find(a.getWindow().getDecorView(), PageView.class));
    }
}
