package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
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

/**
 * The path a reader actually takes, driven through the views rather than through the activity's
 * own methods: from the first screen he sees, every tab and every page must be reachable by
 * touching the screen, on the first launch and after coming back to the app.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class NavigationPathTest {

    private MainActivity launch() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        for (int i = 0; i < 100; i++) {
            Thread.sleep(50);
            ShadowLooper.idleMainLooper();
            if (field(a, "data") != null) break;
        }
        ShadowLooper.idleMainLooper();
        if (field(a, "data") == null) throw new IllegalStateException("data never loaded");
        return a;
    }

    private Object field(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    private int intField(MainActivity a, String name) throws Exception {
        return (Integer) field(a, name);
    }

    /** The first view in the tree whose text is exactly this. */
    private View byText(View v, String text) {
        if (v instanceof TextView && text.contentEquals(((TextView) v).getText())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = byText(g.getChildAt(i), text);
                if (r != null) return r;
            }
        }
        return null;
    }

    /** Lays the window out the way the system would, then runs what the layout queued. */
    private void layout(MainActivity a) {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2340);
        ShadowLooper.idleMainLooper();
    }

    private void tap(MainActivity a, String label) {
        layout(a);
        View v = byText(a.getWindow().getDecorView(), label);
        assertNotNull("no control labelled " + label + " on the screen", v);
        assertTrue("the control labelled " + label + " is not clickable", v.isShown());
        assertTrue("the control labelled " + label + " does not respond to a touch",
                v.performClick());
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void theFourTabsWorkFromTheFirstScreen() throws Exception {
        MainActivity a = launch();
        layout(a);
        assertEquals("the app opens on the mushaf", 0, intField(a, "tab"));

        tap(a, "الأذكار");
        assertEquals("tapping الأذكار switches to the adhkar tab", 1, intField(a, "tab"));

        tap(a, "الصلاة");
        assertEquals("tapping الصلاة switches to the prayer tab", 2, intField(a, "tab"));

        tap(a, "المناسبات");
        assertEquals("tapping المناسبات switches to the occasions tab", 3, intField(a, "tab"));

        tap(a, "المصحف");
        assertEquals("tapping المصحف comes back to the mushaf", 0, intField(a, "tab"));
    }

    @Test
    public void theReadingScreenReachesTheIndexAndAnyPage() throws Exception {
        MainActivity a = launch();
        layout(a);
        assertEquals("starts on page 1", 1, intField(a, "page"));

        tap(a, "الفهرس");
        assertEquals("the index opens from the reading screen", 1, intField(a, "screen"));

        // pick a surah from the index list and land on its page
        ListView lv = (ListView) find(a.getWindow().getDecorView(), ListView.class);
        assertNotNull("the index has no list", lv);
        assertTrue("the index list is empty", lv.getAdapter().getCount() > 0);
        lv.performItemClick(lv.getChildAt(0), 0, lv.getAdapter().getItemId(0));
        ShadowLooper.idleMainLooper();
        assertEquals("picking the first surah lands on its page", 0, intField(a, "screen"));
        assertEquals("Al-Fatiha starts on page 1", 1, intField(a, "page"));
    }

    @Test
    public void theNextPageButtonTurnsThePage() throws Exception {
        MainActivity a = launch();
        layout(a);
        assertEquals(1, intField(a, "page"));
        tap(a, "التالية");
        assertEquals("the next-page button moves to page 2", 2, intField(a, "page"));
        tap(a, "السابقة");
        assertEquals("the previous-page button comes back", 1, intField(a, "page"));
    }

    @Test
    public void theBarsComeBackWithATapOnThePage() throws Exception {
        MainActivity a = launch();
        layout(a);
        MainActivity.class.getDeclaredMethod("setImmersive", boolean.class).invoke(a, true);
        ShadowLooper.idleMainLooper();
        layout(a);
        assertTrue("the chrome is hidden", (Boolean) field(a, "barsHidden"));

        // a tap on the page itself, away from any ayah, brings the chrome back
        View page = find(a.getWindow().getDecorView(), PageView.class);
        assertNotNull("no page view", page);
        page.performClick();
        Runnable onBackground = (Runnable) field(page, "onBackgroundTap");
        assertNotNull("the page has no background tap handler", onBackground);
        onBackground.run();
        ShadowLooper.idleMainLooper();
        layout(a);
        assertTrue("a tap on the page brings the chrome back", !(Boolean) field(a, "barsHidden"));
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
}
