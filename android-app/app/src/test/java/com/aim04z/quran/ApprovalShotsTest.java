package com.aim04z.quran;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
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

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Screenshots of the real activity, for approval before anything leaves this machine. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class ApprovalShotsTest {

    private static final String OUT = "/tmp/screens/";
    private static final int W = 1080, H = 2340;

    private MainActivity launch(float scale) throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("quran", Context.MODE_PRIVATE).edit().putFloat("scale", scale).commit();
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        for (int i = 0; i < 100; i++) {
            Thread.sleep(100);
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

    private void shot(MainActivity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        ShadowLooper.idleMainLooper();
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(OUT + name + ".png");
        FileOutputStream o = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("WROTE " + f.getAbsolutePath());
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
    public void everyScreenForApproval() throws Exception {
        MainActivity a = launch(1f);
        shot(a, "A1-first-screen-mushaf");

        call(a, "showTab", new Class<?>[]{int.class}, 1);
        shot(a, "A2-adhkar-sections");

        // the first section, with the "why" line on every card
        ListView lv = (ListView) find(a.getWindow().getDecorView(), ListView.class);
        lv.performItemClick(lv.getChildAt(1), 1, lv.getAdapter().getItemId(1));
        ShadowLooper.idleMainLooper();
        shot(a, "A3-adhkar-section");

        call(a, "showTab", new Class<?>[]{int.class}, 2);
        shot(a, "A4-prayer");

        call(a, "showTab", new Class<?>[]{int.class}, 3);
        shot(a, "A5-occasions");

        call(a, "showTab", new Class<?>[]{int.class}, 0);
        Field im = MainActivity.class.getDeclaredField("imageMode");
        im.setAccessible(true);
        im.setBoolean(a, false);
        call(a, "showPage", new Class<?>[]{int.class}, 1);
        shot(a, "A6-text-mushaf");

        im.setBoolean(a, true);
        call(a, "showPage", new Class<?>[]{int.class}, 1);
        call(a, "showAyahMenu", new Class<?>[]{int.class, int.class, float.class, float.class},
                1, 5, 300f, 700f);
        shot(a, "A7-ayah-menu");
    }

    @Test
    public void theRecitationBarWhileReading() throws Exception {
        MainActivity a = launch(1f);
        Data data = (Data) field(a, "data");
        Data.Surah s = data.surahs.get(1);
        Data.Ayah ay = s.ayahs.get(19);
        org.robolectric.shadows.ShadowMediaPlayer.addMediaInfo(
                org.robolectric.shadows.util.DataSource.toDataSource(Data.audioUrl(s.number, ay.number)),
                new org.robolectric.shadows.ShadowMediaPlayer.MediaInfo(2000, 0));
        call(a, "play", new Class<?>[]{Data.Surah.class, Data.Ayah.class}, s, ay);
        shot(a, "A10-player-bar");
    }

    @Test
    public void aPageWithoutAPlateAndTheSettingsScreen() throws Exception {
        MainActivity a = launch(1f);
        call(a, "showPage", new Class<?>[]{int.class}, 345);
        shot(a, "A11-missing-plate-text");
        call(a, "buildAbout", new Class<?>[0]);
        shot(a, "A12-settings");
    }

    @Test
    public void theSmallestReadingSizeIsStillLegible() throws Exception {
        MainActivity a = launch(0.85f);
        shot(a, "A8-smallest-size-mushaf");
        call(a, "showTab", new Class<?>[]{int.class}, 2);
        shot(a, "A9-smallest-size-prayer");
    }
}
