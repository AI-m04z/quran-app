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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The adhkar order he asked for, in his words: أذكار الصباح كاملة في قسم لوحدها، وأذكار المساء
 * كاملة في قسم لوحدها، والدعاء للنفس الأول وبعده التحصين.
 *
 * 0.5.2 shipped three entries split into the morning and evening lists and thirteen in a third
 * "said at both" bucket, which is not what he asked for and is why he said the lists were
 * incomplete. Chapter 27 has 24 entries. Where the book gives one wording, the entry now appears in
 * both lists with the book's own chapter title as its timing line; where it gives two wordings,
 * each list gets its own. One entry is placed in the morning by the book's own instruction
 * ("إذا أصبحَ"), so it is a morning dhikr and not an evening one.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class AdhkarOrderTest {

    private static final int CHAPTER = 27;
    private static final int MORNING_ONLY = 95;
    private static final int EVENING_WORDING_NOT_ESTABLISHED = 90;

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

    private int chapterCount(MainActivity a) throws Exception {
        Data d = (Data) field(a, "data");
        int n = 0;
        for (Data.Dhikr k : d.adhkar) if (k.chapter == CHAPTER) n++;
        return n;
    }

    @Test
    public void theMorningListIsTheWholeChapter() throws Exception {
        MainActivity a = launch();
        List<Data.AdhkarGroup> g = groups(a);
        assertEquals("the morning list is first", "أذكار الصباح", g.get(0).title);
        assertEquals("under the book's own heading", "أذكار الصباح والمساء", g.get(0).heading);
        assertEquals("it holds every entry that verified, and only those",
                chapterCount(a), g.get(0).entries.size());
        assertEquals("21 in the morning list, after 80, 89 and 81 were removed as weak",
                21, g.get(0).entries.size());
        for (Data.Dhikr k : g.get(0).entries) {
            assertEquals("only chapter 27 is in the morning list", CHAPTER, k.chapter);
            assertFalse("no card is empty: " + k.hisn, k.arabic.trim().isEmpty());
        }
    }

    @Test
    public void theEveningListIsTheWholeChapterExceptTheMorningOnlyEntry() throws Exception {
        MainActivity a = launch();
        List<Data.AdhkarGroup> g = groups(a);
        assertEquals("the evening list is second", "أذكار المساء", g.get(1).title);
        assertEquals("19 in the evening list: the morning-only entry, and 90 whose evening wording is not established",
                19, g.get(1).entries.size());
        boolean sawMorningOnly = false;
        for (Data.Dhikr k : g.get(1).entries) {
            assertEquals("only chapter 27 is in the evening list", CHAPTER, k.chapter);
            if (k.hisn == MORNING_ONLY) sawMorningOnly = true;
        }
        assertFalse("the morning-only dhikr is not offered as an evening one", sawMorningOnly);
    }

    @Test
    public void theEntryWithItsOwnEveningWordingCarriesThatWording() throws Exception {
        MainActivity a = launch();
        List<Data.AdhkarGroup> g = groups(a);
        // 77, 78 and 90 publish a separate evening recitation in the source. 80, 81 and 89 were
        // removed for their grading, and 90's evening wording is the one that did not hold up, so
        // only its morning half is offered and the pair is not a shared-wording pair.
        int[] split = {77, 78};
        for (int hisn : split) {
            Data.Dhikr m = find(g.get(0).entries, hisn), e = find(g.get(1).entries, hisn);
            assertNotNull("entry " + hisn + " is in the morning list", m);
            assertNotNull("entry " + hisn + " is in the evening list", e);
            assertFalse("entry " + hisn + " has its own evening wording, not a copy",
                    m.arabic.equals(e.arabic));
            assertTrue("and that wording is the evening one: " + e.arabic,
                    Data.plainArabic(e.arabic).contains("امس"));
            assertFalse("it is not marked as shared", e.sharedWording);
        }
    }

    @Test
    public void theEntryWithOneWordingIsInBothListsAndSaysSo() throws Exception {
        MainActivity a = launch();
        List<Data.AdhkarGroup> g = groups(a);
        // 75 is Ayat al-Kursi: one wording, said morning and evening
        Data.Dhikr m = find(g.get(0).entries, 75), e = find(g.get(1).entries, 75);
        assertNotNull(m);
        assertNotNull("the shared dhikr is in the evening list too", e);
        assertEquals("with the same wording", m.arabic, e.arabic);
        assertTrue("and marked as said at both times", m.sharedWording);
        assertEquals("the card says when, in the book's own words",
                "أذكار الصباح والمساء", m.timing);
        assertEquals("on the evening card too", "أذكار الصباح والمساء", e.timing);
    }

    @Test
    public void theOrderIsMorningEveningSelfThenTahsin() throws Exception {
        MainActivity a = launch();
        List<Data.AdhkarGroup> g = groups(a);
        assertEquals("morning first", "أذكار الصباح", g.get(0).title);
        assertEquals("evening second", "أذكار المساء", g.get(1).title);
        assertEquals("then the du'as for yourself", "الدعاء للنفس", g.get(2).heading);
        int tahsinAt = -1;
        for (int i = 0; i < g.size(); i++) {
            if ("التحصين".equals(g.get(i).heading)) { tahsinAt = i; break; }
        }
        assertTrue("التحصين comes after the du'as for yourself", tahsinAt > 2);
        for (int i = tahsinAt; i < g.size(); i++) {
            assertTrue("التحصين is the last section: nothing follows it as its own heading",
                    g.get(i).heading == null || "التحصين".equals(g.get(i).heading));
        }
        int selfAt = -1;
        for (int i = 0; i < g.size(); i++) {
            if ("الدعاء للنفس".equals(g.get(i).heading)) { selfAt = i; break; }
        }
        assertTrue("nothing but the two lists comes before الدعاء للنفس", selfAt == 2);
    }

    @Test
    public void everyDhikrIsInTheListAndOnlyChapter27IsInBoth() throws Exception {
        MainActivity a = launch();
        List<Data.AdhkarGroup> g = groups(a);
        Data d = (Data) field(a, "data");
        Map<Integer, Integer> times = new HashMap<>();
        for (Data.AdhkarGroup gr : g) {
            for (Data.Dhikr k : gr.entries) {
                Integer n = times.get(k.hisn);
                times.put(k.hisn, n == null ? 1 : n + 1);
            }
        }
        assertEquals("every dhikr in the book is in the list", d.adhkar.size(), times.size());
        for (Map.Entry<Integer, Integer> e : times.entrySet()) {
            Data.Dhikr k = null;
            for (Data.Dhikr x : d.adhkar) if (x.hisn == e.getKey()) { k = x; break; }
            assertNotNull(k);
            int expected = (k.chapter == CHAPTER && k.hisn != MORNING_ONLY
                    && k.hisn != EVENING_WORDING_NOT_ESTABLISHED) ? 2 : 1;
            assertEquals("entry " + e.getKey() + " (chapter " + k.chapter + ")",
                    expected, (int) e.getValue());
        }
    }

    @Test
    public void theCardCarriesTheDuAaTheTimingAndTheReferenceAndNoPlaceholder() throws Exception {
        MainActivity a = launch();
        call(a, "showTab", new Class<?>[]{int.class}, 1);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2340);
        ShadowLooper.idleMainLooper();
        ListView lv = (ListView) find(root, ListView.class);
        assertNotNull(lv);
        // row 0 is the heading, row 1 the morning set
        lv.performItemClick(lv.getChildAt(1), 1, lv.getAdapter().getItemId(1));
        ShadowLooper.idleMainLooper();
        root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2340);
        ShadowLooper.idleMainLooper();
        assertTrue("the timing line is on the card",
                hasText(root, "وقت القول · أذكار الصباح والمساء"));
        assertTrue("the reference is on the card", hasText(root, "حصن المسلم"));
        assertFalse("no 'why was it said' question any more", hasText(root, "ده اتقال ليه؟"));
        assertFalse("and no apology for a missing reason", hasText(root, "المصدر ماذكرش"));
        assertFalse("no placeholder for a missing narration", hasText(root, "لا يوجد"));
    }

    private Data.Dhikr find(List<Data.Dhikr> l, int hisn) {
        for (Data.Dhikr k : l) if (k.hisn == hisn) return k;
        return null;
    }

    private boolean hasText(View v, String needle) {
        if (v instanceof android.widget.TextView) {
            CharSequence t = ((android.widget.TextView) v).getText();
            if (t != null && t.toString().contains(needle)) return true;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (hasText(g.getChildAt(i), needle)) return true;
            }
        }
        return false;
    }
}
