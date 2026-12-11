package com.aim04z.quran;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * A compass dial: the dial turns with the phone, the qibla sits on the dial at its bearing from
 * north, and the fixed mark at the top is the direction the phone is facing. When the two meet,
 * the reader is facing the Kaaba.
 */
public class CompassView extends View {

    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint needle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint index = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    private float heading = 0f;
    private float qibla = 136f;
    private boolean live = true;

    public CompassView(Context c) {
        super(c);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(3f);
        ring.setColor(0xFFD9E3DA);

        tick.setStyle(Paint.Style.STROKE);
        tick.setStrokeWidth(2f);
        tick.setColor(0xFF9FB3A6);

        label.setColor(0xFF1C1B19);
        label.setTextAlign(Paint.Align.CENTER);

        needle.setStyle(Paint.Style.FILL);
        needle.setColor(0xFF0F6B4F);

        index.setStyle(Paint.Style.FILL);
        index.setColor(0xFF9C7B33);
    }

    /** True when a real magnetometer is feeding this view; false draws a static dial. */
    public void setLive(boolean live) { this.live = live; invalidate(); }

    public void setHeading(float deg) {
        heading = ((deg % 360f) + 360f) % 360f;
        invalidate();
    }

    public void setQibla(float deg) {
        qibla = ((deg % 360f) + 360f) % 360f;
        invalidate();
    }

    public float qibla() { return qibla; }

    /** True when the phone is within four degrees of the Kaaba. */
    public boolean facing() {
        float d = Math.abs(((heading - qibla + 540f) % 360f) - 180f);
        return d < 4f;
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f;
        float r = Math.min(w, h) / 2f - 18f;

        c.save();
        c.rotate(-heading, cx, cy);

        // the dial: a ring, a tick every 15 degrees, a longer tick every 45
        c.drawCircle(cx, cy, r, ring);
        for (int a = 0; a < 360; a += 15) {
            float len = (a % 45 == 0) ? 16f : 8f;
            float rad = (float) Math.toRadians(a);
            c.drawLine(cx + (float) Math.sin(rad) * (r - len), cy - (float) Math.cos(rad) * (r - len),
                    cx + (float) Math.sin(rad) * r, cy - (float) Math.cos(rad) * r, tick);
        }

        // the four directions, written out so شرق and شمال cannot be confused, north in green
        label.setTextSize(r * 0.135f);
        String[] names = {"شمال", "شرق", "جنوب", "غرب"};
        for (int i = 0; i < 4; i++) {
            float rad = (float) Math.toRadians(i * 90);
            label.setColor(i == 0 ? 0xFF0F6B4F : 0xFF6B6A66);
            c.drawText(names[i], cx + (float) Math.sin(rad) * (r - r * 0.30f),
                    cy - (float) Math.cos(rad) * (r - r * 0.30f) + label.getTextSize() * 0.35f, label);
        }

        // the qibla: a line from the centre out to a small square on the dial, the Kaaba
        float qr = (float) Math.toRadians(qibla);
        needle.setStyle(Paint.Style.STROKE);
        needle.setStrokeWidth(5f);
        needle.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(cx, cy, cx + (float) Math.sin(qr) * r * 0.78f,
                cy - (float) Math.cos(qr) * r * 0.78f, needle);
        c.save();
        c.rotate(qibla, cx, cy);
        needle.setStyle(Paint.Style.FILL);
        RectF kaaba = new RectF(cx - 11f, cy - r * 0.86f - 11f, cx + 11f, cy - r * 0.86f + 11f);
        c.drawRect(kaaba, needle);
        c.restore();
        c.restore();

        // the fixed index at the top: where the phone is pointing
        index.setColor(facing() ? 0xFF0F6B4F : 0xFF9C7B33);
        path.reset();
        path.moveTo(cx, cy - r - 12f);
        path.lineTo(cx - 13f, cy - r + 12f);
        path.lineTo(cx + 13f, cy - r + 12f);
        path.close();
        c.drawPath(path, index);

        // a dot at the centre
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        dot.setColor(0xFF1C1B19);
        c.drawCircle(cx, cy, 6f, dot);
    }
}
