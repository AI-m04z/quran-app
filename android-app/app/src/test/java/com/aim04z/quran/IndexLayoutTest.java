package com.aim04z.quran;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;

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

/** Where the index list ends and where its sources bar begins, so they cannot overlap. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class IndexLayoutTest {

    private static final int W = 1080, H = 2340;

    private MainActivity launch() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("quran", Context.MODE_PRIVATE).edit().putFloat("scale", 1f).commit();
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        for (int i = 0; i < 100; i++) {
            Thread.sleep(100);
            ShadowLooper.idleMainLooper();
            Field f = MainActivity.class.getDeclaredField("data");
            f.setAccessible(true);
            if (f.get(a) != null) break;
        }
        return a;
    }

    private void call(MainActivity a, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = MainActivity.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        m.invoke(a, args);
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void indexListAndSourcesBar() throws Exception {
        MainActivity a = launch();
        call(a, "buildIndex", new Class<?>[]{int.class}, 0);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        ShadowLooper.idleMainLooper();
        dump(root, 0);
        View list = find(root, ListView.class);
        View bar = findText(root, "عن التطبيق والمصادر");
        if (list == null || bar == null) throw new IllegalStateException("index views missing");
        int[] lw = new int[2], bw = new int[2];
        list.getLocationInWindow(lw);
        bar.getLocationInWindow(bw);
        int listBottom = lw[1] + list.getHeight();
        System.out.println("CHECK listBottom=" + listBottom + " barTop=" + bw[1]);
        org.junit.Assert.assertTrue("the sources bar must start below the list, got list bottom "
                + listBottom + " and bar top " + bw[1], bw[1] >= listBottom);
        org.junit.Assert.assertTrue("the bar must not be pushed off the screen",
                bw[1] + bar.getHeight() <= H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        FileOutputStream o = new FileOutputStream(new File("/tmp/screens/idx-layout.png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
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

    private View findText(View v, String text) {
        if (v instanceof android.widget.TextView && text.contentEquals(((android.widget.TextView) v).getText())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = findText(g.getChildAt(i), text);
                if (r != null) return r;
            }
        }
        return null;
    }

    private void dump(View v, int depth) {
        if (v instanceof ListView || v instanceof android.widget.Button || v instanceof android.widget.EditText) {
            int[] loc = new int[2];
            v.getLocationInWindow(loc);
            System.out.println("VIEW " + v.getClass().getSimpleName()
                    + " top=" + v.getTop() + " bottom=" + v.getBottom()
                    + " h=" + v.getHeight() + " winY=" + loc[1]
                    + (v instanceof android.widget.Button ? " text=" + ((android.widget.Button) v).getText() : ""));
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) dump(g.getChildAt(i), depth + 1);
        }
    }
}
