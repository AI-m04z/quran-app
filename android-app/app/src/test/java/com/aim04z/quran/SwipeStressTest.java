package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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

/**
 * The reader's second report on page turning: "الصفحات لما بتيجي تتحرك يمين وشمال يمين وشمال ساعات
 * بتعلق". Three rapid swipes were not enough to show it, so this drives the gesture the way a hand
 * does: many alternating swipes, back to back, without waiting between them.
 *
 * The two things that made it hang, both pinned here:
 *  - a turn that was still animating kept writing the page offset from its own animation on every
 *    frame, overwriting the drag that had just started, so the page appeared frozen under the
 *    finger. A new touch now finishes the committed turn and starts clean.
 *  - the turn itself decoded a plate and parsed its metadata inside the draw pass, and the plate
 *    cache held only the two immediate neighbours, so every swipe back re-decoded the page the
 *    finger had just left. The cache now keeps a small window and the turn runs after the frame.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class SwipeStressTest {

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

    private int intField(MainActivity a, String name) throws Exception {
        return (Integer) field(a, name);
    }

    private boolean boolField(Object o, String name) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.getBoolean(o);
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

    /** One swipe, dispatched without waiting for anything, then finished the way a frame would. */
    private void swipe(View page, boolean forward) {
        long t = SystemClock.uptimeMillis();
        float from = forward ? 200f : 900f, to = forward ? 900f : 200f;
        page.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, from, 900f, 0));
        for (int i = 1; i <= 8; i++) {
            float x = from + (to - from) * i / 8f;
            t += 8;   // faster than a hand: eight milliseconds a step
            page.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_MOVE, x, 900f, 0));
        }
        t += 8;
        page.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_UP, to, 900f, 0));
        ((PageView) page).settleTurnNow();
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void fortyAlternatingSwipesAllLandInTheRightPlace() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 10);
        layout(a);
        View page = find(a.getWindow().getDecorView(), PageView.class);
        assertNotNull("no page view", page);
        Object surface = field(a, "pageView");

        int expected = 10;
        for (int i = 0; i < 40; i++) {
            boolean forward = (i % 2) == 0;
            swipe(page, forward);
            expected += forward ? 1 : -1;
            assertEquals("swipe " + i + " (" + (forward ? "forward" : "back") + ") lands",
                    expected, intField(a, "page"));
        }
        assertEquals("after forty swipes the reader is where the swipes took him", 10, intField(a, "page"));
        assertSame("the reading surface was never rebuilt", surface, field(a, "pageView"));
        assertSame("and it is still the view on screen", surface,
                find(a.getWindow().getDecorView(), PageView.class));
    }

    @Test
    public void noGestureIsLeftLatchedAfterASwipe() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 10);
        layout(a);
        View page = find(a.getWindow().getDecorView(), PageView.class);
        for (int i = 0; i < 12; i++) {
            swipe(page, (i % 2) == 0);
            PageView pv = (PageView) page;
            assertFalse("no turn is still animating after swipe " + i, boolField(pv, "animating"));
            assertEquals("the offset is back at rest after swipe " + i, 0f, pv.turnOffset(), 0.01f);
            assertFalse("the page mode is not latched after swipe " + i, pv.isTurning());
        }
    }

    @Test
    public void aTouchDuringATurnDoesNotLeaveThePageStuck() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 10);
        layout(a);
        View page = find(a.getWindow().getDecorView(), PageView.class);

        // a committed forward swipe, not yet settled
        long t = SystemClock.uptimeMillis();
        page.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 200f, 900f, 0));
        for (int i = 1; i <= 8; i++) {
            t += 8;
            page.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_MOVE,
                    200f + 700f * i / 8f, 900f, 0));
        }
        t += 8;
        page.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_UP, 900f, 900f, 0));
        assertTrue("the turn is animating", boolField(page, "animating"));

        // the hand comes down again before the animation finished, and swipes the other way
        t += 20;
        page.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 900f, 900f, 0));
        assertFalse("the interrupted turn was finished, not left running",
                boolField(page, "animating"));
        for (int i = 1; i <= 8; i++) {
            t += 8;
            page.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_MOVE,
                    900f - 700f * i / 8f, 900f, 0));
        }
        t += 8;
        page.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_UP, 200f, 900f, 0));
        ((PageView) page).settleTurnNow();
        ShadowLooper.idleMainLooper();
        assertFalse("nothing is animating at the end", boolField(page, "animating"));
        // the forward turn that was committed landed; the interrupted swipe must not have wedged
        // the surface: the page is still a real page and the view is still live.
        int pageNo = intField(a, "page");
        assertTrue("the page number is in range: " + pageNo, pageNo >= 1 && pageNo <= 604);
        swipe(page, true);
        assertEquals("the surface still takes swipes afterwards", pageNo + 1, intField(a, "page"));
    }

    @Test
    public void thePagesEitherSideStayPreparedAcrossRapidSwipes() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 10);
        layout(a);
        View page = find(a.getWindow().getDecorView(), PageView.class);
        java.util.Map<?, ?> ready = (java.util.Map<?, ?>) field(a, "neighbourPages");
        for (int i = 0; i < 10; i++) {
            boolean forward = (i % 2) == 0;
            swipe(page, forward);
            int now = intField(a, "page");
            // The page just left is the one the next swipe back will need. It is normally already
            // in the cache, but the prefetch runs on its own thread, so give it a moment before
            // calling it missing.
            int wanted = forward ? now - 1 : now + 1;
            boolean there = false;
            for (int k = 0; k < 40 && !there; k++) {
                synchronized (ready) { there = ready.containsKey(wanted); }
                if (!there) {
                    Thread.sleep(50);
                    ShadowLooper.idleMainLooper();
                }
            }
            assertTrue("the page just left stays decoded (swipe " + i + ", page " + wanted + ")",
                    there);
        }
    }
}
