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
        void onAyah(int surah, int ayah, float x, float y);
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

    /** How far, in dp, a drag may pull the page past its own edge before it resists. */
    private static final float OVERSCROLL_DP = 72f;
    /** A finger that travels this far is dragging, never holding. */
    private static final float DRAG_SLOP_DP = 8f;
    private boolean dragging = false;
    private float downX = 0f, downY = 0f;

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
                // The page follows the hand in every direction, at 1x and zoomed. Where the page
                // has no room left the drag resists and stops at the overscroll limit; letting go
                // puts the page back on its edge.
                dragging = true;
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
                // A hold that turned into a drag is a drag, not a hold.
                if (dragging) return;
                int hit = hitTest(e.getX(), e.getY());
                if (hit >= 0 && longListener != null) {
                    highlighted = hit;
                    invalidate();
                    longListener.onAyah(boxes.get(hit).surah, boxes.get(hit).ayah, e.getX(), e.getY());
                }
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                // A plain tap on an ayah does nothing: the menu comes from a press and hold,
                // so a stray tap while reading or dragging never starts playback.
                int hit = hitTest(e.getX(), e.getY());
                if (hit >= 0) return true;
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
        float over = OVERSCROLL_DP * getResources().getDisplayMetrics().density;
        float[] lx = limits(w, vw);
        float[] ly = limits(h, vh);
        dx = resist(dx, lx[0], lx[1], over);
        dy = resist(dy, ly[0], ly[1], over);
    }

    /** The pan range of one axis: centred when the page is smaller than the view, edge to edge otherwise. */
    private static float[] limits(float content, float view) {
        if (content <= view) {
            float centred = (view - content) / 2f;
            return new float[]{centred, centred};
        }
        return new float[]{view - content, 0f};
    }

    /** Beyond the range a drag keeps moving, at a third of the finger's speed, up to the limit. */
    private static float resist(float v, float lo, float hi, float over) {
        if (v < lo) return lo - Math.min((lo - v) * 0.34f, over);
        if (v > hi) return hi + Math.min((v - hi) * 0.34f, over);
        return v;
    }

    /** Drops any overscroll, so the page sits on its own edge again. */
    private void settle() {
        if (page == null) return;
        float w = page.getWidth() * fit * zoom;
        float h = page.getHeight() * fit * zoom;
        float[] lx = limits(w, getWidth());
        float[] ly = limits(h, getHeight());
        dx = clamp(dx, lx[0], lx[1]);
        dy = clamp(dy, ly[0], ly[1]);
        invalidate();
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
        // Nothing is painted over the plate. The per-ayah outlines in the metadata are
        // full-width band rectangles on most pages, so drawing them put a hard horizontal
        // rule across the page and washed out the line underneath. A press and hold on an ayah
        // opens the listen/tafsir menu; a plain tap does nothing.
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            dragging = false;
            downX = e.getX();
            downY = e.getY();
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            float slop = DRAG_SLOP_DP * getResources().getDisplayMetrics().density;
            if (Math.abs(e.getX() - downX) > slop || Math.abs(e.getY() - downY) > slop) dragging = true;
        }
        boolean scaled = scaleDetector.onTouchEvent(e);
        // A pinch owns the gesture. Single-finger scrolling now works at 1x too, so without this
        // the first finger's movement drags the page while the second finger zooms it.
        if (e.getPointerCount() > 1 || scaleDetector.isInProgress()) return true;
        gestures.onTouchEvent(e);
        if (e.getActionMasked() == MotionEvent.ACTION_UP
                || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            settle();
        }
        return scaled || true;
    }

    /** Zoom factor on top of the fit-to-width scale. Exposed for tests. */
    public float zoomLevel() { return zoom; }

    /** True while the current gesture is a drag rather than a hold. Exposed for tests. */
    public boolean isDragging() { return dragging; }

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
