package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Two things a reader notices immediately when they are wrong: the times on the prayer screen and
 * which ayah a press opens.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33)
public class CorrectnessTest {

    /** Egypt is on summer time from late April to late October; the screen used a fixed +2. */
    @Test
    public void theOffsetFollowsTheEgyptianSummerTime() {
        assertEquals("July in Cairo is UTC+3", 3.0,
                Prayer.offsetHours("Africa/Cairo", 2026, 7, 15), 0.001);
        assertEquals("December in Cairo is UTC+2", 2.0,
                Prayer.offsetHours("Africa/Cairo", 2026, 12, 23), 0.001);
        assertEquals("late April, still winter time", 2.0,
                Prayer.offsetHours("Africa/Cairo", 2026, 4, 20), 0.001);
        assertEquals("early October, still summer time", 3.0,
                Prayer.offsetHours("Africa/Cairo", 2026, 10, 1), 0.001);
    }

    /**
     * Cairo, 15 July 2026, Egyptian General Authority method (Fajr 19.5, Isha 17.5).
     * The reference is Aladhan's published times for that date and place: 04:21, 06:04, 13:01,
     * 16:38, 19:58, 21:29.
     */
    @Test
    public void cairoInSummerMatchesThePublishedTimes() {
        double tz = Prayer.offsetHours("Africa/Cairo", 2026, 7, 15);
        double[] t = Prayer.times(2026, 7, 15, 30.0444, 31.2357, tz, 19.5, 17.5);
        assertNear("Fajr", 4.35, t[0]);
        assertNear("Sunrise", 6.07, t[1]);
        assertNear("Dhuhr", 13.02, t[2]);
        assertNear("Asr", 16.63, t[3]);
        assertNear("Maghrib", 19.97, t[4]);
        assertNear("Isha", 21.48, t[5]);
    }

    private void assertNear(String name, double expected, double actual) {
        assertTrue(name + " was " + actual + ", expected about " + expected,
                Math.abs(expected - actual) < 0.05);
    }

    /**
     * The metadata's bands overlap: one ayah can own two lines and another sits between them.
     * A press inside the middle band belongs to the ayah that owns that band, not to the first
     * ayah whose overall box happens to contain the point.
     */
    @Test
    public void aPressOpensTheAyahWhoseBandItLandsIn() throws Exception {
        PageView v = new PageView(RuntimeEnvironment.getApplication());
        Bitmap bmp = Bitmap.createBitmap(1000, 2200, Bitmap.Config.ARGB_8888);
        List<float[]> polys = new ArrayList<>();
        // ayah 1: lines at 0..100 and 150..250, so its box spans 0..250
        polys.add(new float[]{0, 0, 1000, 0, 1000, 100, 0, 100,
                              0, 150, 1000, 150, 1000, 250, 0, 250});
        // ayah 2: the line between them, 100..150
        polys.add(new float[]{0, 100, 1000, 100, 1000, 150, 0, 150});
        v.setPage(bmp, polys, new int[]{1, 1}, new int[]{1, 2},
                0f, 0f, 1000f, 2200f, 0f, 0f, 0f, 0f, 0f);
        v.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2200, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 1000, 2200);

        Method hit = PageView.class.getDeclaredMethod("hitTest", float.class, float.class);
        hit.setAccessible(true);
        // a point on ayah 2's own line, which the old first-box rule gave to ayah 1
        assertEquals("the press belongs to ayah 2", 1, (int) hit.invoke(v, 500f, 125f));
        // and a point on ayah 1's own line still belongs to ayah 1
        assertEquals("the press belongs to ayah 1", 0, (int) hit.invoke(v, 500f, 40f));
        assertEquals("and to ayah 1 on its second line", 0, (int) hit.invoke(v, 500f, 200f));
    }

    /** The bands are mapped onto the bitmap the way the artwork's viewBox maps onto it. */
    @Test
    public void theBandsScaleWithTheActualPageImage() throws Exception {
        PageView v = new PageView(RuntimeEnvironment.getApplication());
        Bitmap bmp = Bitmap.createBitmap(1080, 1785, Bitmap.Config.ARGB_8888);
        List<float[]> polys = new ArrayList<>();
        // half the viewBox, so half the bitmap
        polys.add(new float[]{0, 0, 345, 0, 345, 275, 0, 275});
        v.setPage(bmp, polys, new int[]{1}, new int[]{1},
                0f, 0f, 345f, 550f, 0f, 0f, 0f, 0f, 0f);
        Field f = PageView.class.getDeclaredField("boxes");
        f.setAccessible(true);
        List<?> boxes = (List<?>) f.get(v);
        Object box = boxes.get(0);
        android.graphics.RectF bounds = (android.graphics.RectF)
                box.getClass().getField("bounds").get(box);
        assertEquals("the band spans the whole width", 1080f, bounds.right, 1f);
        assertEquals("and half the height of this plate", 892f, bounds.bottom, 1f);
    }
}
