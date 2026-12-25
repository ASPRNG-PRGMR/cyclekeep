// SPDX-License-Identifier: MIT OR Apache-2.0
package dev.noobiegg.cyclekeep.wear;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import java.util.function.IntConsumer;

import static dev.noobiegg.cyclekeep.wear.WatchDemo.TODAY;

final class CycleDial extends View {
    static final int[] PHASE = {0xfffd686d, 0xff48c8ad, 0xffffd045, 0xffbb9af8};
    private final ArgbEvaluator colors = new ArgbEvaluator();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final WatchDemo model;
    private final IntConsumer select;
    private final int slop;
    private final ValueAnimator motion = ValueAnimator.ofFloat(0, 1);
    private float cursor, start, end;
    private int tint, fromColor, toColor;
    private boolean dragging;
    private float downX, downY;

    CycleDial(Context context, WatchDemo model, IntConsumer select) {
        super(context);
        this.model = model;
        this.select = select;
        cursor = DialMath.angle(model.day - model.start, model.length);
        tint = marker();
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        paint.setStrokeCap(Paint.Cap.ROUND);
        motion.setInterpolator(new DecelerateInterpolator(1.4f));
        motion.addUpdateListener(a -> {
            float t = a.getAnimatedFraction();
            cursor = start + (end - start) * t;
            tint = (int)colors.evaluate(t, fromColor, toColor);
            invalidate();
        });
    }

    private int phase(int n) {
        int phase = model.phase(n);
        return phase < 0 && (model.entry(n) & 1) != 0 ? 0 : phase;
    }

    private int marker() {
        int phase = phase(model.day);
        return phase < 0 ? RingActivity.INK : PHASE[phase];
    }

    void update() {
        invalidate();
        if (dragging) {
            tint = marker();
            return;
        }
        motion.cancel();
        start = cursor;
        fromColor = tint;
        toColor = marker();
        end = DialMath.nearest(start, DialMath.angle(model.day - model.start, model.length));
        float distance = Math.abs(end - start) / 11;
        if (distance < .01f || !ValueAnimator.areAnimatorsEnabled()) {
            cursor = end;
            tint = toColor;
            return;
        }
        motion.setDuration((long) (90 + 55 * Math.sqrt(distance)));
        motion.start();
        // Advance one display frame immediately. Rapid detents can otherwise keep
        // cancelling the animator at fraction zero before the next vsync.
        motion.setCurrentPlayTime(16);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX() - getWidth()/2f;
        float y = event.getY() - getHeight()/2f;
        float angle = DialMath.touch(x, y);
        int day = model.start + DialMath.index(angle, model.length);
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
                cursor = DialMath.nearest(cursor, angle);
                if (day != model.day) select.accept(day);
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                boolean tapped = !dragging;
                dragging = false;
                if (tapped) select.accept(day);
                else update();
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                update();
                return true;
            default:
                return true;
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        float r = Math.min(getWidth(), getHeight()) / 2f;
        canvas.translate(getWidth()/2f, getHeight()/2f);
        canvas.scale(r/100, r/100);
        paint.setStrokeWidth(6);
        for (int i = 0; i < model.length; i++) {
            int n = model.start + i;
            int phase = phase(n);
            canvas.save();
            canvas.rotate(DialMath.angle(i, model.length));
            paint.setColor(phase >= 0 ? PHASE[phase] : n <= TODAY ? RingActivity.MUTED : 0xff443a43);
            canvas.drawLine(0, -93, 0, -82, paint);
            if ((model.entry(n) & 15) != 0) {
                paint.setColor((model.entry(n) & 1) != 0 ? PHASE[0] : RingActivity.INK);
                canvas.drawCircle(0, -75, 2.5f, paint);
            }
            canvas.restore();
        }

        canvas.rotate(cursor);
        paint.setColor(RingActivity.INK);
        canvas.drawCircle(0, -87, 9.75f, paint);
        paint.setColor(Color.BLACK);
        canvas.drawCircle(0, -87, 7.25f, paint);
        paint.setColor(tint);
        canvas.drawCircle(0, -87, 5, paint);
    }
}
