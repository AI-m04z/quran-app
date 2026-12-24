package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;

/**
 * The occasions refresh themselves from the published calendar file. What matters is that a reply
 * which is not that file can never replace the dates on the phone: a captive portal, an error page
 * or a truncated download is thrown away and the bundled dates stay.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class CalendarSyncTest {

    private static final String GOOD =
            "{\"occurrences\":[{\"name_ar\":\"غرة رجب\",\"gregorian_expected\":\"2026-12-10\","
            + "\"label\":\"confirmed\"}]}";

    private Context app() { return RuntimeEnvironment.getApplication(); }

    @Test
    public void theRealFileIsAccepted() {
        assertTrue(CalendarSync.usable(GOOD));
    }

    @Test
    public void anythingElseIsRefused() {
        assertFalse("empty", CalendarSync.usable(""));
        assertFalse("null", CalendarSync.usable(null));
        assertFalse("an html page", CalendarSync.usable("<!doctype html><html>login</html>"));
        assertFalse("json without occurrences", CalendarSync.usable("{\"a\":1}"));
        assertFalse("an empty occurrence list", CalendarSync.usable("{\"occurrences\":[]}"));
        assertFalse("an occurrence with no date",
                CalendarSync.usable("{\"occurrences\":[{\"name_ar\":\"x\"}]}"));
        assertFalse("an occurrence with no name",
                CalendarSync.usable("{\"occurrences\":[{\"gregorian_expected\":\"2026-12-10\"}]}"));
        assertFalse("a date that is not a date",
                CalendarSync.usable("{\"occurrences\":[{\"name_ar\":\"x\",\"gregorian_expected\":\"10\"}]}"));
    }

    @Test
    public void theFetchedCopyIsKeptAndOnlyReportedWhenItChanged() {
        Context c = app();
        assertNull("nothing saved yet", CalendarSync.saved(c));
        assertTrue("the first copy is a change", CalendarSync.save(c, GOOD));
        assertEquals("and it is what is on the phone", GOOD.trim(), CalendarSync.saved(c).trim());
        assertFalse("the same copy again is not a change", CalendarSync.save(c, GOOD));
        assertTrue("a different copy is", CalendarSync.save(c, GOOD.replace("2026-12-10", "2026-12-11")));
        assertTrue("and it is the one now stored",
                CalendarSync.saved(c).contains("2026-12-11"));
        File f = new File(c.getFilesDir(), CalendarSync.FILE);
        assertTrue("it lives in the app's own files directory", f.isFile());
    }

    @Test
    public void theScreenUsesTheFetchedCopyWhenThereIsOne() throws Exception {
        Context c = app();
        Data bundled = Data.load(c);
        int bundledCount = bundled.occurrences.size();
        assertTrue("the bundled file has occasions", bundledCount > 0);
        assertFalse("and it is not marked as fetched", bundled.calendarLive);

        // one occasion only, so a loaded list of one can only come from the fetched copy
        CalendarSync.save(c, GOOD);
        Data live = Data.load(c);
        assertEquals("the fetched copy is used", 1, live.occurrences.size());
        assertEquals("with its own date", "2026-12-10", live.occurrences.get(0).date);
        assertTrue("and it is marked as fetched", live.calendarLive);

        // a broken copy falls back to the bundled file instead of emptying the screen
        CalendarSync.save(c, "<html>nope</html>");
        Data back = Data.load(c);
        assertEquals("the bundled occasions are back", bundledCount, back.occurrences.size());
        assertFalse(back.calendarLive);
    }
}
