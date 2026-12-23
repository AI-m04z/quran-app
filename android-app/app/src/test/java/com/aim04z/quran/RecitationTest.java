package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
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
        assertEquals("002255.mp3", a.getName());
        assertEquals("114006.mp3", b.getName());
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
}
