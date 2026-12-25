// SPDX-License-Identifier: MIT OR Apache-2.0
package dev.noobiegg.cyclekeep.wear;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

/** Full-screen horizontal pages. The outside of the first page belongs to the dial. */
final class WatchPager extends FrameLayout {
    private final Paint dots = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ValueAnimator settle = new ValueAnimator();
    private final int slop;
    private final float density;
    private int page;
    private float position, downX, downY, origin;
    private boolean dragging, reserved;
    private VelocityTracker velocity;
    boolean animate = true;
    boolean haptics = true;

    WatchPager(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        settle.setInterpolator(new DecelerateInterpolator(1.6f));
        settle.addUpdateListener(a -> show((float)a.getAnimatedValue()));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    int current() { return page; }

    void feedback() {
        if (haptics) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    void goTo(int target) {
        settle.cancel();
        if (target != page) feedback();
        page = target;
        if (!animate || position == page || !ValueAnimator.areAnimatorsEnabled()) {
            show(page);
            return;
        }
        settle.setFloatValues(position, page);
        settle.setDuration(240);
        settle.start();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        show(position);
    }

    private void show(float value) {
        position = Math.max(0, Math.min(getChildCount() - 1, value));
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            float offset = i - position;
            child.setVisibility(Math.abs(offset) < 1 ? VISIBLE : INVISIBLE);
            child.setTranslationX(offset * getWidth());
            child.setAlpha(1 - .55f * Math.min(1, Math.abs(offset)));
            child.setImportantForAccessibility(i == page ? IMPORTANT_FOR_ACCESSIBILITY_AUTO
                    : IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        invalidate();
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        float middle = (getChildCount() - 1) / 2f;
        float y = getHeight() * .84f;
        for (int i = 0; i < getChildCount(); i++) {
            dots.setColor(0xff59615d);
            canvas.drawCircle(getWidth()/2f + (i - middle) * 11 * density, y, 2 * density, dots);
        }
        dots.setColor(RingActivity.MINT);
        float x = getWidth()/2f + (position - middle) * 11 * density;
        float radius = 2.5f * density;
        float half = (3.4f + 3 * Math.abs((float)Math.sin(Math.PI * position))) * density;
        canvas.drawRoundRect(x - half, y - radius, x + half, y + radius, radius, radius, dots);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                origin = position;
                reserved = page == 0 && Math.hypot(downX - getWidth()/2f,
                        downY - getHeight()/2f) >= getWidth() * .36;
                dragging = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (reserved || dragging) break;
                float dx = Math.abs(event.getX() - downX);
                float dy = Math.abs(event.getY() - downY);
                if (Math.max(dx, dy) > slop) {
                    reserved = dy >= dx;
                    if (!reserved) {
                        settle.cancel();
                        dragging = true;
                        velocity = VelocityTracker.obtain();
                        velocity.addMovement(event);
                    }
                }
                break;
        }
        return dragging;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        // Empty areas have no child touch target, so handle direction locking here too.
        if (!dragging && event.getActionMasked() == MotionEvent.ACTION_MOVE)
            onInterceptTouchEvent(event);
        if (!dragging) return true;
        velocity.addMovement(event);
        float delta = (downX - event.getX()) / getWidth();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                show(origin + delta);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                velocity.computeCurrentVelocity(1000);
                float speed = -velocity.getXVelocity() / density;
                int shift = Math.abs(speed) > 350 ? (int)Math.signum(speed)
                        : Math.abs(delta) > .24f ? (int)Math.signum(delta) : 0;
                if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) shift = 0;
                dragging = false;
                velocity.recycle();
                velocity = null;
                goTo(Math.max(0, Math.min(getChildCount() - 1, page + shift)));
                break;
        }
        return true;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setScrollable(true);
        if (page > 0) info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        if (page < getChildCount() - 1) info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
    }

    @Override public boolean performAccessibilityAction(int action, Bundle args) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD && page < getChildCount() - 1)
            goTo(page + 1);
        else if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD && page > 0)
            goTo(page - 1);
        else return super.performAccessibilityAction(action, args);
        return true;
    }
}
