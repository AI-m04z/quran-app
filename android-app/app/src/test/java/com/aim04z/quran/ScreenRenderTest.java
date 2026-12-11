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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Renders the real screens on the JVM: the actual Activity, the actual views, the actual data. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class ScreenRenderTest {

    private static final String OUT = "/tmp/screens/";
    private static final int W = 1080;
    private static final int H = 2340;

    private MainActivity launch(float scale) throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("quran", Context.MODE_PRIVATE).edit().putFloat("scale", scale).commit();
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        for (int i = 0; i < 100; i++) {
            Thread.sleep(100);
            ShadowLooper.idleMainLooper();
            if (data(a) != null) break;
        }
        ShadowLooper.idleMainLooper();
        if (data(a) == null) throw new IllegalStateException("data never loaded");
        return a;
    }

    private Data data(MainActivity a) throws Exception {
        Field f = MainActivity.class.getDeclaredField("data");
        f.setAccessible(true);
        return (Data) f.get(a);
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
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        root.draw(c);
        File f = new File(OUT + name + ".png");
        FileOutputStream o = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("WROTE " + f.getAbsolutePath() + " bytes=" + f.length());
    }

    /** Draws the whole screen at an arbitrary pixel size, so a wide screen can be rendered too. */
    private void shotAt(MainActivity a, String name, int w, int h) throws Exception {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        ShadowLooper.idleMainLooper();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        root.draw(c);
        File f = new File(OUT + name + ".png");
        FileOutputStream o = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("WROTE " + f.getAbsolutePath() + " bytes=" + f.length());
    }

    private android.widget.ScrollView findScroll(View v) {
        if (v instanceof android.widget.ScrollView) return (android.widget.ScrollView) v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                android.widget.ScrollView r = findScroll(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    private PageView findPage(View v) {
        if (v instanceof PageView) return (PageView) v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                PageView r = findPage(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    private List<Data.Dhikr> firstChapter(MainActivity a) throws Exception {
        Map<Integer, List<Data.Dhikr>> byChapter = new LinkedHashMap<>();
        for (Data.Dhikr k : data(a).adhkar) {
            List<Data.Dhikr> l = byChapter.get(k.chapter);
            if (l == null) { l = new ArrayList<>(); byChapter.put(k.chapter, l); }
            l.add(k);
        }
        return byChapter.values().iterator().next();
    }

    @Test
    public void renderScreens() throws Exception {
        MainActivity a = launch(1.0f);
        call(a, "showPage", new Class<?>[]{int.class}, 1);
        shot(a, "1-page-1");
        call(a, "showPage", new Class<?>[]{int.class}, 2);
        shot(a, "2-page-2");
        call(a, "showPage", new Class<?>[]{int.class}, 4);
        shot(a, "4-page-4");
        call(a, "showPage", new Class<?>[]{int.class}, 293);
        shot(a, "3-page-293");
        call(a, "showChapter", new Class<?>[]{List.class}, firstChapter(a));
        shot(a, "4-adhkar");
        call(a, "showTab", new Class<?>[]{int.class}, 2);
        shot(a, "5-prayer");
        call(a, "showTab", new Class<?>[]{int.class}, 3);
        shot(a, "6-days");
        call(a, "buildIndex", new Class<?>[]{});
        shot(a, "7-index");
        call(a, "buildIndex", new Class<?>[]{int.class}, 1);
        shot(a, "7b-index-juz");
        call(a, "buildIndex", new Class<?>[]{int.class}, 2);
        shot(a, "7c-index-pages");

        // printed page mode: normal and immersive
        // tafsir panel: the pack is put where the app keeps it, then the panel is opened
        MainActivity taf = launch(1.0f);
        java.io.File pack = new java.io.File(taf.getFilesDir(), "tafsir-pack.db");
        if (!pack.exists()) {
            java.io.File src = new java.io.File("/tmp/tafsir/pack.db");
            if (src.exists()) java.nio.file.Files.copy(src.toPath(), pack.toPath());
        }
        call(taf, "showPage", new Class<?>[]{int.class}, 2);
        call(taf, "showAyahPanel", new Class<?>[]{int.class, int.class, int.class}, 2, 3, 2);
        shot(taf, "13-tafsir-panel");
        call(taf, "buildAbout", new Class<?>[]{});
        shot(taf, "14-about");

        MainActivity txt186 = launch(1.0f);
        call(txt186, "showTextPage", new Class<?>[]{int.class}, 186);
        shot(txt186, "p186-textmode");

        MainActivity img = launch(1.0f);
        call(img, "showPage", new Class<?>[]{int.class}, 186);
        shot(img, "p186-text");
        call(img, "showPageImage", new Class<?>[]{int.class}, 186);
        shot(img, "p186-plate");
        call(img, "showPageImage", new Class<?>[]{int.class}, 3);
        shot(img, "10-image-2");
        call(img, "showPageImage", new Class<?>[]{int.class}, 21);
        shot(img, "p21");
        call(img, "showAyahMenu", new Class<?>[]{int.class, int.class, float.class, float.class},
                2, 140, 540f, 900f);
        shot(img, "p21-menu");
        call(img, "dismissAyahMenu", new Class<?>[]{});
        call(img, "showPageImage", new Class<?>[]{int.class}, 3);
        shot(img, "p03");
        call(img, "showAyahMenu", new Class<?>[]{int.class, int.class, float.class, float.class},
                2, 12, 700f, 1500f);
        shot(img, "p03-menu");
        call(img, "showPageImage", new Class<?>[]{int.class}, 22);
        shot(img, "p22");
        call(img, "showPageImage", new Class<?>[]{int.class}, 1);
        shot(img, "p01");
        call(img, "showPageImage", new Class<?>[]{int.class}, 2);
        shot(img, "p02");
        call(img, "setImmersive", new Class<?>[]{boolean.class}, true);
        shot(img, "11-image-2-immersive");

        Context app2 = RuntimeEnvironment.getApplication();
        app2.getSharedPreferences("quran", Context.MODE_PRIVATE).edit()
                .putString("placeName", "الإسكندرية")
                .putFloat("placeLat", 31.2001f).putFloat("placeLon", 29.9187f)
                .putInt("methodId", 5).commit();
        MainActivity alex = launch(1.0f);
        call(alex, "showTab", new Class<?>[]{int.class}, 2);
        shot(alex, "5b-prayer-alex");
        android.widget.ScrollView sv = findScroll(alex.getWindow().getDecorView());
        if (sv != null) {
            sv.scrollTo(0, 10000);
            shot(alex, "5c-prayer-alex-compass");
        }


        // a swipe in flight: the page follows the finger and the next page is already in place
        MainActivity sw = launch(1.0f);
        call(sw, "showPage", new Class<?>[]{int.class}, 3);
        PageView pv3 = findPage(sw.getWindow().getDecorView());
        if (pv3 != null) {
            pv3.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            pv3.layout(0, 0, W, H);
            long t = android.os.SystemClock.uptimeMillis();
            pv3.onTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, 200f, 1200f, 0));
            for (int i = 1; i <= 8; i++) {
                pv3.onTouchEvent(android.view.MotionEvent.obtain(t, t + i * 16,
                        android.view.MotionEvent.ACTION_MOVE, 200f + i * 45f, 1200f, 0));
            }
            shot(sw, "p03-swipe-in-flight");
            pv3.onTouchEvent(android.view.MotionEvent.obtain(t, t + 160,
                    android.view.MotionEvent.ACTION_UP, 560f, 1200f, 0));
            pv3.settleTurnNow();
            ShadowLooper.idleMainLooper();
            shot(sw, "p04-after-swipe");
        }


        // zoomed in by hand: still one page on the screen, at rest
        MainActivity zoom = launch(1.0f);
        call(zoom, "showPageImage", new Class<?>[]{int.class}, 4);
        PageView zv = findPage(zoom.getWindow().getDecorView());
        if (zv != null) {
            zv.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            zv.layout(0, 0, W, H);
            long t = android.os.SystemClock.uptimeMillis();
            android.view.MotionEvent.PointerProperties[] pp = new android.view.MotionEvent.PointerProperties[2];
            android.view.MotionEvent.PointerCoords[] pc = new android.view.MotionEvent.PointerCoords[2];
            for (int i = 0; i < 2; i++) {
                pp[i] = new android.view.MotionEvent.PointerProperties();
                pp[i].id = i;
                pp[i].toolType = android.view.MotionEvent.TOOL_TYPE_FINGER;
                pc[i] = new android.view.MotionEvent.PointerCoords();
                pc[i].pressure = 1f;
                pc[i].size = 1f;
            }
            zv.onTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, 500f, 900f, 0));
            pc[0].x = 500f; pc[0].y = 900f; pc[1].x = 560f; pc[1].y = 900f;
            zv.onTouchEvent(android.view.MotionEvent.obtain(t, t + 10,
                    android.view.MotionEvent.ACTION_POINTER_DOWN | (1 << android.view.MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                    2, pp, pc, 0, 0, 1f, 1f, 0, 0, 0, 0));
            float spread = 60f;
            for (int i = 0; i < 12; i++) {
                spread += 40f;
                pc[0].x = 530f - spread; pc[1].x = 530f + spread;
                zv.onTouchEvent(android.view.MotionEvent.obtain(t, t + 20 + i * 16,
                        android.view.MotionEvent.ACTION_MOVE, 2, pp, pc, 0, 0, 1f, 1f, 0, 0, 0, 0));
            }
            zv.onTouchEvent(android.view.MotionEvent.obtain(t, t + 220,
                    android.view.MotionEvent.ACTION_POINTER_UP | (1 << android.view.MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                    2, pp, pc, 0, 0, 1f, 1f, 0, 0, 0, 0));
            zv.onTouchEvent(android.view.MotionEvent.obtain(t, t + 230,
                    android.view.MotionEvent.ACTION_UP, 530f - spread, 900f, 0));
            System.out.println("ZOOM level=" + zv.zoomLevel() + " turning=" + zv.isTurning());
            shot(zoom, "zoom-page-4");
        }

        // the adhan settings, and the notification the adhan posts
        MainActivity ad = launch(1.0f);
        call(ad, "showTab", new Class<?>[]{int.class}, 2);
        android.widget.ScrollView adsv = findScroll(ad.getWindow().getDecorView());
        if (adsv != null) {
            View adRoot = ad.getWindow().getDecorView();
            adRoot.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            adRoot.layout(0, 0, W, H);
            ShadowLooper.idleMainLooper();
            adsv.scrollTo(0, 10000);
            shot(ad, "5d-prayer-adhan");
        }
        android.widget.RemoteViews rv = AdhanNotification.view(ad, 1);
        View nv = rv.apply(ad, null);
        nv.measure(View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.AT_MOST));
        nv.layout(0, 0, nv.getMeasuredWidth(), nv.getMeasuredHeight());
        Bitmap nb = Bitmap.createBitmap(nv.getMeasuredWidth(), nv.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas nc = new Canvas(nb);
        nc.drawColor(0xFFEFF1F3);
        nv.draw(nc);
        FileOutputStream no = new FileOutputStream(new File(OUT + "15-notification.png"));
        nb.compress(Bitmap.CompressFormat.PNG, 100, no);
        no.close();

        // night: the plate stays exactly as printed, the chrome and the surface go dark
        Context nightApp = RuntimeEnvironment.getApplication();
        nightApp.getSharedPreferences("quran", Context.MODE_PRIVATE).edit()
                .putString("theme", "night").commit();
        MainActivity nt = launch(1.0f);
        call(nt, "showPageImage", new Class<?>[]{int.class}, 4);
        shot(nt, "night-page-4");
        call(nt, "buildIndex", new Class<?>[]{int.class}, 0);
        shot(nt, "night-index");
        call(nt, "buildAbout", new Class<?>[]{});
        shot(nt, "night-about");
        MainActivity nt2 = launch(1.0f);
        call(nt2, "showPageImage", new Class<?>[]{int.class}, 1);
        shot(nt2, "night-page-1");
        call(nt2, "showTab", new Class<?>[]{int.class}, 1);
        call(nt2, "showChapter", new Class<?>[]{List.class}, firstChapter(nt2));
        shot(nt2, "night-adhkar");
        call(nt2, "showTab", new Class<?>[]{int.class}, 2);
        shot(nt2, "night-prayer");
        call(nt2, "showPageImage", new Class<?>[]{int.class}, 2);
        call(nt2, "showAyahPanel", new Class<?>[]{int.class, int.class, int.class}, 2, 3, 2);
        shot(nt2, "night-tafsir");
        nightApp.getSharedPreferences("quran", Context.MODE_PRIVATE).edit()
                .putString("theme", "day").commit();

        // a fresh install: nothing saved, nothing downloaded
        Context fresh = RuntimeEnvironment.getApplication();
        fresh.getSharedPreferences("quran", Context.MODE_PRIVATE).edit().clear().commit();
        MainActivity first = launch(1.0f);
        shot(first, "first-run");
        call(first, "showTab", new Class<?>[]{int.class}, 2);
        shot(first, "first-run-prayer");
        call(first, "showPageImage", new Class<?>[]{int.class}, 2);
        call(first, "showAyahPanel", new Class<?>[]{int.class, int.class, int.class}, 2, 3, 2);
        shot(first, "first-run-tafsir");

        MainActivity big = launch(1.8f);
        call(big, "showPage", new Class<?>[]{int.class}, 1);
        shot(big, "8-page-1-largest");
        call(big, "showPage", new Class<?>[]{int.class}, 2);
        shot(big, "9-page-2-largest");
        call(big, "showPageImage", new Class<?>[]{int.class}, 2);
        call(big, "setImmersive", new Class<?>[]{boolean.class}, true);
        shot(big, "12-image-2-immersive-largest");
    }
    /** One page on screen at every width: narrow phone, wide phone, tablet, tablet on its side. */
    @Test
    public void onePageAtEveryWidth() throws Exception {
        int[][] sizes = {{720, 1600}, {1080, 2340}, {1600, 2560}, {2560, 1600}};
        for (int[] s : sizes) {
            MainActivity a = launch(1.0f);
            call(a, "showPageImage", new Class<?>[]{int.class}, 4);
            shotAt(a, "w" + s[0] + "x" + s[1] + "-plate-p4-rest", s[0], s[1]);
            call(a, "showPage", new Class<?>[]{int.class}, 4);
            shotAt(a, "w" + s[0] + "x" + s[1] + "-text-p4-rest", s[0], s[1]);
        }

        // the same page on a tablet, at rest and with a swipe in flight
        MainActivity sw = launch(1.0f);
        call(sw, "showPageImage", new Class<?>[]{int.class}, 4);
        shotAt(sw, "tab-rest-p4", 1600, 2560);
        PageView pv = findPage(sw.getWindow().getDecorView());
        if (pv != null) {
            pv.measure(View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2560, View.MeasureSpec.EXACTLY));
            pv.layout(0, 0, 1600, 2560);
            long t = android.os.SystemClock.uptimeMillis();
            pv.onTouchEvent(android.view.MotionEvent.obtain(t, t,
                    android.view.MotionEvent.ACTION_DOWN, 300f, 1300f, 0));
            for (int i = 1; i <= 8; i++) {
                pv.onTouchEvent(android.view.MotionEvent.obtain(t, t + i * 16,
                        android.view.MotionEvent.ACTION_MOVE, 300f + i * 60f, 1300f, 0));
            }
            shotAt(sw, "tab-midswipe-p4", 1600, 2560);
            pv.onTouchEvent(android.view.MotionEvent.obtain(t, t + 160,
                    android.view.MotionEvent.ACTION_UP, 780f, 1300f, 0));
            pv.settleTurnNow();
            ShadowLooper.idleMainLooper();
            shotAt(sw, "tab-after-swipe", 1600, 2560);
        }
    }
}
