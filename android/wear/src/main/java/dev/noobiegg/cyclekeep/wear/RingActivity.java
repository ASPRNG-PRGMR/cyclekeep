// SPDX-License-Identifier: MIT OR Apache-2.0
package dev.noobiegg.cyclekeep.wear;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class RingActivity extends Activity {
    private static final int TODAY = 11;
    private static final int DAYS = 28;
    private static final int PINK = 0xffff90aa;
    private static final int MINT = 0xffabe1b1;
    private int day = TODAY;
    private final boolean[] flow = new boolean[DAYS + 1];
    private FrameLayout screen;
    private Ring ring;
    private TextView date, number, caption, action;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setDecorFitsSystemWindows(false);
        screen = new FrameLayout(this);
        screen.setBackgroundColor(Color.BLACK);
        setContentView(screen);
        getWindow().getInsetsController().hide(WindowInsets.Type.systemBars());
        ring = new Ring();
        screen.addView(ring);
        date = label(14, -51, 32);
        number = label(35, -16, 46);
        caption = label(13, 11, 24);
        action = label(14, 44, 48);
        java.util.Arrays.fill(flow, 1, 6, true);
        action.setOnClickListener(v -> {
            if (day == TODAY) flow[day] = !flow[day];
            select(TODAY);
        });
        select(TODAY);
    }

    private TextView label(int size, int y, int height) {
        float density = getResources().getDisplayMetrics().density;
        TextView view = new TextView(this);
        view.setGravity(Gravity.CENTER);
        view.setTextSize(size);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setTextColor(Color.WHITE);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
            (int)(132*density), (int)(height*density), Gravity.CENTER);
        screen.addView(view, params);
        view.setTranslationY(y*density);
        return view;
    }

    private void select(int value) {
        day = Math.max(1, Math.min(DAYS, value));
        int accent = flow[day] ? PINK : MINT;
        LocalDate selected = LocalDate.now().plusDays(day - TODAY);
        date.setText(selected.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)));
        date.setTextColor(accent);
        number.setText("Day " + day);
        caption.setText(flow[day] ? "DEMO  ·  FLOW" : "DEMO  ·  28 DAYS");
        caption.setTextColor(0xffb8bdbb);
        action.setText(day == TODAY ? (flow[day] ? "Undo flow" : "Log flow") : "Today");
        action.setTextColor(accent);
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(100);
        pill.setColor(flow[day] ? 0xff411e2b : 0xff173527);
        float dp = getResources().getDisplayMetrics().density;
        action.setBackground(new android.graphics.drawable.InsetDrawable(pill, (int)(13*dp), (int)(7*dp), (int)(13*dp), (int)(7*dp)));
        ring.invalidate();
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)
                && event.getAction() == MotionEvent.ACTION_SCROLL) {
            select(day - (int)Math.signum(event.getAxisValue(MotionEvent.AXIS_SCROLL)));
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }

    private class Ring extends View {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Ring() { super(RingActivity.this); }

        @Override public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX() - getWidth()/2f;
            float y = event.getY() - getHeight()/2f;
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                    && Math.hypot(x, y) < getWidth() * .36) return false;
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                    || event.getActionMasked() == MotionEvent.ACTION_MOVE) {
                double turns = Math.atan2(x, -y) / (2 * Math.PI);
                select(1 + Math.floorMod((int)Math.round(turns * DAYS), DAYS));
            }
            return true;
        }

        @Override protected void onDraw(Canvas canvas) {
            float r = Math.min(getWidth(), getHeight()) / 2f;
            canvas.translate(getWidth()/2f, getHeight()/2f);
            canvas.scale(r/100, r/100);
            for (int i = 1; i <= DAYS; i++) {
                paint.setColor(flow[i] ? PINK : MINT);
                paint.setAlpha(i <= day ? 255 : 90);
                paint.setStrokeWidth(5);
                paint.setStrokeCap(Paint.Cap.ROUND);
                canvas.drawLine(0, -92, 0, -85, paint);
                if (i == day) {
                    canvas.drawCircle(0, -88.5f, 8, paint);
                    paint.setColor(Color.BLACK);
                    canvas.drawCircle(0, -88.5f, 4, paint);
                    paint.setColor(Color.WHITE);
                    canvas.drawCircle(0, -88.5f, 2, paint);
                }
                canvas.rotate(360f / DAYS);
            }
        }
    }
}
