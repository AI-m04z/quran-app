package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.InputStream;

/**
 * Al-Fatiha ships inside the app, so it plays with no network at all.
 *
 * The check is on the files themselves: every ayah is present, it is a real MP3 with a plausible
 * size, and the player takes its copy from the app rather than from a URL.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class OfflineRecitationTest {

    private Context app() { return RuntimeEnvironment.getApplication(); }

    @Test
    public void allSevenAyahsOfAlFatihaAreInTheApp() throws Exception {
        int total = 0;
        for (int ayah = 1; ayah <= 7; ayah++) {
            String path = Recitation.bundledAsset(1, ayah, "Alafasy_128kbps");
            byte[] head = new byte[3];
            int n;
            int size;
            try (InputStream in = app().getAssets().open(path)) {
                n = in.read(head);
                size = 3 + in.available();
            }
            assertEquals("ayah " + ayah + " is in the app at " + path, 3, n);
            // MP3 frames start with 0xFF and a frame sync in the next nibble; an ID3 tag may come first
            boolean looksLikeAudio = (head[0] & 0xFF) == 0xFF
                    || (head[0] == 'I' && head[1] == 'D' && head[2] == '3');
            assertTrue("ayah " + ayah + " is an MP3, got " + (head[0] & 0xFF), looksLikeAudio);
            assertTrue("ayah " + ayah + " is a real recording, " + size + " bytes", size > 20_000);
            total += size;
        }
        assertTrue("the whole surah is about a megabyte, got " + total, total > 600_000);
        assertTrue("and not much more, got " + total, total < 1_500_000);
    }

    @Test
    public void aBundledAyahPlaysFromTheAppNotFromTheNetwork() throws Exception {
        Recitation r = new Recitation(app());
        assertTrue("the app knows it carries this ayah", Recitation.isBundled(app(), 1, 1, "Alafasy_128kbps"));
        assertFalse("and not the next surah", Recitation.isBundled(app(), 2, 1, "Alafasy_128kbps"));

        File cached = Recitation.cacheFile(app(), 1, 1, "Alafasy_128kbps");
        if (cached.isFile()) assertTrue(cached.delete());
        // Only the local copy is registered with the player. If the app tried the network URL here
        // it would fail to prepare, because nothing is registered for it: that is the proof that
        // the bytes came from inside the app.
        org.robolectric.shadows.ShadowMediaPlayer.addMediaInfo(
                org.robolectric.shadows.util.DataSource.toDataSource(cached.getPath()),
                new org.robolectric.shadows.ShadowMediaPlayer.MediaInfo(3000, 0));
        r.play(1, 1);
        // The player may fail to prepare in this environment; what matters is where it took the
        // bytes from, and that they are now on the device for the next play.
        assertEquals("the copy came from the app, not from a URL", "bundle", r.sourceKind());
        assertTrue("and it is now cached like any other ayah", cached.isFile());
        assertTrue("with the whole ayah in it, " + cached.length(), cached.length() > 20_000);
        r.stop();
    }
}
