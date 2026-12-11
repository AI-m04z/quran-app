package com.aim04z.quran;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * One printed mushaf page, drawn as the Complex printed it, with pinch zoom, pan, and a
 * tap layer that reports which ayah was touched.
 *
 * The ayah outlines come from the per-page polygon metadata; they are stored in the SVG
 * coordinate space of the page artwork, so they are mapped onto the bitmap once, here.
 */
public class PageView extends View {

    /** One ayah's outline in bitmap pixels. */
    public static class AyahBox {
        public final int surah, ayah;
        public final Path path;
        public final RectF bounds;

        AyahBox(int surah, int ayah, Path path, RectF bounds) {
            this.surah = surah;
            this.ayah = ayah;
            this.path = path;
            this.bounds = bounds;
        }
    }

    /** Called when a tap lands on the page but not on an ayah. */
    public Runnable onBackgroundTap;

    public interface OnAyahTap {
        void onAyah(int surah, int ayah);
    }

    public interface OnAyahLongPress {
        void onAyah(int surah, int ayah);
    }

    private static final float MAX_ZOOM = 4f;

    private Bitmap page;
    private final List<AyahBox> boxes = new ArrayList<>();
    private OnAyahTap listener;
    private OnAyahLongPress longListener;

    private final Matrix matrix = new Matrix();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint hiFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hiLine = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float fit = 1f;      // scale that fits the page width
    private float zoom = 1f;     // user zoom on top of fit
    private float dx = 0f, dy = 0f;
    private int highlighted = -1;

    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestures;

    public PageView(Context c) {
        super(c);
        setBackgroundColor(0xFFFFFFFF);
        hiFill.setStyle(Paint.Style.FILL);
        hiFill.setColor(0x3387C9A5);
        hiLine.setStyle(Paint.Style.STROKE);
        hiLine.setStrokeWidth(2f);
        hiLine.setColor(0xAA0F6B4F);

        scaleDetector = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                float next = clamp(zoom * d.getScaleFactor(), 1f, MAX_ZOOM);
                // keep the focus point still while zooming
                float fx = d.getFocusX(), fy = d.getFocusY();
                float old = zoom;
                zoom = next;
                dx = fx - (fx - dx) * (zoom / old);
                dy = fy - (fy - dy) * (zoom / old);
                clampPan();
                invalidate();
                return true;
            }
        });
        gestures = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) { return true; }

            @Override
            public boolean onScroll(MotionEvent a, MotionEvent b, float dx0, float dy0) {
                // a page is taller than the screen at fit width, so vertical drag has to work
                // at 1x as well as zoomed in
                dx -= dx0;
                dy -= dy0;
                clampPan();
                invalidate();
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (zoom > 1.01f) {
                    zoom = 1f;
                    dx = 0f;
                    dy = 0f;
                } else {
                    zoom = 2.2f;
                    dx = e.getX() - e.getX() * zoom;
                    dy = e.getY() - e.getY() * zoom;
                }
                clampPan();
                invalidate();
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                int hit = hitTest(e.getX(), e.getY());
                if (hit >= 0 && longListener != null) {
                    highlighted = hit;
                    invalidate();
                    longListener.onAyah(boxes.get(hit).surah, boxes.get(hit).ayah);
                }
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                int hit = hitTest(e.getX(), e.getY());
                if (hit >= 0) {
                    highlighted = hit;
                    invalidate();
                    if (listener != null) {
                        AyahBox b = boxes.get(hit);
                        listener.onAyah(b.surah, b.ayah);
                    }
                    return true;
                }
                if (onBackgroundTap != null) onBackgroundTap.run();
                return true;
            }
        });
    }

    public void setOnAyahTap(OnAyahTap l) { listener = l; }

    public void setOnAyahLongPress(OnAyahLongPress l) { longListener = l; }

    /** Loads a page. Polygons are in the artwork's SVG space, given by the four viewBox numbers. */
    public void setPage(Bitmap bmp, List<float[]> polys, int[] surahs, int[] ayahs,
                        float vbX, float vbY, float vbW, float vbH,
                        float origW, float origH, float offX, float offY, float cropW) {
        float k = bmp == null ? 1f : bmp.getWidth() / cropW;
        page = bmp;
        boxes.clear();
        highlighted = -1;
        if (bmp != null) {
            for (int i = 0; i < polys.size(); i++) {
                float[] pts = polys.get(i);
                Path p = new Path();
                RectF r = new RectF(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE);
                for (int j = 0; j + 1 < pts.length; j += 2) {
                    float x = ((pts[j] - vbX) / vbW * origW - offX) * k;
                    float y = ((pts[j + 1] - vbY) / vbH * origH - offY) * k;
                    if (j == 0) p.moveTo(x, y); else p.lineTo(x, y);
                    r.left = Math.min(r.left, x);
                    r.top = Math.min(r.top, y);
                    r.right = Math.max(r.right, x);
                    r.bottom = Math.max(r.bottom, y);
                }
                p.close();
                boxes.add(new AyahBox(surahs[i], ayahs[i], p, r));
            }
        }
        zoom = 1f;
        dx = 0f;
        dy = 0f;
        requestLayout();
        invalidate();
    }

    private int hitTest(float x, float y) {
        if (page == null) return -1;
        float bx = (x - dx) / (fit * zoom);
        float by = (y - dy) / (fit * zoom);
        for (int i = 0; i < boxes.size(); i++) {
            if (boxes.get(i).bounds.contains(bx, by)) return i;
        }
        return -1;
    }

    private void clampPan() {
        if (page == null) return;
        float w = page.getWidth() * fit * zoom;
        float h = page.getHeight() * fit * zoom;
        float vw = getWidth(), vh = getHeight();
        dx = w <= vw ? (vw - w) / 2f : clamp(dx, vw - w, 0f);
        dy = h <= vh ? (vh - h) / 2f : clamp(dy, vh - h, 0f);
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (page != null) {
            fit = (float) w / page.getWidth();
            clampPan();
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        if (page == null) return;
        matrix.reset();
        matrix.postScale(fit * zoom, fit * zoom);
        matrix.postTranslate(dx, dy);
        c.drawBitmap(page, matrix, paint);
        if (highlighted >= 0 && highlighted < boxes.size()) {
            c.save();
            c.translate(dx, dy);
            c.scale(fit * zoom, fit * zoom);
            AyahBox b = boxes.get(highlighted);
            c.drawPath(b.path, hiFill);
            c.drawPath(b.path, hiLine);
            c.restore();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        boolean scaled = scaleDetector.onTouchEvent(e);
        // A pinch owns the gesture. Single-finger scrolling now works at 1x too, so without this
        // the first finger's movement drags the page while the second finger zooms it.
        if (e.getPointerCount() > 1 || scaleDetector.isInProgress()) return true;
        gestures.onTouchEvent(e);
        return scaled || true;
    }

    /** Zoom factor on top of the fit-to-width scale. Exposed for tests. */
    public float zoomLevel() { return zoom; }

    /** Current pan offset in view pixels. Exposed for tests. */
    public float[] offset() { return new float[]{dx, dy}; }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    public void clearHighlight() {
        highlighted = -1;
        invalidate();
    }
}
