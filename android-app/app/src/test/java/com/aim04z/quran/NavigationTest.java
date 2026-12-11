package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

/**
 * Getting in and out of the mushaf: the tab always returns to the reading page and keeps the
 * place, and Android back lands on the reading page from every sub-screen instead of closing
 * the app.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class NavigationTest {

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

    private Object field(MainActivity a, String name) throws Exception {
        Field f = MainActivity.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(a);
    }

    private int intField(MainActivity a, String name) throws Exception {
        return (Integer) field(a, name);
    }

    private void call(MainActivity a, String name, Class<?>[] types, Object... args) throws Exception {
        java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        m.invoke(a, args);
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void theMushafTabComesBackToThePageHeWasReading() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 137);
        assertEquals("the page is 137", 137, intField(a, "page"));

        call(a, "showTab", new Class<?>[]{int.class}, 2);   // prayer
        call(a, "showTab", new Class<?>[]{int.class}, 1);   // adhkar
        call(a, "showTab", new Class<?>[]{int.class}, 0);   // back to the mushaf

        assertEquals("the mushaf tab returns to the reading page", 0, intField(a, "tab"));
        assertEquals("and keeps the page he was on", 137, intField(a, "page"));
    }

    @Test
    public void backFromAnotherTabLandsOnTheReadingPage() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 42);
        call(a, "showTab", new Class<?>[]{int.class}, 2);
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertEquals("back returns to the mushaf tab", 0, intField(a, "tab"));
        assertEquals("on the page he was reading", 42, intField(a, "page"));
        assertTrue("the app must not close from a sub-screen", !a.isFinishing());
    }

    @Test
    public void backFromTheIndexAndTheAboutScreenLandsOnTheReadingPage() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 7);
        call(a, "buildIndex", new Class<?>[]{});
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertEquals("back from the index is the reading page", 0, intField(a, "tab"));
        assertTrue("the app stays open", !a.isFinishing());

        call(a, "buildAbout", new Class<?>[]{});
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertEquals("back from about is the reading page", 0, intField(a, "tab"));
        assertTrue("the app stays open", !a.isFinishing());
    }

    @Test
    public void backFromAnAdhkarChapterLandsOnTheReadingPage() throws Exception {
        MainActivity a = launch();
        call(a, "showTab", new Class<?>[]{int.class}, 1);
        Data data = (Data) field(a, "data");
        java.util.LinkedHashMap<Integer, List<Data.Dhikr>> byChapter = new java.util.LinkedHashMap<>();
        for (Data.Dhikr k : data.adhkar) {
            List<Data.Dhikr> l = byChapter.get(k.chapter);
            if (l == null) { l = new java.util.ArrayList<>(); byChapter.put(k.chapter, l); }
            l.add(k);
        }
        List<Data.Dhikr> first = byChapter.values().iterator().next();
        call(a, "showChapter", new Class<?>[]{List.class}, first);
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertEquals("back from a chapter is the reading page", 0, intField(a, "tab"));
        assertTrue("the app stays open", !a.isFinishing());
    }

    @Test
    public void tappingTheTabHeIsOnReturnsToThatSectionsRoot() throws Exception {
        MainActivity a = launch();
        call(a, "showTab", new Class<?>[]{int.class}, 1);
        Data data = (Data) field(a, "data");
        java.util.LinkedHashMap<Integer, List<Data.Dhikr>> byChapter = new java.util.LinkedHashMap<>();
        for (Data.Dhikr k : data.adhkar) {
            List<Data.Dhikr> l = byChapter.get(k.chapter);
            if (l == null) { l = new java.util.ArrayList<>(); byChapter.put(k.chapter, l); }
            l.add(k);
        }
        call(a, "showChapter", new Class<?>[]{List.class}, byChapter.values().iterator().next());
        assertEquals("inside a chapter", 4, intField(a, "screen"));
        call(a, "showTab", new Class<?>[]{int.class}, 1);
        assertEquals("tapping the same tab goes back to the chapter list", 3, intField(a, "screen"));
    }

    @Test
    public void backFromTheReadingPageLeavesTheApp() throws Exception {
        MainActivity a = launch();
        assertEquals("on the reading page", 0, intField(a, "tab"));
        assertEquals("and on the page screen", 0, intField(a, "screen"));
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertTrue("back from the reading page closes the app, as it should", a.isFinishing());
    }

    @Test
    public void backClosesTheTafsirPanelBeforeLeavingThePage() throws Exception {
        MainActivity a = launch();
        call(a, "showPage", new Class<?>[]{int.class}, 3);
        call(a, "showAyahPanel", new Class<?>[]{int.class, int.class, int.class}, 2, 3, 2);
        View panel = a.findViewById(0x7f0f0001);
        assertTrue("the panel is open", panel != null);
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertTrue("back closes the panel", a.findViewById(0x7f0f0001) == null);
        assertEquals("and stays on the reading page", 0, intField(a, "tab"));
        assertTrue("the app stays open", !a.isFinishing());
    }
}
