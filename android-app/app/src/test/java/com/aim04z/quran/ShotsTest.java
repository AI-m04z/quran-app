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
import java.util.List;

/** Screenshots of the 0.5.3 build, one file per screen the reader asked to see. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class ShotsTest {

    private static final String OUT = "/tmp/screens/";
    private static final int W = 1080, H = 2340;

    private MainActivity launch() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("quran", Context.MODE_PRIVATE).edit().putFloat("scale", 1f).commit();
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

    private void setField(MainActivity a, String name, Object v) throws Exception {
        Field f = MainActivity.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(a, v);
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
        layout(a);
        View root = a.getWindow().getDecorView();
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        write(bmp, name);
    }

    private void write(Bitmap bmp, String name) throws Exception {
        new File(OUT).mkdirs();
        File f = new File(OUT + name + ".png");
        try (FileOutputStream o = new FileOutputStream(f)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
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

    @SuppressWarnings("unchecked")
    private List<Data.AdhkarGroup> groups(MainActivity a) throws Exception {
        return (List<Data.AdhkarGroup>) ((Data) field(a, "data")).adhkarGroups;
    }

    private Data.AdhkarGroup groupWithHeading(MainActivity a, String heading) throws Exception {
        for (Data.AdhkarGroup g : groups(a)) if (heading.equals(g.heading)) return g;
        return null;
    }

    /** The row index of the first section under a heading, from the list's own construction. */
    private int rowUnderHeading(MainActivity a, String heading) throws Exception {
        List<Data.AdhkarGroup> all = groups(a);
        int row = 0;
        boolean after = false;
        for (int i = 0; i < all.size(); i++) {
            Data.AdhkarGroup g = all.get(i);
            if (g.heading != null) {
                after = heading.equals(g.heading);
                row++;
            }
            if (after) return row;
            row++;
        }
        return -1;
    }

    @Test
    public void theScreensHeAskedToSee() throws Exception {
        MainActivity a = launch();

        // 1 the adhkar list at its top: the heading, then the morning list and the evening list
        call(a, "showTab", new Class<?>[]{int.class}, 1);
        shot(a, "01-adhkar-list-top");

        // 2 the evening section opened the way a reader opens it: by tapping its row
        ListView list = (ListView) find(a.getWindow().getDecorView(), ListView.class);
        list.performItemClick(list.getChildAt(2), 2, list.getAdapter().getItemId(2));
        ShadowLooper.idleMainLooper();
        shot(a, "02-adhkar-evening-top");

        // 3 the morning section opened: first card carries the timing line
        call(a, "buildAdhkar", new Class<?>[0]);
        list = (ListView) find(a.getWindow().getDecorView(), ListView.class);
        list.performItemClick(list.getChildAt(1), 1, list.getAdapter().getItemId(1));
        ShadowLooper.idleMainLooper();
        shot(a, "03-adhkar-morning-card");

        // 4 a card from الدعاء للنفس
        Data.AdhkarGroup self = groupWithHeading(a, "الدعاء للنفس");
        if (self != null) {
            call(a, "buildAdhkar", new Class<?>[0]);
            list = (ListView) find(a.getWindow().getDecorView(), ListView.class);
            int row = rowUnderHeading(a, "الدعاء للنفس");
            list.performItemClick(null, row, list.getAdapter().getItemId(row));
            ShadowLooper.idleMainLooper();
            shot(a, "04-adhkar-self-card");
        }

        // 5 التحصين
        Data.AdhkarGroup tahsin = groupWithHeading(a, "التحصين");
        if (tahsin != null) {
            call(a, "buildAdhkar", new Class<?>[0]);
            list = (ListView) find(a.getWindow().getDecorView(), ListView.class);
            int row = rowUnderHeading(a, "التحصين");
            list.performItemClick(null, row, list.getAdapter().getItemId(row));
            ShadowLooper.idleMainLooper();
            shot(a, "05-adhkar-tahsin");
        }

        // 6 the occasions screen
        call(a, "showTab", new Class<?>[]{int.class}, 3);
        shot(a, "06-occasions");

        // 7 the sounds list, drawn on its own so the chips are readable
        Method m = MainActivity.class.getDeclaredMethod("adhanCard");
        m.setAccessible(true);
        View card = (View) m.invoke(a);
        card.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.AT_MOST));
        card.layout(0, 0, W, card.getMeasuredHeight());
        Bitmap bmp = Bitmap.createBitmap(W, Math.max(1, card.getMeasuredHeight()),
                Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(0xFFF6F1E7);
        card.draw(c);
        write(bmp, "07-sounds-two-adhans-one-iqama");
    }
}
