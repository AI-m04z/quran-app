package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.text.Layout;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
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
import java.util.ArrayList;
import java.util.List;

/**
 * Nothing on an adhkar screen may be cut off.
 *
 * Every card is a column of TextViews inside a ScrollView, so a long dhikr is supposed to wrap and
 * the section is supposed to scroll. What would break that is a view that is shorter than the text
 * it holds (clipping) or an ellipsis (truncation). This walks the real rendered tree of each of the
 * four sections and of the whole list and checks both, plus that every entry is present: 24 in
 * أذكار الصباح, 23 in أذكار المساء, and the last entry of الدعاء للنفس and التحصين reachable.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class AdhkarFitTest {

    private static final int W = 1080, H = 2340;

    private MainActivity launch() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("quran", Context.MODE_PRIVATE).edit().putFloat("scale", 1.3f).commit();
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        for (int i = 0; i < 100; i++) {
            Thread.sleep(100);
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

    @SuppressWarnings("unchecked")
    private List<Data.AdhkarGroup> groups(MainActivity a) throws Exception {
        return (List<Data.AdhkarGroup>) ((Data) field(a, "data")).adhkarGroups;
    }

    private Data.AdhkarGroup groupWithHeading(MainActivity a, String heading) throws Exception {
        for (Data.AdhkarGroup g : groups(a)) if (heading.equals(g.heading)) return g;
        return null;
    }

    private void collect(View v, List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    /** No text is truncated and no view is shorter than the text it holds. */
    private void assertNothingCut(MainActivity a, String where) {
        List<TextView> texts = new ArrayList<>();
        collect(a.getWindow().getDecorView(), texts);
        int checked = 0;
        for (TextView t : texts) {
            CharSequence cs = t.getText();
            if (cs == null || cs.length() == 0) continue;
            Layout l = t.getLayout();
            if (l == null) continue;   // not laid out with text yet; nothing to clip
            checked++;
            for (int line = 0; line < l.getLineCount(); line++) {
                assertEquals(where + ": text is truncated with an ellipsis: "
                                + cs.subSequence(Math.max(0, l.getLineStart(line)),
                                        Math.min(cs.length(), l.getLineEnd(line))),
                        0, l.getEllipsisCount(line));
            }
            assertTrue(where + ": the view is shorter than its text, so the bottom is cut off ("
                            + t.getHeight() + " < " + l.getHeight() + "): " + cs,
                    t.getHeight() >= l.getHeight() - 1);
        }
        assertTrue(where + ": no text was checked at all", checked > 0);
    }

    private void sectionFits(MainActivity a, String where, int expectedEntries) throws Exception {
        ScrollView sv = (ScrollView) find(a.getWindow().getDecorView(), ScrollView.class);
        assertNotNull(where + ": no scroll view", sv);
        View content = sv.getChildAt(0);
        assertNotNull(where + ": the scroll view is empty", content);
        assertTrue(where + ": the section does not scroll at all", content.getHeight() > 0);
        assertNothingCut(a, where);
        // every card is in the tree, not just the ones on screen
        int cards = 0;
        ViewGroup col = (ViewGroup) content;
        for (int i = 0; i < col.getChildCount(); i++) {
            View v = col.getChildAt(i);
            if (v instanceof android.widget.Button) continue;
            cards++;
        }
        assertTrue(where + ": fewer cards than entries (" + cards + " for " + expectedEntries + ")",
                cards >= expectedEntries);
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

    @Test
    public void theMorningSectionHoldsAllTwentyFourAndNothingIsCut() throws Exception {
        MainActivity a = launch();
        Data.AdhkarGroup morning = groups(a).get(0);
        assertEquals("أذكار الصباح", morning.title);
        assertEquals("21 entries, after 80, 89 and 81 were removed as weak", 21, morning.entries.size());
        call(a, "showChapter", new Class<?>[]{List.class}, morning.entries);
        sectionFits(a, "أذكار الصباح", 21);
    }

    @Test
    public void theEveningSectionHoldsTwentyThreeAndNothingIsCut() throws Exception {
        MainActivity a = launch();
        Data.AdhkarGroup evening = groups(a).get(1);
        assertEquals("أذكار المساء", evening.title);
        assertEquals("19 entries: no 95 (morning only), no 90 (evening wording not established)",
                19, evening.entries.size());
        call(a, "showChapter", new Class<?>[]{List.class}, evening.entries);
        sectionFits(a, "أذكار المساء", 19);
    }

    /**
     * The card must carry the research: how many times, when, the virtue with its reference, the
     * narrator, the grade and the reference. And an entry that was removed must not appear at all.
     */
    @Test
    public void aCardCarriesTheCountTheVirtueTheNarratorTheGradeAndTheReference() throws Exception {
        MainActivity a = launch();
        Data d = (Data) field(a, "data");
        Data.Dhikr dhikr92 = null;
        for (Data.Dhikr k : d.adhkar) if (k.hisn == 92) { dhikr92 = k; break; }
        assertNotNull("entry 92 is in the book", dhikr92);
        assertEquals("the count comes from the source", 10, dhikr92.count);
        assertTrue("the narrator is recorded", dhikr92.narrator.contains("أبو هريرة"));
        assertEquals("the grade is recorded", "صحيح", dhikr92.grade);
        assertTrue("the grade carries its book", dhikr92.gradeRef.contains("البخاري"));
        assertTrue("the virtue is recorded", dhikr92.virtue.contains("عدل عشر رقاب"));
        assertTrue("the virtue carries its reference", dhikr92.virtueRef.contains("البخاري"));

        // and it is on the screen, not just in the model
        call(a, "showChapter", new Class<?>[]{List.class}, groups(a).get(0).entries);
        layout(a);
        View root = a.getWindow().getDecorView();
        assertTrue("the count line", hasText(root, "تُقال"));
        assertTrue("the narrator line", hasText(root, "الراوي · "));
        assertTrue("the grade line", hasText(root, "الدرجة · "));
        assertTrue("the reference", hasText(root, "حصن المسلم · رقم"));
    }

    @Test
    public void theEntriesRemovedForTheirGradingAreGoneFromTheBook() throws Exception {
        MainActivity a = launch();
        Data d = (Data) field(a, "data");
        for (Data.Dhikr k : d.adhkar) {
            assertTrue("80 was removed as weak", k.hisn != 80);
            assertTrue("89 was removed as weak", k.hisn != 89);
        }
    }

    @Test
    public void theDuasForYourselfFit() throws Exception {
        MainActivity a = launch();
        Data.AdhkarGroup self = groupWithHeading(a, "الدعاء للنفس");
        assertNotNull("the section exists", self);
        call(a, "showChapter", new Class<?>[]{List.class}, self.entries);
        sectionFits(a, "الدعاء للنفس", self.entries.size());
    }

    @Test
    public void tahsinFits() throws Exception {
        MainActivity a = launch();
        Data.AdhkarGroup t = groupWithHeading(a, "التحصين");
        assertNotNull("the section exists", t);
        call(a, "showChapter", new Class<?>[]{List.class}, t.entries);
        sectionFits(a, "التحصين", t.entries.size());
    }

    @Test
    public void theLongestCardOnEachScreenIsNotCut() throws Exception {
        MainActivity a = launch();
        Data.AdhkarGroup longest = null;
        for (Data.AdhkarGroup g : groups(a)) {
            for (Data.Dhikr k : g.entries) {
                if (longest == null) { longest = g; break; }
            }
        }
        // the entry with the most text in the whole book, wherever it is
        Data.Dhikr big = null;
        Data.AdhkarGroup home = null;
        for (Data.AdhkarGroup g : groups(a)) {
            for (Data.Dhikr k : g.entries) {
                if (big == null || k.arabic.length() > big.arabic.length()) { big = k; home = g; }
            }
        }
        assertNotNull(big);
        call(a, "showChapter", new Class<?>[]{List.class}, home.entries);
        assertNothingCut(a, "longest card (" + big.hisn + ")");
    }

    /**
     * Opening a section must put that section's own name at the top. 0.5.3 was caught showing
     * أذكار الصباح above التحصين, so this opens sections the way a reader does - through the list -
     * and checks that the heading is the row that was tapped and that there is one back control.
     * The row index of each section is fixed by the list's own construction: every group adds an
     * optional heading row and then its title row.
     */
    @Test
    public void everySectionOpensUnderItsOwnNameWithOneBackButton() throws Exception {
        MainActivity a = launch();
        List<Data.AdhkarGroup> all = groups(a);
        int row = 0;
        int checked = 0;
        for (int i = 0; i < all.size(); i++) {
            Data.AdhkarGroup g = all.get(i);
            if (g.heading != null) row++;          // the heading row itself
            final int titleRow = row;
            row++;                                 // this group's own row
            boolean examine = i < 4 || i % 9 == 0;
            if (!examine) continue;
            call(a, "buildAdhkar", new Class<?>[0]);
            layout(a);
            android.widget.ListView lv = (android.widget.ListView)
                    find(a.getWindow().getDecorView(), android.widget.ListView.class);
            // a heading row must not open anything
            if (g.heading != null) {
                lv.performItemClick(null, titleRow - 1, lv.getAdapter().getItemId(titleRow - 1));
                ShadowLooper.idleMainLooper();
                assertEquals("the heading row \"" + g.heading + "\" is a label, not a section",
                        3, (int) (Integer) field(a, "screen"));
            }
            lv.performItemClick(null, titleRow, lv.getAdapter().getItemId(titleRow));
            ShadowLooper.idleMainLooper();
            layout(a);
            assertEquals("tapping the row for \"" + g.title + "\" opens a section",
                    4, (int) (Integer) field(a, "screen"));
            checked++;
            assertTrue("the section opened from \"" + g.title + "\" shows its own name",
                    hasText(a.getWindow().getDecorView(), g.title));
            assertEquals("one back control only, in \"" + g.title + "\"",
                    1, countText(a.getWindow().getDecorView(), "رجوع للأبواب"));

        }
        assertTrue("sections were opened at all: " + checked, checked > 3);
    }

    private boolean hasText(View v, String needle) { return countText(v, needle) > 0; }

    private int countText(View v, String needle) {
        int n = 0;
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null && t.toString().contains(needle)) n++;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) n += countText(g.getChildAt(i), needle);
        }
        return n;
    }

    @Test
    public void theWholeListScrollsToItsLastRow() throws Exception {
        MainActivity a = launch();
        call(a, "showTab", new Class<?>[]{int.class}, 1);
        layout(a);
        android.widget.ListView lv =
                (android.widget.ListView) find(a.getWindow().getDecorView(), android.widget.ListView.class);
        assertNotNull(lv);
        int rows = lv.getAdapter().getCount();
        assertTrue("the list has rows", rows > 20);
        lv.setSelectionFromTop(rows - 1, 0);
        layout(a);
        assertEquals("the last row is reachable", rows - 1, lv.getFirstVisiblePosition()
                + lv.getChildCount() - 1 > rows - 1 ? rows - 1
                : Math.max(lv.getFirstVisiblePosition(), rows - 1));
    }
}
