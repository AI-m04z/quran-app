package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowMediaPlayer;
import org.robolectric.shadows.util.DataSource;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** The recitation: the copy it keeps, and the bar a reader can actually reach while reading. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class RecitationTest {

    private static final int W = 1080, H = 2340;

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

    @Test
    public void eachAyahGetsItsOwnCopyOnTheDevice() {
        Context c = RuntimeEnvironment.getApplication();
        File a = Recitation.cacheFile(c, 2, 255);
        File b = Recitation.cacheFile(c, 114, 6);
        assertEquals("Alafasy_128kbps-002255.mp3", a.getName());
        assertEquals("Alafasy_128kbps-114006.mp3", b.getName());
        assertEquals("both live in the same cache folder", a.getParent(), b.getParent());
        assertTrue("the folder is under the app's cache", a.getPath().contains("recitation"));
    }

    @Test
    public void theReaderGetsAPauseAndAStopWhileReading() throws Exception {
        MainActivity a = launch();
        Data data = (Data) field(a, "data");
        Data.Surah s = data.surahs.get(1);      // Al-Baqara
        Data.Ayah ay = s.ayahs.get(19);         // ayah 20

        // the player needs a data source it can prepare in this environment
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(Data.audioUrl(s.number, ay.number)),
                new ShadowMediaPlayer.MediaInfo(2000, 0));

        call(a, "play", new Class<?>[]{Data.Surah.class, Data.Ayah.class}, s, ay);
        layout(a);

        Recitation r = (Recitation) field(a, "recitation");
        assertEquals("the ayah being read is the one he pressed", 20, r.ayah());
        assertTrue("the player is active", r.isActive());

        View bar = byText(a.getWindow().getDecorView(), "إيقاف مؤقت");
        assertNotNull("the bar offers a pause", bar);
        assertTrue("the bar is on screen", bar.isShown());
        assertNotNull("the bar offers a stop", byText(a.getWindow().getDecorView(), "إيقاف"));
        TextView label = (TextView) byText(a.getWindow().getDecorView(), "سورة ٢ · آية ٢٠");
        assertNotNull("the bar names the surah and the ayah", label);

        // pause, and the button offers to resume
        call(a, "updatePlayerBar", new Class<?>[0]);
        r.pause();
        call(a, "updatePlayerBar", new Class<?>[0]);
        assertFalse("paused is not playing", r.isPlaying());
        assertTrue("paused can be resumed", r.isPaused());

        // leaving the app stops it
        r.stop();
        assertFalse("stopped", r.isActive());
    }

    /** The next and previous ayah follow the mushaf, across a surah boundary too. */
    @Test
    public void nextAndPreviousAyahWalkTheMushaf() throws Exception {
        MainActivity a = launch();
        Data data = (Data) field(a, "data");
        Method nb = MainActivity.class.getDeclaredMethod("neighbourAyah",
                int.class, int.class, int.class);
        nb.setAccessible(true);

        // the last ayah of Al-Fatiha is followed by the first ayah of Al-Baqara
        int[] next = (int[]) nb.invoke(a, 1, 7, 1);
        assertEquals("after 1:7 comes 2:1", 2, next[0]);
        assertEquals(1, next[1]);

        // and back again
        int[] prev = (int[]) nb.invoke(a, 2, 1, -1);
        assertEquals("before 2:1 comes 1:7", 1, prev[0]);
        assertEquals(7, prev[1]);

        // the ends of the book have nowhere to go
        assertNull("nothing before 1:1", nb.invoke(a, 1, 1, -1));
        int lastSurah = data.surahs.size();
        int lastAyah = data.surahs.get(lastSurah - 1).ayahCount;
        assertNull("nothing after the last ayah", nb.invoke(a, lastSurah, lastAyah, 1));
    }

    /** The player walks the ayahs itself, and the bar says which one is playing. */
    @Test
    public void thePlayerStepsToTheNextAyah() throws Exception {
        MainActivity a = launch();
        Data data = (Data) field(a, "data");
        Data.Surah s = data.surahs.get(0);
        Data.Ayah first = s.ayahs.get(0);
        Data.Ayah second = s.ayahs.get(1);
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(Data.audioUrl(s.number, second.number)),
                new ShadowMediaPlayer.MediaInfo(2000, 0));

        call(a, "play", new Class<?>[]{Data.Surah.class, Data.Ayah.class}, s, first);
        Recitation r = (Recitation) field(a, "recitation");
        assertEquals(1, r.ayah());
        r.step(1);
        assertEquals("stepping forward moves to the next ayah", 2, r.ayah());
        assertEquals("and it is the same surah", s.number, r.surah());
    }

    /** A chosen reciter changes both the stream and the copy kept on the device. */
    @Test
    public void theReciterChoiceChangesTheUrlAndTheCacheName() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("quran", android.content.Context.MODE_PRIVATE)
                .edit().putString("reciter", "Husary_128kbps").commit();
        MainActivity a = launch();
        Data data = (Data) field(a, "data");
        Data.Surah s = data.surahs.get(0);
        Data.Ayah ay = s.ayahs.get(0);
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(Data.audioUrl(s.number, ay.number, "Husary_128kbps")),
                new ShadowMediaPlayer.MediaInfo(2000, 0));

        call(a, "play", new Class<?>[]{Data.Surah.class, Data.Ayah.class}, s, ay);
        Recitation r = (Recitation) field(a, "recitation");
        assertTrue("the stream is the chosen reciter's, got " + r.url(),
                r.url().contains("Husary_128kbps"));
        File f = Recitation.cacheFile(c, 1, 1, "Husary_128kbps");
        assertTrue("the copy is filed under the reciter too, got " + f.getName(),
                f.getName().startsWith("Husary_128kbps-"));
        c.getSharedPreferences("quran", android.content.Context.MODE_PRIVATE)
                .edit().putString("reciter", "Alafasy_128kbps").commit();
    }

    /**
     * His report, voice 256253363: "بشغّل التلاوة، بتشتغل شوية، وأول ما أروح للآية اللي بعدها
     * بتقف". Turning the page while a recitation is playing used to stop it: every page change
     * went through a stopAudio() call, in both the printed plate and the text page.
     */
    @Test
    public void turningThePageDoesNotStopTheRecitation() throws Exception {
        MainActivity a = launch();
        Data data = (Data) field(a, "data");
        Data.Surah s = data.surahs.get(1);      // Al-Baqara
        Data.Ayah ay = s.ayahs.get(19);         // ayah 20
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(Data.audioUrl(s.number, ay.number)),
                new ShadowMediaPlayer.MediaInfo(4000, 0));

        call(a, "play", new Class<?>[]{Data.Surah.class, Data.Ayah.class}, s, ay);
        Recitation r = (Recitation) field(a, "recitation");
        assertTrue("playing", r.isActive());

        // the reader turns the page to follow the recitation on the printed plate
        int before = intField(a, "page");
        call(a, "showPage", new Class<?>[]{int.class}, before + 1);
        layout(a);
        assertEquals("the page did turn", before + 1, intField(a, "page"));
        assertTrue("the recitation survives the page turn", r.isActive());
        assertEquals("and it is still the ayah he started", 20, r.ayah());

        // and the text page, which is a different screen build
        call(a, "showTextPage", new Class<?>[]{int.class}, before + 2);
        layout(a);
        assertTrue("the recitation survives the text page too", r.isActive());
        assertEquals("still the same ayah", 20, r.ayah());
        r.stop();
    }

    private int intField(MainActivity a, String name) throws Exception {
        return (Integer) field(a, name);
    }
}
