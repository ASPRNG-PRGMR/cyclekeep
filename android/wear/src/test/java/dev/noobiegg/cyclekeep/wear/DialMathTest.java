package dev.noobiegg.cyclekeep.wear;

import org.junit.Test;
import static org.junit.Assert.*;

public class DialMathTest {
    @Test public void everyTickRoundTripsOnTheOpenArc() {
        for (int length = 26; length <= 31; length++) {
            assertEquals(-142f, DialMath.angle(0, length), .001f);
            assertEquals(142f, DialMath.angle(length - 1, length), .001f);
            for (int i = 0; i < length; i++) {
                double rad = Math.toRadians(DialMath.angle(i, length));
                float touch = DialMath.touch((float)Math.sin(rad), -(float)Math.cos(rad));
                assertEquals(i, DialMath.index(touch, length));
            }
        }
    }

    @Test public void crossingCyclesUsesTheShortArc() {
        assertEquals(218f, DialMath.nearest(141.4f, -142f), .001f);
        assertEquals(-218f, DialMath.nearest(-141.4f, 142f), .001f);
    }
}
