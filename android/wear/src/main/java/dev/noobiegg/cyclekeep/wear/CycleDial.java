// SPDX-License-Identifier: MIT OR Apache-2.0
package dev.noobiegg.cyclekeep.wear;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;

import java.util.function.IntConsumer;

import static dev.noobiegg.cyclekeep.wear.DialMath.DAYS;
import static dev.noobiegg.cyclekeep.wear.RingActivity.MINT;
import static dev.noobiegg.cyclekeep.wear.RingActivity.PINK;

final class CycleDial extends View {
    private static final float STEP = 360f / DAYS;
    private final android.animation.ArgbEvaluator colors = new android.animation.ArgbEvaluator();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean[] flow;
    private final IntConsumer select;
    private final int slop;
    private final ValueAnimator motion = ValueAnimator.ofFloat(0, 1);
    private float cursor, start, end, tail, initialTrail;
    private int selected;
    private boolean dragging;
    private boolean motionEnabled = true;
    private float downX, downY;

    CycleDial(Context context, boolean[] flow, int initial, IntConsumer select) {
        super(context);
        this.flow = flow;
        this.select = select;
        selected = initial;
        cursor = tail = initial - 1;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        paint.setStrokeCap(Paint.Cap.ROUND);
        motion.setInterpolator(new DecelerateInterpolator(1.4f));
        motion.addUpdateListener(a -> {
            float t = a.getAnimatedFraction();
            cursor = start + (end - start) * t;
            // Let the back of the marker catch up as the leading edge settles.
            tail = cursor + initialTrail * (1 - t) - Math.signum(end - start)
                    * Math.min(1.35f, Math.abs(end - start) * t * (1 - t) * 2);
            invalidate();
        });
    }

    void setMotionEnabled(boolean enabled) {
        motionEnabled = enabled;
        if (!enabled) moveTo(selected);
    }

    void moveTo(int day) {
        selected = day;
        invalidate();
        if (dragging) return;
        motion.cancel();
        start = cursor;
        initialTrail = tail - cursor;
        end = DialMath.nearest(start, day - 1);
        float distance = Math.abs(end - start);
        if (distance < .01f || !motionEnabled || !ValueAnimator.areAnimatorsEnabled()) {
            cursor = tail = end;
            return;
        }
        motion.setDuration((long) (155 + 65 * Math.sqrt(distance)));
        motion.start();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX() - getWidth()/2f;
        float y = event.getY() - getHeight()/2f;
        float position = DialMath.position(x, y);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (Math.hypot(x, y) < getWidth() * .36) return false;
                downX = x;
                downY = y;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && Math.hypot(x - downX, y - downY) < slop) return true;
                if (Math.hypot(x, y) < getWidth() * .28) return true;
                dragging = true;
                motion.cancel();
                cursor = tail = DialMath.nearest(cursor, position);
                if (DialMath.day(position) != selected) select.accept(DialMath.day(position));
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                boolean tapped = !dragging;
                dragging = false;
                select.accept(tapped ? DialMath.day(position) : selected);
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                moveTo(selected);
                return true;
            default:
                return true;
        }
    }

    private int color(int day) {
        return flow[day] ? PINK : MINT;
    }

    @Override protected void onDraw(Canvas canvas) {
        float r = Math.min(getWidth(), getHeight()) / 2f;
        canvas.translate(getWidth()/2f, getHeight()/2f);
        canvas.scale(r/100, r/100);
        canvas.save();
        paint.setStrokeWidth(5);
        float progress = cursor - DAYS * (float)Math.floor(cursor / DAYS);
        for (int i = 0; i < DAYS; i++) {
            paint.setColor(color(i + 1));
            float lit = Math.max(0, Math.min(1, progress - i + 1));
            if (i > 0) lit *= Math.min(1, DAYS - progress);
            paint.setAlpha(90 + Math.round(165 * lit));
            canvas.drawLine(0, -92, 0, -85, paint);
            canvas.rotate(STEP);
        }
        canvas.restore();

        int tick = (int)Math.floor(cursor);
        int tint = color(DialMath.day(tick));
        int next = color(DialMath.day(tick + 1));
        paint.setColor((int)colors.evaluate(cursor - tick, tint, next));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(8);
        canvas.drawArc(-88.5f, -88.5f, 88.5f, 88.5f,
                -90 + Math.min(cursor, tail) * STEP, Math.abs(cursor - tail) * STEP, false, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.rotate(cursor * STEP);
        canvas.drawCircle(0, -88.5f, 8, paint);
        paint.setColor(Color.BLACK);
        canvas.drawCircle(0, -88.5f, 4, paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(0, -88.5f, 2, paint);
    }
}
