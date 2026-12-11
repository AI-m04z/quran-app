package com.aim04z.quran;

import android.graphics.Bitmap;

/**
 * The printed plate at night. One colour transform on the bitmap, so every page the app draws is
 * covered and no extra asset is needed.
 *
 * The transform inverts lightness and keeps the plate's own families apart: the paper and its ink
 * become a warm near-black surface with warm off-white ink, and the plate's coloured parts (the
 * pale green frame, the ayah medallions and what is printed on them) stay green, darkened and
 * desaturated, so nothing glows. A plain negative would turn the cream paper blue-grey and the
 * green frame magenta, which is why this is a mapping and not an inversion.
 *
 * A 6-bit-per-channel lookup table is built once, so a page costs a table lookup per pixel.
 */
public final class NightPlate {

    /** Paper at night: warm near-black, never pure black. */
    public static final int PAPER = 0xFF171510;
    /** Ink at night: warm off-white, so it reads as paper at night, not as a negative. */
    public static final int INK = 0xFFE8E2D4;
    /** The frame and the medallions: a muted dark green. */
    public static final int GREEN_PAPER = 0xFF1B2A1F;
    /** What is printed on them (surah titles, ayah numbers): a soft pale green, not white. */
    public static final int GREEN_INK = 0xFFCFE0C8;

    /** Above this saturation a pixel is treated as the plate's colour rather than paper or ink. */
    private static final int SATURATED = 30;

    /**
     * Each family is mapped from its own two ends, measured on the shipped plates: the ink sits at
     * luminance 30, the paper at 255, and the frame and medallions are one pale green at 212. So
     * the ink lands on INK, the paper on PAPER, the green on GREEN_PAPER and what is printed on it
     * on GREEN_INK, with the anti-aliasing in between spread across the full range.
     */
    private static final int INK_LUM = 30;
    private static final int PAPER_LUM = 255;
    private static final int GREEN_FILL_LUM = 212;

    private static int[] lut;

    private NightPlate() {
    }

    public static synchronized Bitmap apply(Bitmap src) {
        if (src == null) return null;
        if (lut == null) lut = build();
        int w = src.getWidth(), h = src.getHeight();
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
            px[i] = 0xFF000000 | lut[((r >> 2) << 12) | ((g >> 2) << 6) | (b >> 2)];
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(px, 0, w, 0, 0, w, h);
        return out;
    }

    /** The colour one pixel becomes, for tests and for anyone reading the rule. */
    public static int transform(int r, int g, int b) {
        if (lut == null) lut = build();
        return lut[((r >> 2) << 12) | ((g >> 2) << 6) | (b >> 2)];
    }

    private static int[] build() {
        int[] table = new int[64 * 64 * 64];
        for (int i = 0; i < table.length; i++) {
            int r = expand((i >> 12) & 63), g = expand((i >> 6) & 63), b = expand(i & 63);
            int mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b));
            int lum = (r * 299 + g * 587 + b * 114) / 1000;
            int sat = mx == 0 ? 0 : (mx - mn) * 255 / mx;
            boolean coloured = sat > SATURATED;
            int from = coloured ? GREEN_INK : INK;    // the ink end
            int to = coloured ? GREEN_PAPER : PAPER;  // the paper end
            int white = coloured ? GREEN_FILL_LUM : PAPER_LUM;
            int t = (lum - INK_LUM) * 255 / (white - INK_LUM);
            if (t < 0) t = 0;
            if (t > 255) t = 255;
            int outR = mix((from >> 16) & 0xFF, (to >> 16) & 0xFF, t);
            int outG = mix((from >> 8) & 0xFF, (to >> 8) & 0xFF, t);
            int outB = mix(from & 0xFF, to & 0xFF, t);
            table[i] = (outR << 16) | (outG << 8) | outB;
        }
        return table;
    }

    private static int expand(int q) {
        return (q << 2) | (q >> 4);
    }

    /** 0 gives the ink end, 255 gives the paper end. */
    private static int mix(int from, int to, int t) {
        return from + (to - from) * t / 255;
    }
}
