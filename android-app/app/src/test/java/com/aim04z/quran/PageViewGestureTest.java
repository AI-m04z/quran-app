package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.view.MotionEvent;
import android.view.View;


import org.junit.Test;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowLooper;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Pinch zoom and vertical scroll on the printed page, driven by real MotionEvent streams. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class PageViewGestureTest {

    private PageView view() {
        PageView v = new PageView(RuntimeEnvironment.getApplication());
        Bitmap bmp = Bitmap.createBitmap(1000, 2200, Bitmap.Config.ARGB_8888);
        v.setPage(bmp, new ArrayList<>(), new int[0], new int[0],
                0f, 0f, 1000f, 2200f, 1000f, 2200f, 0f, 0f, 1000f);
        v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1800, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 1080, 1800);
        return v;
    }

    private static long downTime = 0;

    private static MotionEvent two(int action, long t, float x0, float y0, float x1, float y1) {
        MotionEvent.PointerProperties[] p = new MotionEvent.PointerProperties[2];
        MotionEvent.PointerCoords[] c = new MotionEvent.PointerCoords[2];
        float[] xs = {x0, x1}, ys = {y0, y1};
        for (int i = 0; i < 2; i++) {
            p[i] = new MotionEvent.PointerProperties();
            p[i].id = i;
            p[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            c[i] = new MotionEvent.PointerCoords();
            c[i].x = xs[i];
            c[i].y = ys[i];
            c[i].pressure = 1f;
            c[i].size = 1f;
        }
        if (action == MotionEvent.ACTION_DOWN) downTime = t;
        return MotionEvent.obtain(downTime, t, action, 2, p, c, 0, 0, 1f, 1f, 0, 0, 0, 0);
    }

    private static MotionEvent one(int action, long t, float x, float y) {
        if (action == MotionEvent.ACTION_DOWN) downTime = t;
        return MotionEvent.obtain(downTime, t, action, x, y, 0);
    }

    @Test
    public void pinchOutZoomsInAndPinchInComesBack() {
        PageView v = view();
        long t = 0;

        // two fingers down, then spread apart
        v.onTouchEvent(one(MotionEvent.ACTION_DOWN, t += 10, 500, 900));
        v.onTouchEvent(two(MotionEvent.ACTION_POINTER_DOWN
                | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), t += 10, 500, 900, 560, 900));
        float spread = 60;
        for (int i = 0; i < 12; i++) {
            spread += 40;
            v.onTouchEvent(two(MotionEvent.ACTION_MOVE, t += 16, 530 - spread, 900, 530 + spread, 900));
        }
        v.onTouchEvent(two(MotionEvent.ACTION_POINTER_UP
                | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), t += 10, 530 - spread, 900, 530 + spread, 900));
        v.onTouchEvent(one(MotionEvent.ACTION_UP, t += 10, 530 - spread, 900));

        float zoomed = v.zoomLevel();
        assertTrue("pinch out should zoom in, got " + zoomed, zoomed > 1.2f);

        // pinch back in
        v.onTouchEvent(one(MotionEvent.ACTION_DOWN, t += 100, 400, 900));
        v.onTouchEvent(two(MotionEvent.ACTION_POINTER_DOWN
                | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), t += 10, 400, 900, 700, 900));
        float gap = 300;
        for (int i = 0; i < 12; i++) {
            gap -= 22;
            v.onTouchEvent(two(MotionEvent.ACTION_MOVE, t += 16, 550 - gap, 900, 550 + gap, 900));
        }
        v.onTouchEvent(two(MotionEvent.ACTION_POINTER_UP
                | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), t += 10, 550 - gap, 900, 550 + gap, 900));
        v.onTouchEvent(one(MotionEvent.ACTION_UP, t += 10, 550 - gap, 900));

        assertEquals("pinch in should return to fit width", 1f, v.zoomLevel(), 0.02f);
        assertEquals("offset resets when back at fit", 0f, v.offset()[0], 1f);
    }

    @Test
    public void pinchDoesNotDragThePage() {
        PageView v = view();
        long t = 0;
        v.onTouchEvent(one(MotionEvent.ACTION_DOWN, t += 10, 300, 1200));
        v.onTouchEvent(two(MotionEvent.ACTION_POINTER_DOWN
                | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), t += 10, 300, 1200, 700, 1200));
        float[] before = v.offset();
        // both fingers slide down the screen together while the gap stays the same: a scroll-like
        // move that must not be applied while a pinch is running
        for (int i = 1; i <= 8; i++) {
            v.onTouchEvent(two(MotionEvent.ACTION_MOVE, t += 16, 300, 1200 + i * 40, 700, 1200 + i * 40));
        }
        float[] after = v.offset();
        assertEquals("page must not drift vertically during a pinch", before[1], after[1], 1f);
    }

    @Test
    public void oneFingerDragScrollsAVerticalPage() {
        PageView v = view();
        long t = 0;
        v.onTouchEvent(one(MotionEvent.ACTION_DOWN, t += 10, 500, 1400));
        for (int i = 1; i <= 10; i++) {
            v.onTouchEvent(one(MotionEvent.ACTION_MOVE, t += 16, 500, 1400 - i * 40));
        }
        v.onTouchEvent(one(MotionEvent.ACTION_UP, t += 10, 500, 1000));
        assertTrue("a drag up should scroll the page down", v.offset()[1] < -10f);
    }

    private PageView ayahView(boolean[] longPressed, boolean[] tapped) {
        PageView v = new PageView(RuntimeEnvironment.getApplication());
        Bitmap bmp = Bitmap.createBitmap(1000, 2200, Bitmap.Config.ARGB_8888);
        List<float[]> polys = new ArrayList<>();
        // one ayah covering the whole page, the way the metadata's band rectangles do
        polys.add(new float[]{0, 0, 1000, 0, 1000, 2200, 0, 2200});
        v.setPage(bmp, polys, new int[]{1}, new int[]{1},
                0f, 0f, 1000f, 2200f, 1000f, 2200f, 0f, 0f, 1000f);
        v.setOnAyahTap((s, a) -> tapped[0] = true);
        v.setOnAyahLongPress((s, a, x, y) -> longPressed[0] = true);
        v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1800, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 1080, 1800);
        return v;
    }

    /** A view with a pager over pages 1..total, so a swipe has somewhere to go. */
    private PageView pagingView(int page, int total, boolean[] turned, int[] dir) {
        PageView v = new PageView(RuntimeEnvironment.getApplication());
        Bitmap bmp = Bitmap.createBitmap(1000, 2200, Bitmap.Config.ARGB_8888);
        v.setPage(bmp, new ArrayList<>(), new int[0], new int[0],
                0f, 0f, 1000f, 2200f, 1000f, 2200f, 0f, 0f, 1000f);
        v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1800, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 1080, 1800);
        v.setPager(new PageView.Pager() {
            @Override
            public Bitmap pageBitmap(int delta) {
                int p = page + delta;
                if (p < 1 || p > total) return null;
                return Bitmap.createBitmap(1000, 2200, Bitmap.Config.ARGB_8888);
            }

            @Override
            public void onPageTurn(int delta) {
                turned[0] = true;
                dir[0] = delta;
            }
        });
        return v;
    }

    /** A finger that travels sideways at a steady speed, then lifts. */
    private void swipe(PageView v, float fromX, float stepX, int steps) {
        long t = 0;
        float x = fromX;
        v.onTouchEvent(one(MotionEvent.ACTION_DOWN, t += 10, x, 900));
        for (int i = 0; i < steps; i++) {
            x += stepX;
            v.onTouchEvent(one(MotionEvent.ACTION_MOVE, t += 16, x, 900));
        }
        v.onTouchEvent(one(MotionEvent.ACTION_UP, t += 10, x, 900));
        v.settleTurnNow();
    }

    @Test
    public void aNewPageOpensAtFitWidthNotAtTheOldZoom() {
        PageView v = view();
        long t = 0;
        v.onTouchEvent(one(MotionEvent.ACTION_DOWN, t += 10, 500, 900));
        v.onTouchEvent(two(MotionEvent.ACTION_POINTER_DOWN
                | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), t += 10, 500, 900, 560, 900));
        float spread = 60;
        for (int i = 0; i < 12; i++) {
            spread += 40;
            v.onTouchEvent(two(MotionEvent.ACTION_MOVE, t += 16, 530 - spread, 900, 530 + spread, 900));
        }
        v.onTouchEvent(one(MotionEvent.ACTION_UP, t += 10, 530 - spread, 900));
        assertTrue("the page should be zoomed first", v.zoomLevel() > 1.2f);

        Bitmap next = Bitmap.createBitmap(1000, 2200, Bitmap.Config.ARGB_8888);
        v.setPage(next, new ArrayList<>(), new int[0], new int[0],
                0f, 0f, 1000f, 2200f, 1000f, 2200f, 0f, 0f, 1000f);
        // The reader asked for the zoom to survive a page turn: a reader following one line at a
        // larger size does not want to pinch again on every page.
        assertEquals("the zoom he set survives the page turn", 2.2f, v.zoomLevel(), 0.3f);
        assertTrue("and it is not mid-turn", !v.isTurning());
    }

    @Test
    public void aSidewaysSwipeTurnsThePageBothWays() {
        boolean[] turned = {false};
        int[] dir = {0};

        // push the page to the right: the next page comes in from the left, as in a printed mushaf
        PageView next = pagingView(5, 604, turned, dir);
        swipe(next, 300, 50, 10);
        assertTrue("a rightward swipe on the page should turn it", turned[0]);
        assertEquals("a rightward swipe goes to the next page", 1, dir[0]);

        // push it the other way: the previous page comes in from the right
        turned[0] = false;
        dir[0] = 0;
        PageView prev = pagingView(5, 604, turned, dir);
        swipe(prev, 800, -50, 10);
        assertTrue("a leftward swipe on the page should turn it", turned[0]);
        assertEquals("a leftward swipe goes to the previous page", -1, dir[0]);
    }

    @Test
    public void thePageFollowsTheFingerAndTheNextPageIsAlreadyThere() {
        boolean[] turned = {false};
        int[] dir = {0};
        PageView v = pagingView(5, 604, turned, dir);
        long t = 0;
        v.onTouchEvent(one(MotionEvent.ACTION_DOWN, t += 10, 300, 900));
        for (int i = 1; i <= 6; i++) {
            v.onTouchEvent(one(MotionEvent.ACTION_MOVE, t += 16, 300 + i * 50, 900));
        }
        assertTrue("the page should be turning, not panning", v.isTurning());
        assertEquals("the page should sit under the finger", 300f, v.turnOffset(), 6f);
        v.onTouchEvent(one(MotionEvent.ACTION_UP, t += 10, 600, 900));
        v.settleTurnNow();
        assertTrue("a long swipe commits the turn", turned[0]);
        assertEquals("the turn is one page", 1, dir[0]);
    }

    @Test
    public void aShortSidewaysDragFallsBackIntoPlace() {
        boolean[] turned = {false};
        int[] dir = {0};
        PageView v = pagingView(5, 604, turned, dir);
        swipe(v, 500, 10, 6);   // 60px, well under a quarter of the page
        assertTrue("a small sideways drag must not turn the page", !turned[0]);
        assertEquals("the page goes back where it was", 0f, v.turnOffset(), 0.5f);
    }

    @Test
    public void theFirstAndLastPageDoNotTurnPastTheirEnds() {
        boolean[] turned = {false};
        int[] dir = {0};

        PageView first = pagingView(1, 604, turned, dir);
        swipe(first, 800, -50, 10);   // asking for the page before page 1
        assertTrue("there is nothing before page 1", !turned[0]);

        turned[0] = false;
        dir[0] = 0;
        PageView last = pagingView(604, 604, turned, dir);
        swipe(last, 300, 50, 10);     // asking for the page after page 604
        assertTrue("there is nothing after page 604", !turned[0]);
    }

    @Test
    public void aVerticalDragPansThePageAndDoesNotTurnIt() {
        boolean[] turned = {false};
        int[] dir = {0};
        PageView v = pagingView(5, 604, turned, dir);
        long t = 0;
        v.onTouchEvent(one(MotionEvent.ACTION_DOWN, t += 10, 500, 1400));
        for (int i = 1; i <= 10; i++) {
            v.onTouchEvent(one(MotionEvent.ACTION_MOVE, t += 16, 500, 1400 - i * 40));
        }
        v.onTouchEvent(one(MotionEvent.ACTION_UP, t += 10, 500, 1000));
        v.settleTurnNow();
        assertTrue("a drag up should scroll the page down", v.offset()[1] < -10f);
        assertTrue("a vertical drag must not turn the page", !turned[0]);
        assertTrue("a vertical drag must not enter the turn state", !v.isTurning());
    }

    @Test
    public void aSidewaysDragWhileZoomedPansInsteadOfTurning() {
        boolean[] turned = {false};
        int[] dir = {0};
        PageView v = pagingView(5, 604, turned, dir);
        long t = 0;
        // pinch out to zoom in
        v.onTouchEvent(one(MotionEvent.ACTION_DOWN, t += 10, 500, 900));
        v.onTouchEvent(two(MotionEvent.ACTION_POINTER_DOWN
                | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), t += 10, 500, 900, 560, 900));
        float spread = 60;
        for (int i = 0; i < 12; i++) {
            spread += 40;
            v.onTouchEvent(two(MotionEvent.ACTION_MOVE, t += 16, 530 - spread, 900, 530 + spread, 900));
        }
        v.onTouchEvent(two(MotionEvent.ACTION_POINTER_UP
                | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), t += 10, 530 - spread, 900, 530 + spread, 900));
        v.onTouchEvent(one(MotionEvent.ACTION_UP, t += 10, 530 - spread, 900));
        assertTrue("the page should be zoomed in first", v.zoomLevel() > 1.2f);

        float before = v.offset()[0];
        swipe(v, 300, 50, 8);
        assertTrue("a sideways drag while zoomed moves the page, it does not turn it",
                v.offset()[0] != before);
        assertTrue("a sideways drag while zoomed must not turn the page", !turned[0]);
    }

    @Test
    public void aHoldOpensTheAyahMenuAndADragDoesNot() {
        boolean[] held = {false}, tapped = {false};
        PageView v = ayahView(held, tapped);
        long t = 0;
        v.onTouchEvent(one(MotionEvent.ACTION_DOWN, t += 10, 540, 900));
        ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
        assertTrue("a still finger for 700ms is a hold", held[0]);
        v.onTouchEvent(one(MotionEvent.ACTION_UP, t += 10, 540, 900));

        boolean[] held2 = {false}, tapped2 = {false};
        PageView v2 = ayahView(held2, tapped2);
        long t2 = 0;
        v2.onTouchEvent(one(MotionEvent.ACTION_DOWN, t2 += 10, 540, 900));
        for (int i = 1; i <= 8; i++) {
            v2.onTouchEvent(one(MotionEvent.ACTION_MOVE, t2 += 16, 540, 900 - i * 25));
        }
        ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
        v2.onTouchEvent(one(MotionEvent.ACTION_UP, t2 += 10, 540, 700));
        assertTrue("a drag must never open the menu", !held2[0]);
        assertTrue("a drag must never count as a tap", !tapped2[0]);
    }

    @Test
    public void aPlainTapOnAnAyahDoesNothing() {
        boolean[] held = {false}, tapped = {false};
        PageView v = ayahView(held, tapped);
        long t = 0;
        v.onTouchEvent(one(MotionEvent.ACTION_DOWN, t += 10, 540, 900));
        v.onTouchEvent(one(MotionEvent.ACTION_UP, t += 80, 540, 900));
        assertTrue("a tap must not start playback", !tapped[0]);
        assertTrue("a tap must not open the menu", !held[0]);
    }
}
