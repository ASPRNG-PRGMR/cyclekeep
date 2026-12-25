// SPDX-License-Identifier: MIT OR Apache-2.0
package dev.noobiegg.cyclekeep.wear;

import android.animation.ValueAnimator;
import android.content.Context;
import android.os.Bundle;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/** Full-screen horizontal pages. The outside of the first page belongs to the dial. */
final class WatchPager extends FrameLayout {
    private final GestureDetector taps;
    private boolean returning;
    private final ValueAnimator settle = new ValueAnimator();
    private final int slop;
    private final float density;
    private int page;
    private float position, downX, downY, origin;
    private boolean dragging, reserved;
    private VelocityTracker velocity;
    private Runnable pending;

    WatchPager(Context context, Runnable home) {
        super(context);
        taps = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onDoubleTap(MotionEvent e) {
                returning = true;
                if (pending != null) removeCallbacks(pending);
                pending = null;
                home.run();
                return true;
            }
        });
        density = getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        settle.setInterpolator(new PathInterpolator(.22f, .7f, .25f, 1f));
        settle.addUpdateListener(a -> show((float)a.getAnimatedValue()));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    int current() { return page; }

    // A double tap on a save button must never commit the first tap.
    void commitAfterTap(Runnable action) {
        pending = () -> {
            pending = null;
            action.run();
        };
        postDelayed(pending, ViewConfiguration.getDoubleTapTimeout());
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) returning = false;
        taps.onTouchEvent(event);
        if (returning) return true;
        if (pending != null && event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            removeCallbacks(pending);
            pending.run();
        }
        return super.dispatchTouchEvent(event);
    }

    void goTo(int target) {
        settle.cancel();
        int count = getChildCount();
        page = Math.floorMod(target, count);
        float end = page + count * Math.round((position - page) / count);
        if (position == end || !ValueAnimator.areAnimatorsEnabled()) {
            show(end);
            return;
        }
        settle.setFloatValues(position, end);
        settle.setDuration(275);
        settle.start();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        show(position);
    }

    private void show(float value) {
        position = value;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            float offset = i - position;
            offset -= getChildCount() * Math.round(offset / getChildCount());
            child.setVisibility(Math.abs(offset) < 1 ? VISIBLE : INVISIBLE);
            child.setTranslationX(offset * getWidth());
            child.setImportantForAccessibility(i == page ? IMPORTANT_FOR_ACCESSIBILITY_AUTO
                    : IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        invalidate();
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                origin = position;
                reserved = page == 0 && Math.abs(downY - getHeight()/2f) > getHeight() * .20f
                        && Math.hypot(downX - getWidth()/2f, downY - getHeight()/2f) >= getWidth() * .36;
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
                goTo(page + shift);
                break;
        }
        return true;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setScrollable(true);
        info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
    }

    @Override public boolean performAccessibilityAction(int action, Bundle args) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            goTo(page + 1);
        else if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
            goTo(page - 1);
        else return super.performAccessibilityAction(action, args);
        return true;
    }
}
