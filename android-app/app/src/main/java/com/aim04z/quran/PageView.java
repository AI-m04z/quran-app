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
import android.view.VelocityTracker;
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
        /** The band rectangles this ayah actually occupies, in bitmap pixels. */
        public final List<RectF> rects;

        AyahBox(int surah, int ayah, Path path, RectF bounds, List<RectF> rects) {
            this.surah = surah;
            this.ayah = ayah;
            this.path = path;
            this.bounds = bounds;
            this.rects = rects;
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

    /**
     * Supplies the neighbouring page while a swipe is in flight, and takes the turn when the
     * swipe goes through. A printed mushaf is turned from the left: the next page is the one
     * that comes in when the page is pushed to the right.
     */
    public interface Pager {
        /** The page {@code delta} away (+1 the next page, -1 the previous), null at either end. */
        Bitmap pageBitmap(int delta);

        /** The swipe went through: show the page {@code delta} away. */
        void onPageTurn(int delta);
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
    /**
     * Off by default: the whole page, nothing cropped. On, the page covers the screen and the
     * outer part of it sits past the edges, where the reader can pan to it. A mushaf page is wider
     * than a phone, so filling the height always costs the sides, which is why it is a choice.
     */
    private boolean fillHeight = false;
    private float zoom = 1f;     // user zoom on top of fit
    private float dx = 0f, dy = 0f;
    private int highlighted = -1;

    /** How far, in dp, a drag may pull the page past its own edge before it resists. */
    private static final float OVERSCROLL_DP = 72f;
    /** A finger that travels this far is dragging, never holding. */
    private static final float DRAG_SLOP_DP = 8f;
    private boolean dragging = false;
    private float downX = 0f, downY = 0f;

    // A one-finger sideways drag turns the page; any other drag pans the page.
    private static final int MODE_NONE = 0, MODE_PAN = 1, MODE_PAGE = 2;
    private static final float PAGE_SLOP_RATIO = 1.4f;   // sideways must clearly beat vertical
    private static final long TURN_MS = 180L;
    private int mode = MODE_NONE;
    private Pager pager;
    private float pageOffset = 0f;      // how far the page has been pulled, in view pixels
    private int pageDir = 0;            // +1 next page, -1 previous page, 0 not decided yet
    private Bitmap neighbour;           // the page coming in, drawn beside this one
    private VelocityTracker velocity;
    private boolean animating = false;
    private float animFrom = 0f, animTo = 0f;
    private long animStart = 0L;
    private int animDir = 0;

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
                dragging = true;
                if (mode == MODE_NONE) {
                    float slop = DRAG_SLOP_DP * getResources().getDisplayMetrics().density;
                    float tx = b.getX() - downX, ty = b.getY() - downY;
                    if (Math.abs(tx) > slop || Math.abs(ty) > slop) {
                        // A sideways drag at fit width turns the page, the way a printed mushaf is
                        // turned. Zoomed in, sideways is a pan, so the reader can move around the
                        // page they enlarged; a drag that is more vertical than sideways pans.
                        boolean sideways = Math.abs(tx) > Math.abs(ty) * PAGE_SLOP_RATIO;
                        mode = (sideways && zoom <= 1.01f && pager != null) ? MODE_PAGE : MODE_PAN;
                    }
                }
                if (mode == MODE_PAGE) {
                    pageOffset -= dx0;
                    int want = pageOffset > 0 ? 1 : -1;
                    if (want != pageDir) {
                        Bitmap b2 = pager.pageBitmap(want);
                        if (b2 != null) {
                            neighbour = b2;
                            pageDir = want;
                        } else if (pageDir != 0) {
                            // The other way has no page: let go of the direction that was
                            // latched, so it cannot carry this drag with it.
                            pageDir = 0;
                            neighbour = null;
                            pageOffset = 0f;
                        } else {
                            // nothing that way: the drag resists instead of pulling in a page
                            float over = OVERSCROLL_DP * getResources().getDisplayMetrics().density * 0.4f;
                            pageOffset = clamp(pageOffset, -over, over);
                        }
                    }
                    if (pageDir != 0) {
                        pageOffset = clamp(pageOffset, -getWidth(), getWidth());
                    }
                    invalidate();
                    return true;
                }
                // The page follows the hand, at 1x and zoomed. Where the page has no room left the
                // drag resists and stops at the overscroll limit; letting go puts it back on edge.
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
                // A tap is a tap: it shows or hides the chrome, wherever it lands. The menu comes
                // from a press and hold, so a stray tap never starts playback. Before this, a tap
                // on the text was swallowed because the ayah bands cover the whole page, and the
                // bars could not be brought back by touching the page at all.
                if (onBackgroundTap != null) onBackgroundTap.run();
                return true;
            }
        });
    }

    public void setOnAyahTap(OnAyahTap l) { listener = l; }

    public void setOnAyahLongPress(OnAyahLongPress l) { longListener = l; }

    /** Hands the view a source of neighbouring pages, so a sideways swipe can turn the page. */
    public void setPager(Pager p) { pager = p; }

    /** Loads a page. Polygons are in the artwork's own SVG space, given by the four viewBox numbers. */
    public void setPage(Bitmap bmp, List<float[]> polys, int[] surahs, int[] ayahs,
                        float vbX, float vbY, float vbW, float vbH,
                        float origW, float origH, float offX, float offY, float cropW) {
        page = bmp;
        boxes.clear();
        highlighted = -1;
        if (bmp != null) {
            // The polygons are in the SVG viewBox the page artwork was drawn in, so the mapping to
            // the bitmap is the viewBox scaled onto the bitmap itself. The old code scaled by the
            // crop width instead, which assumed every plate is the same size as the artwork file;
            // the shipped plates are 1080 px wide and 1554 to 1785 px tall, so that mapping put
            // every ayah band above the line it belongs to, further off the taller the page.
            float sx = bmp.getWidth() / vbW;
            float sy = bmp.getHeight() / vbH;
            for (int i = 0; i < polys.size(); i++) {
                float[] pts = polys.get(i);
                Path p = new Path();
                RectF r = new RectF(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE);
                List<RectF> rects = new ArrayList<>();
                RectF run = null;
                int corners = 0;
                for (int j = 0; j + 1 < pts.length; j += 2) {
                    float x = (pts[j] - vbX) * sx;
                    float y = (pts[j + 1] - vbY) * sy;
                    if (j == 0) p.moveTo(x, y); else p.lineTo(x, y);
                    r.left = Math.min(r.left, x);
                    r.top = Math.min(r.top, y);
                    r.right = Math.max(r.right, x);
                    r.bottom = Math.max(r.bottom, y);
                    // The metadata comes as bands: runs of four corners, one rectangle each.
                    if (run == null) { run = new RectF(x, y, x, y); corners = 0; }
                    else { run.left = Math.min(run.left, x); run.top = Math.min(run.top, y);
                           run.right = Math.max(run.right, x); run.bottom = Math.max(run.bottom, y); }
                    if (++corners == 4) { rects.add(run); run = null; }
                }
                if (run != null) rects.add(run);
                p.close();
                boxes.add(new AyahBox(surahs[i], ayahs[i], p, r, rects));
            }
        }
        // The reader's zoom and pan stay: a reader who zoomed in to follow a line does not want to
        // zoom again on the next page. They are only brought back inside the new page's edges.
        recomputeFit();
        clampPan();
        clearPaging();
        requestLayout();
        invalidate();
    }

    /** Sets the zoom the next page opens at, from the app's text-size control. */
    public void setZoomSeed(float z) {
        zoom = clamp(z, 1f, MAX_ZOOM);
        dx = 0f;
        dy = 0f;
    }

    private int hitTest(float x, float y) {
        if (page == null) return -1;
        float bx = (x - dx) / (fit * zoom);
        float by = (y - dy) / (fit * zoom);
        // A tap belongs to the band whose middle is nearest, not to the first box that happens to
        // contain the point: the bands of neighbouring ayahs overlap on the line they share, and
        // taking the first match gave the reader the ayah above the one he pressed.
        int best = -1;
        float bestArea = Float.MAX_VALUE;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < boxes.size(); i++) {
            AyahBox b = boxes.get(i);
            for (RectF r : b.rects) {
                if (bx < r.left || bx > r.right || by < r.top || by > r.bottom) continue;
                float area = Math.max(1f, (r.right - r.left) * (r.bottom - r.top));
                float cx = (r.left + r.right) / 2f;
                float cy = (r.top + r.bottom) / 2f;
                float d = (bx - cx) * (bx - cx) + (by - cy) * (by - cy);
                // The tighter band wins, and among equal bands the nearer one. Two ayahs share a
                // line, so their bands touch; the band that actually holds the press is the one
                // that owns it.
                if (area < bestArea || (area == bestArea && d < bestDist)) {
                    bestArea = area;
                    bestDist = d;
                    best = i;
                }
            }
        }
        if (best >= 0) return best;
        // Outside every band: fall back to the nearest ayah on the page, so a press between two
        // lines still opens the ayah whose line it is nearest.
        for (int i = 0; i < boxes.size(); i++) {
            RectF r = boxes.get(i).bounds;
            float cx = (r.left + r.right) / 2f;
            float cy = (r.top + r.bottom) / 2f;
            float d = (bx - cx) * (bx - cx) + (by - cy) * (by - cy);
            if (d < bestDist) { bestDist = d; best = i; }
        }
        return best;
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

    /** True while a sideways drag is turning the page rather than panning it. */
    public boolean isTurning() { return mode == MODE_PAGE; }

    /** How far the page has been pulled sideways, in view pixels. Exposed for tests. */
    public float turnOffset() { return pageOffset; }

    /** Drops the swipe state without turning anything. */
    private void clearPaging() {
        mode = MODE_NONE;
        pageOffset = 0f;
        pageDir = 0;
        neighbour = null;
        animating = false;
        animDir = 0;
        invalidate();
    }

    /** Decides, on release, whether the page turns or falls back into place. */
    private void finishTurn() {
        float w = getWidth();
        float vx = 0f;
        if (velocity != null) {
            velocity.computeCurrentVelocity(1000);
            vx = velocity.getXVelocity();
        }
        boolean far = Math.abs(pageOffset) > w * 0.22f;
        boolean flick = Math.abs(vx) > 700f && pageOffset * vx > 0;
        boolean commit = neighbour != null && (far || flick);
        animateTurn(commit ? pageDir * w : 0f, commit ? pageDir : 0);
    }

    private void animateTurn(float to, int dir) {
        animFrom = pageOffset;
        animTo = to;
        animDir = dir;
        animStart = System.currentTimeMillis();
        animating = true;
        postInvalidateOnAnimation();
    }

    /** Finishes a swipe animation at once: the page lands where the swipe was taking it. */
    public void settleTurnNow() {
        if (!animating) return;
        animating = false;
        pageOffset = animTo;
        // Asked for by name: the caller wants the turn done before it carries on.
        finishSettle(false);
    }

    private void finishSettle() { finishSettle(true); }

    /**
     * @param afterFrame true when the animation ended inside onDraw. Turning the page means decoding
     *     a plate and parsing its ayah metadata, and doing that from inside the draw pass stalls the
     *     frame being drawn and leaves the surface without a redraw until the work finishes, so the
     *     turn is handed to the next message loop turn. A caller that settles the turn explicitly is
     *     outside the draw pass and gets it done immediately.
     */
    private void finishSettle(boolean afterFrame) {
        final int dir = animDir;
        final Pager p = pager;
        clearPaging();
        if (dir == 0 || p == null) return;
        if (!afterFrame) {
            p.onPageTurn(dir);
            return;
        }
        post(new Runnable() {
            @Override
            public void run() { p.onPageTurn(dir); }
        });
    }

    /** Runs the swipe animation from onDraw, so it moves with the frames the screen draws. */
    private void stepTurn() {
        float t = (System.currentTimeMillis() - animStart) / (float) TURN_MS;
        if (t >= 1f) {
            pageOffset = animTo;
            animating = false;
            finishSettle();
            return;
        }
        float e = 1f - (1f - t) * (1f - t);   // ease out, so the page lands softly
        pageOffset = animFrom + (animTo - animFrom) * e;
        postInvalidateOnAnimation();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        recomputeFit();
    }

    /** Sets whether the page covers the screen or is shown whole. */
    public void setFillHeight(boolean on) {
        fillHeight = on;
        recomputeFit();
    }

    public boolean fillsHeight() { return fillHeight; }

    private void recomputeFit() {
        if (page == null || getWidth() == 0) return;
        float byWidth = (float) getWidth() / page.getWidth();
        float byHeight = (float) getHeight() / page.getHeight();
        fit = fillHeight ? Math.max(byWidth, byHeight) : byWidth;
        clampPan();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (animating) stepTurn();
        if (page == null) return;
        matrix.reset();
        matrix.postScale(fit * zoom, fit * zoom);
        matrix.postTranslate(dx + pageOffset, dy);
        c.drawBitmap(page, matrix, paint);
        if (neighbour != null && pageDir != 0) {
            // the page coming in, parked on the far side and travelling with the same finger
            matrix.reset();
            matrix.postScale(fit * zoom, fit * zoom);
            matrix.postTranslate(dx + pageOffset - pageDir * getWidth(), dy);
            c.drawBitmap(neighbour, matrix, paint);
        }
        // Nothing is painted over the plate. The per-ayah outlines in the metadata are
        // full-width band rectangles on most pages, so drawing them put a hard horizontal
        // rule across the page and washed out the line underneath. A press and hold on an ayah
        // opens the listen/tafsir menu; a plain tap does nothing.
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            // A finger that lands while the last turn is still animating starts a new gesture. If
            // the old animation were left running it would keep writing pageOffset from its own
            // start and end values on every frame, so the drag under the finger would be overwritten
            // sixty times a second and the page would look stuck: that is the "sometimes it hangs"
            // the reader saw when swiping right and left again and again. Finish the turn that was
            // already committed, then begin clean.
            if (animating) settleTurnNow();
            // Every gesture starts clean, whichever mode the last one ended in. This used to clear
            // only a page turn, so a gesture that panned (a vertical drag, or a drag while zoomed
            // in) left the view in MODE_PAN and every later sideways swipe panned too: the page
            // stopped turning until it was reloaded. That is the "الصفحات لسه فيها مشاكل" report.
            clearPaging();
            dragging = false;
            downX = e.getX();
            downY = e.getY();
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            float slop = DRAG_SLOP_DP * getResources().getDisplayMetrics().density;
            if (Math.abs(e.getX() - downX) > slop || Math.abs(e.getY() - downY) > slop) dragging = true;
        }
        if (velocity == null) velocity = VelocityTracker.obtain();
        velocity.addMovement(e);
        boolean scaled = scaleDetector.onTouchEvent(e);
        // A pinch owns the gesture. Single-finger scrolling now works at 1x too, so without this
        // the first finger's movement drags the page while the second finger zooms it.
        if (e.getPointerCount() > 1 || scaleDetector.isInProgress()) return true;
        gestures.onTouchEvent(e);
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (mode == MODE_PAGE) {
                if (action == MotionEvent.ACTION_CANCEL) {
                    clearPaging();
                } else {
                    finishTurn();
                }
            } else {
                settle();
                mode = MODE_NONE;
            }
            if (velocity != null) { velocity.recycle(); velocity = null; }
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
