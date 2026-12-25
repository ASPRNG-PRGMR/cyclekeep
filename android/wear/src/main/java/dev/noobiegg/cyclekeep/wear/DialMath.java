// SPDX-License-Identifier: MIT OR Apache-2.0
package dev.noobiegg.cyclekeep.wear;

final class DialMath {
    static final float LIMIT = 142f;

    static float angle(int index, int length) {
        return -LIMIT + index * 2 * LIMIT / (length - 1);
    }

    static float touch(float x, float y) {
        float angle = (float)Math.toDegrees(Math.atan2(x, -y));
        return Math.max(-LIMIT, Math.min(LIMIT, angle));
    }

    static int index(float angle, int length) {
        return Math.round((angle + LIMIT) * (length - 1) / (2 * LIMIT));
    }

    static float nearest(float from, float target) {
        return target + 360 * Math.round((from - target) / 360f);
    }
}
