package com.aim04z.quran;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.TypedValue;
import android.view.View;

/**
 * A plain on/off switch drawn by hand: a pill track with a knob.
 * Drawn rather than themed so it looks the same on every Android version and reads
 * clearly at large text sizes, and so it cannot pick up a red/blue system accent.
 */
public class ToggleView extends View {

    private static final int ON = 0xFF0E5C4A;
    private static final int OFF = 0xFFDCD6C8;
    private static final int KNOB = 0xFFFFFFFF;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private boolean on;
    private Runnable onToggle;

    public ToggleView(Context c) {
        super(c);
        setClickable(true);
        setFocusable(true);
        setContentDescription("");
    }

    public boolean isOn() {
        return on;
    }

    public void setOn(boolean value) {
        on = value;
        invalidate();
    }

    public void setOnToggle(Runnable r) {
        onToggle = r;
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension((int) dp(58), (int) dp(32));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float h = getHeight();
        float w = getWidth();
        float r = h / 2f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(on ? ON : OFF);
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, r, r, paint);

        float knobR = r - dp(3);
        float cx = on ? w - r : r;
        paint.setColor(KNOB);
        canvas.drawCircle(cx, r, knobR, paint);
        if (!on) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            paint.setColor(0xFFBFB7A6);
            canvas.drawCircle(cx, r, knobR, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    @Override
    public boolean performClick() {
        on = !on;
        invalidate();
        if (onToggle != null) onToggle.run();
        return true;
    }
}
