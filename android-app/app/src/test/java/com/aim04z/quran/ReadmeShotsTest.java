package com.aim04z.quran;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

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

/**
 * The four screenshots the README shows, drawn from the app's own screens: the reading screen, the
 * adhkar, the prayer times and the settings. Same drawing path the app uses on a phone, rendered at
 * a phone's size, so what a stranger sees in the README is what he gets.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class ReadmeShotsTest {

    private static final String OUT = "/tmp/screens-readme/";
    private static final int W = 1080, H = 2340;

    private MainActivity launch() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("quran", Context.MODE_PRIVATE).edit()
                .putFloat("scale", 1f).putBoolean("fillHeight", false).putInt("page", 10).commit();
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

    private void shot(MainActivity a, String name) throws Exception {
        new File(OUT).mkdirs();
        View root = a.getWindow().getDecorView();
        layout(a);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        root.draw(c);
        try (FileOutputStream out = new FileOutputStream(OUT + name + ".png")) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test
    public void theFourScreens() throws Exception {
        MainActivity a = launch();

        // 1 the reading screen: the Madinah plate, as it opens
        call(a, "showPage", new Class<?>[]{int.class}, 10);
        shot(a, "01-reading");

        // 2 the adhkar
        call(a, "showTab", new Class<?>[]{int.class}, 1);
        shot(a, "02-adhkar");

        // 3 the prayer times
        call(a, "showTab", new Class<?>[]{int.class}, 2);
        shot(a, "03-prayer");

        // 4 the settings: reciter, sounds, size
        call(a, "showTab", new Class<?>[]{int.class}, 0);
        call(a, "buildAbout", new Class<?>[0]);
        shot(a, "04-settings");
    }
}
