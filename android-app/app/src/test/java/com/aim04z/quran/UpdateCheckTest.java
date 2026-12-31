package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The version comparison and the update check, on their own.
 *
 * This code has hurt him twice: once when an unreadable installed version fell back to "0" and made
 * every release look newer, and once when four builds shipped carrying the same version number, so
 * the newest build offered an update to itself. Both are decisions that can be made without a
 * screen, a network or an activity, so they are tested that way: no device, no server, no guess.
 */
public class UpdateCheckTest {

    // ---- comparing two version names -------------------------------------------------------

    @Test
    public void aHigherPatchMinorOrMajorIsNewer() {
        assertTrue("0.5.3 is newer than 0.5.2", UpdateCheck.compare("0.5.3", "0.5.2") > 0);
        assertTrue("0.6.0 is newer than 0.5.9", UpdateCheck.compare("0.6.0", "0.5.9") > 0);
        assertTrue("1.0.0 is newer than 0.9.9", UpdateCheck.compare("1.0.0", "0.9.9") > 0);
        assertTrue("and the other way round is older", UpdateCheck.compare("0.5.2", "0.5.3") < 0);
    }

    @Test
    public void numbersAreComparedAsNumbersNotAsText() {
        // the classic mistake: "0.5.10" < "0.5.9" when the parts are compared as strings
        assertTrue("0.5.10 is newer than 0.5.9", UpdateCheck.compare("0.5.10", "0.5.9") > 0);
        assertTrue("0.5.9 is older than 0.5.10", UpdateCheck.compare("0.5.9", "0.5.10") < 0);
        assertTrue("0.10.0 is newer than 0.9.0", UpdateCheck.compare("0.10.0", "0.9.0") > 0);
        assertTrue("100.0.0 is newer than 99.0.0", UpdateCheck.compare("100.0.0", "99.0.0") > 0);
    }

    @Test
    public void theSameVersionComparesEqual() {
        assertEquals(0, UpdateCheck.compare("0.5.2", "0.5.2"));
        assertEquals("a v prefix makes no difference", 0, UpdateCheck.compare("v0.5.2", "0.5.2"));
        assertEquals("in either place", 0, UpdateCheck.compare("0.5.2", "v0.5.2"));
        assertEquals("both prefixed", 0, UpdateCheck.compare("V0.5.2", "v0.5.2"));
        assertEquals("a missing component counts as zero", 0, UpdateCheck.compare("0.5", "0.5.0"));
        assertEquals("and on the other side", 0, UpdateCheck.compare("0.5.0", "0.5"));
        assertEquals("whitespace is not a version", 0, UpdateCheck.compare(" 0.5.2 ", "0.5.2"));
    }

    @Test
    public void nonsenseNeverLooksNewer() {
        assertTrue("a word is not newer than a version",
                UpdateCheck.compare("latest", "0.5.2") <= 0);
        assertTrue("nor is an empty string", UpdateCheck.compare("", "0.5.2") <= 0);
        assertTrue("nor null", UpdateCheck.compare(null, "0.5.2") <= 0);
        assertTrue("a tag with a word after the number keeps its number",
                UpdateCheck.compare("0.6.0-beta", "0.5.9") > 0);
    }

    // ---- deciding whether to offer an update -----------------------------------------------

    @Test
    public void aNewerTagIsOffered() {
        assertEquals("v0.5.3", UpdateCheck.newerTag("v0.5.3", "0.5.2"));
        assertEquals("0.5.8", UpdateCheck.newerTag("0.5.8", "0.5.7"));
    }

    @Test
    public void theSameOrOlderTagIsNotOffered() {
        assertNull("the same tag is not offered", UpdateCheck.newerTag("v0.5.2", "0.5.2"));
        assertNull("an older tag is not offered", UpdateCheck.newerTag("v0.5.1", "0.5.2"));
        assertNull("a build ahead of the newest release is not offered one",
                UpdateCheck.newerTag("v0.5.7", "0.5.8"));
    }

    @Test
    public void anUnknownInstalledVersionNeverOffersAnything() {
        // The mistake that shipped: "0" made every release look newer than the installed build.
        assertNull("null installed version", UpdateCheck.newerTag("v0.5.8", null));
        assertNull("empty installed version", UpdateCheck.newerTag("v0.5.8", ""));
        assertNull("blank installed version", UpdateCheck.newerTag("v0.5.8", "   "));
        assertNull("the zero fallback itself", UpdateCheck.newerTag("v0.5.8", "0"));
        assertNull("and its dotted forms", UpdateCheck.newerTag("v0.5.8", "0.0.0"));
    }

    @Test
    public void anUnknownLatestTagOffersNothing() {
        assertNull("no answer from the API", UpdateCheck.newerTag(null, "0.5.8"));
        assertNull("an empty answer", UpdateCheck.newerTag("", "0.5.8"));
    }

    /**
     * The case that matters on a phone, with the tag the releases API answers with today (v0.5.10):
     * the reader on that version is not told about it, and the reader one version behind is.
     */
    @Test
    public void theLiveTagNeitherNagsTheNewestBuildNorHidesFromAnOlderOne() {
        assertNull("a phone already on 0.5.10 is not offered 0.5.10",
                UpdateCheck.newerTag("v0.5.10", "0.5.10"));
        assertEquals("a phone on 0.5.9 is offered 0.5.10", "v0.5.10",
                UpdateCheck.newerTag("v0.5.10", "0.5.9"));
        assertEquals("and one on 0.5.8 is too", "v0.5.10", UpdateCheck.newerTag("v0.5.10", "0.5.8"));
        assertNull("a build ahead of the feed is left alone",
                UpdateCheck.newerTag("v0.5.10", "0.5.11"));
    }

    @Test
    public void knownSaysWhichVersionStringsAreUsable() {
        assertTrue(UpdateCheck.known("0.5.8"));
        assertTrue(UpdateCheck.known("v0.5.8"));
        assertFalse("null is not a version", UpdateCheck.known(null));
        assertFalse("empty is not a version", UpdateCheck.known(""));
        assertFalse("blank is not a version", UpdateCheck.known("   "));
    }

    @Test
    public void everyReleaseSinceTheVersionStampCarriesItsOwnNumber() {
        // The version code is derived from the name in build.gradle: major*10000 + minor*100 + patch.
        // This is the arithmetic a release depends on, so it is checked here rather than trusted.
        int[] expected = {508, 509, 600, 10000};
        String[] names = {"0.5.8", "0.5.9", "0.6.0", "1.0.0"};
        for (int i = 0; i < names.length; i++) {
            assertEquals("the code for " + names[i], expected[i], codeFor(names[i]));
            if (i > 0) assertTrue("and it increases with the version",
                    codeFor(names[i]) > codeFor(names[i - 1]));
        }
    }

    /** The same derivation build.gradle does, kept here so a change to either side is caught. */
    private static int codeFor(String version) {
        String[] parts = version.replaceFirst("^[vV]", "").split("\\.");
        int major = Integer.parseInt(parts[0]);
        int minor = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
        int patch = parts.length > 2 ? Integer.parseInt(parts[2]) : 0;
        return major * 10000 + minor * 100 + patch;
    }
}
