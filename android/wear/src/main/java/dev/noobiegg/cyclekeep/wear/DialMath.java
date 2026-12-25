// SPDX-License-Identifier: MIT OR Apache-2.0
package dev.noobiegg.cyclekeep.wear;

final class DialMath {
    static final int DAYS = 28;

    // Positions use zero-based tick units. Allow fractional and unwrapped values
    // while crossing midnight so the marker never takes a full lap to move one tick.
    static float nearest(float from, float target) {
        return target + DAYS * Math.round((from - target) / DAYS);
    }

    static float position(float x, float y) {
        return (float) (Math.atan2(x, -y) * DAYS / (2 * Math.PI));
    }

    static int day(float position) {
        return 1 + Math.floorMod(Math.round(position), DAYS);
    }
}
