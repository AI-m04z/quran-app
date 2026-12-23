package com.aim04z.quran;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/**
 * The text page, held the way the printed page is held: a sideways swipe turns the page in the
 * Arabic direction (the next page comes when the page is pushed to the right), and a pinch asks
 * for larger or smaller text. Vertical scrolling stays with the ScrollView inside, so reading a
 * long page still scrolls normally.
 */
public class PageSwipe extends FrameLayout {

    public interface OnSwipe {
        /** +1 for the next page, -1 for the previous one. */
        void onSwipe(int dir);
    }

    public interface OnPinch {
        /** +1 to enlarge the text, -1 to shrink it. */
        void onPinch(int dir);
    }

    private OnSwipe swipe;
    private OnPinch pinch;

    private final int slop;
    private float downX, downY;
    private boolean catching;
    private VelocityTracker velocity;
    private final ScaleGestureDetector scale;

    public PageSwipe(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        scale = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            private float start = 1f;
            @Override
            public boolean onScaleBegin(ScaleGestureDetector d) { start = 1f; return true; }
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                start *= d.getScaleFactor();
                return true;
            }
            @Override
            public void onScaleEnd(ScaleGestureDetector d) {
                if (pinch == null) return;
                if (start > 1.12f) pinch.onPinch(1);
                else if (start < 0.89f) pinch.onPinch(-1);
            }
        });
    }

    public void setOnSwipe(OnSwipe s) { swipe = s; }

    public void setOnPinch(OnPinch p) { pinch = p; }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                catching = false;
                if (velocity != null) velocity.recycle();
                velocity = VelocityTracker.obtain();
                velocity.addMovement(e);
                break;
            case MotionEvent.ACTION_MOVE:
                if (velocity != null) velocity.addMovement(e);
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.4f) {
                    catching = true;
                    return true;
                }
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        scale.onTouchEvent(e);
        if (velocity == null) velocity = VelocityTracker.obtain();
        velocity.addMovement(e);
        if (e.getPointerCount() > 1 || scale.isInProgress()) return true;

        if (e.getActionMasked() == MotionEvent.ACTION_UP && catching) {
            velocity.computeCurrentVelocity(1000);
            float vx = velocity.getXVelocity();
            float dx = e.getX() - downX;
            boolean far = Math.abs(dx) > getWidth() * 0.22f;
            boolean flick = Math.abs(vx) > 700f && dx * vx > 0;
            if (swipe != null && (far || flick)) {
                // pushed to the right: the next page, the way a printed mushaf is turned
                swipe.onSwipe(dx > 0 ? 1 : -1);
            }
            catching = false;
            return true;
        }
        if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) catching = false;
        return true;
    }
}
