package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** Night mode on the plate: paper dark, ink light, the green family still green and muted. */
@RunWith(RobolectricTestRunner.class)
public class NightPlateTest {

    private static int lum(int c) {
        return ((c >> 16 & 0xFF) * 299 + (c >> 8 & 0xFF) * 587 + (c & 0xFF) * 114) / 1000;
    }

    @Test
    public void thePaperGoesDarkAndWarm() {
        int out = NightPlate.transform(252, 251, 246);
        assertTrue("paper must be near-black, was " + Integer.toHexString(out), lum(out) < 40);
        assertTrue("and warm, not blue", (out >> 16 & 0xFF) > (out & 0xFF));
    }

    @Test
    public void theInkGoesLightAndWarm() {
        int out = NightPlate.transform(18, 20, 16);
        assertTrue("ink must be light, was " + Integer.toHexString(out), lum(out) > 200);
        assertTrue("and warm, not blue", (out >> 16 & 0xFF) > (out & 0xFF));
    }

    @Test
    public void inkOnPaperKeepsItsContrast() {
        int ink = NightPlate.transform(18, 20, 16), paper = NightPlate.transform(252, 251, 246);
        assertTrue("contrast must survive the transform", lum(ink) - lum(paper) > 160);
    }

    @Test
    public void theGreenFrameStaysGreenAndDoesNotGlow() {
        int frame = NightPlate.transform(192, 226, 201);
        int r = frame >> 16 & 0xFF, g = frame >> 8 & 0xFF, b = frame & 0xFF;
        assertTrue("still green: " + Integer.toHexString(frame), g > r && g > b);
        assertTrue("and muted, not glowing: " + Integer.toHexString(frame), lum(frame) < 60);
    }

    @Test
    public void anAyahNumberOnAMedallionStaysLegible() {
        // the plate prints the ayah number in the same ink as the text, on a pale green medallion
        int medallion = NightPlate.transform(192, 226, 201);
        int number = NightPlate.transform(38, 42, 34);
        assertTrue("the number must stand out from the medallion",
                lum(number) - lum(medallion) > 100);
        assertTrue("and the medallion must stay dark: " + Integer.toHexString(medallion),
                lum(medallion) < 60);
    }

    @Test
    public void thePlateHasOnlyTwoFamiliesSoNothingElseShifts() {
        // measured on the shipped plates: paper is white (sat 0), the frame and medallions are
        // (192,226,201) at sat 38, and everything else is ink. The rule must separate exactly those.
        assertTrue("white is paper", lum(NightPlate.transform(255, 255, 255)) < 40);
        int frame = NightPlate.transform(192, 226, 201);
        assertTrue("the frame is green", (frame >> 8 & 0xFF) > (frame >> 16 & 0xFF));
        assertTrue("ink is light", lum(NightPlate.transform(30, 32, 28)) > 200);
    }
}
