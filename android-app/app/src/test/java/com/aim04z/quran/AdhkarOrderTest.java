package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The adhkar order the reader asked for, checked against the shipped data: all of the morning
 * remembrances, then all of the evening ones, then the du'as for oneself, then the du'as for
 * other people, then the rest of the book. The morning and evening wordings come from the
 * source's own two recitations for each entry of chapter 27, not from a rewrite.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class AdhkarOrderTest {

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

    private Object field(Object a, String name) throws Exception {
        Field f = a.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(a);
    }

    private void call(MainActivity a, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = MainActivity.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        m.invoke(a, args);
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

    @SuppressWarnings("unchecked")
    private List<Data.AdhkarGroup> groups(MainActivity a) throws Exception {
        return (List<Data.AdhkarGroup>) ((Data) field(a, "data")).adhkarGroups;
    }

    @Test
    public void theMorningAndEveningListsComeFirstAndCarryTheSourcesOwnWordings() throws Exception {
        MainActivity a = launch();
        List<Data.AdhkarGroup> g = groups(a);
        assertTrue("the adhkar list has groups", g.size() > 3);
        assertEquals("the morning list is first", "أذكار الصباح", g.get(0).title);
        assertEquals("the evening list is second", "أذكار المساء", g.get(1).title);
        assertEquals("under one heading", "أذكار الصباح والمساء", g.get(0).heading);
        assertEquals("they hold the same entries", g.get(0).entries.size(), g.get(1).entries.size());
        assertTrue("and there is at least one", g.get(0).entries.size() >= 1);
        for (int i = 0; i < g.get(0).entries.size(); i++) {
            Data.Dhikr m = g.get(0).entries.get(i), e = g.get(1).entries.get(i);
            assertEquals("same dhikr in both lists", m.hisn, e.hisn);
            assertTrue("the evening text is the evening wording: " + e.arabic,
                    Data.plainArabic(e.arabic).contains("امس"));
            assertFalse("and it is not a copy of the morning one", m.arabic.equals(e.arabic));
        }
    }

    @Test
    public void theEntriesWithOneWordingAppearOnceUnderAClearLabel() throws Exception {
        MainActivity a = launch();
        List<Data.AdhkarGroup> g = groups(a);
        int bothAt = -1;
        for (int i = 0; i < g.size(); i++) {
            if ("أذكار تقال في الصباح والمساء".equals(g.get(i).title)) { bothAt = i; break; }
        }
        assertTrue("the entries said in both are their own labelled list", bothAt > 1);
        assertEquals("the label is above them", "تقال في الصباح والمساء", g.get(bothAt).heading);
        assertTrue("and it holds the rest of the chapter", g.get(bothAt).entries.size() >= 10);
    }

    @Test
    public void theRestOfTheOrderIsYourselfThenOthersThenTheBook() throws Exception {
        MainActivity a = launch();
        List<Data.AdhkarGroup> g = groups(a);
        int selfAt = -1;
        for (int i = 0; i < g.size(); i++) if ("أدعية لنفسك".equals(g.get(i).heading)) { selfAt = i; break; }
        assertTrue("the du'as for yourself come before the rest", selfAt > 0);
        int othersAt = -1;
        for (int i = 0; i < g.size(); i++) {
            if ("دعاء لغيرك".equals(g.get(i).heading)) { othersAt = i; break; }
        }
        assertTrue("the du'as for other people come after them", othersAt > selfAt);
        assertTrue("the du'a for the sick is in the set for other people", hasChapter(g, othersAt, 49));
        assertTrue("the du'a for the dead is in the set for other people", hasChapter(g, othersAt, 55));
        assertTrue("a du'a for yourself is not in that set", !hasChapter(g, othersAt, 35));

        int restAt = -1;
        for (int i = 0; i < g.size(); i++) {
            if ("بقية الأبواب".equals(g.get(i).heading)) { restAt = i; break; }
        }
        assertTrue("the rest of the book comes last", restAt > othersAt);
        assertEquals("the rest ends the list", g.size() - 1, lastIndex(g, restAt));
    }

    @Test
    public void everyDhikrAppearsExactlyOnce() throws Exception {
        MainActivity a = launch();
        List<Data.AdhkarGroup> g = groups(a);
        // A dhikr with a real evening wording is in both the morning and the evening list on
        // purpose; everything else must appear exactly once. Nothing may appear three times, and
        // the "said in both" list must not repeat anything from the morning and evening pair.
        Data d = (Data) field(a, "data");
        Map<Integer, Integer> times = new java.util.HashMap<>();
        for (Data.AdhkarGroup gr : g) {
            for (Data.Dhikr k : gr.entries) {
                Integer n = times.get(k.hisn);
                times.put(k.hisn, n == null ? 1 : n + 1);
            }
        }
        assertEquals("every dhikr in the book is in the list", d.adhkar.size(), times.size());
        int twice = 0;
        for (Map.Entry<Integer, Integer> e : times.entrySet()) {
            assertTrue("entry " + e.getKey() + " appears " + e.getValue() + " times",
                    e.getValue() <= 2);
            if (e.getValue() == 2) twice++;
        }
        assertEquals("only the split entries appear twice", g.get(0).entries.size(), twice);
    }

    @Test
    public void theListShowsTheHeadingsAndOpeningOneShowsTheSet() throws Exception {
        MainActivity a = launch();
        call(a, "showTab", new Class<?>[]{int.class}, 1);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2340);
        ShadowLooper.idleMainLooper();
        ListView lv = (ListView) find(root, ListView.class);
        assertNotNull("the adhkar list is missing", lv);
        assertTrue("the list is empty", lv.getAdapter().getCount() > 5);
        // row 0 is the heading: it must not open anything
        lv.performItemClick(lv.getChildAt(0), 0, lv.getAdapter().getItemId(0));
        ShadowLooper.idleMainLooper();
        assertEquals("a heading is a label, not a screen", 3, (int) intField(a, "screen"));
        // row 1 is the morning and evening set
        lv.performItemClick(lv.getChildAt(1), 1, lv.getAdapter().getItemId(1));
        ShadowLooper.idleMainLooper();
        assertEquals("the set opens", 4, (int) intField(a, "screen"));
    }

    private boolean hasChapter(List<Data.AdhkarGroup> g, int from, int chapter) {
        for (int i = from; i < g.size(); i++) {
            if (i > from && g.get(i).heading != null) break;
            for (Data.Dhikr k : g.get(i).entries) if (k.chapter == chapter) return true;
        }
        return false;
    }

    private int lastIndex(List<Data.AdhkarGroup> g, int from) {
        int last = from;
        for (int i = from; i < g.size(); i++) if (g.get(i).heading == null) last = i;
        return last;
    }

    private Object intField(Object a, String name) throws Exception {
        return field(a, name);
    }
}
