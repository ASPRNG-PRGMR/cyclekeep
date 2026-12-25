package dev.noobiegg.cyclekeep.wear;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DialMathTest {
    @Test public void touchMapsClockwiseFromTwelve() {
        assertEquals(1, DialMath.day(DialMath.position(0, -1)));
        assertEquals(8, DialMath.day(DialMath.position(1, 0)));
        assertEquals(15, DialMath.day(DialMath.position(0, 1)));
        assertEquals(22, DialMath.day(DialMath.position(-1, 0)));
    }

    @Test public void retargetAcrossSeamFromEitherDirection() {
        assertEquals(28f, DialMath.nearest(27.3f, 0), .001f);
        assertEquals(-1f, DialMath.nearest(.2f, 27), .001f);
    }

    @Test public void everyRetargetUsesAtMostHalfATurnAndLandsOnChosenDay() {
        for (float from = -56; from <= 56; from += .25f) {
            for (int i = 0; i < DialMath.DAYS; i++) {
                float end = DialMath.nearest(from, i);
                assertTrue(Math.abs(end - from) <= DialMath.DAYS / 2f);
                assertEquals(i + 1, DialMath.day(end));
            }
        }
    }
}
