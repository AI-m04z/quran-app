package com.aim04z.quran;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * The page frame of a printed mushaf: cream field, a double gold rule, and a small
 * diamond ornament in each corner. Drawn, not an image, so it stays crisp at any size.
 */
public class PageFrame extends Drawable {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int gold;
    private final int paper;
    private final float stroke;

    public PageFrame(float strokeWidth, int goldColor, int paperColor) {
        this.stroke = strokeWidth;
        this.gold = goldColor;
        this.paper = paperColor;
        fill.setStyle(Paint.Style.FILL);
        line.setStyle(Paint.Style.STROKE);
        line.setColor(gold);
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float w = b.width(), h = b.height();
        float r = Math.min(w, h) * 0.035f;

        fill.setColor(paper);
        RectF outer = new RectF(b.left, b.top, b.right, b.bottom);
        c.drawRoundRect(outer, r, r, fill);

        float inset = stroke * 2.2f;
        line.setStrokeWidth(stroke);
        RectF outerLine = new RectF(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset);
        c.drawRoundRect(outerLine, r * 0.85f, r * 0.85f, line);

        line.setStrokeWidth(stroke * 0.55f);
        float inset2 = inset + stroke * 3.2f;
        RectF innerLine = new RectF(b.left + inset2, b.top + inset2, b.right - inset2, b.bottom - inset2);
        c.drawRoundRect(innerLine, r * 0.7f, r * 0.7f, line);

        // corner ornaments: a small rotated square with a dot inside
        float d = stroke * 5.0f;
        for (int sx = 0; sx < 2; sx++) {
            for (int sy = 0; sy < 2; sy++) {
                float cx = sx == 0 ? b.left + inset + stroke * 2 : b.right - inset - stroke * 2;
                float cy = sy == 0 ? b.top + inset + stroke * 2 : b.bottom - inset - stroke * 2;
                path.reset();
                path.moveTo(cx, cy - d);
                path.lineTo(cx + d, cy);
                path.lineTo(cx, cy + d);
                path.lineTo(cx - d, cy);
                path.close();
                line.setStrokeWidth(stroke * 0.9f);
                c.drawPath(path, line);
                fill.setColor(gold);
                c.drawCircle(cx, cy, stroke * 0.9f, fill);
            }
        }
    }

    @Override
    public void setAlpha(int alpha) { }

    @Override
    public void setColorFilter(ColorFilter cf) { }

    @Override
    public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
