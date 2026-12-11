package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.view.MotionEvent;
import android.view.View;


import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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
}
