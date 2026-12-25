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
    static final int TODAY = 11;
    static final int DAYS = DialMath.DAYS;
    static final int PINK = 0xffff90aa;
    static final int MINT = 0xffabe1b1;
    private int day = TODAY;
    private final boolean[] flow = new boolean[DAYS + 1];
    private FrameLayout screen;
    private CycleDial ring;
    private TextView date, number, caption, action;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setDecorFitsSystemWindows(false);
        screen = new FrameLayout(this);
        screen.setBackgroundColor(Color.BLACK);
        setContentView(screen);
        getWindow().getInsetsController().hide(WindowInsets.Type.systemBars());
        ring = new CycleDial(this, flow, TODAY, this::select);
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
        ring.moveTo(day);
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)
                && event.getAction() == MotionEvent.ACTION_SCROLL) {
            select(day - (int)Math.signum(event.getAxisValue(MotionEvent.AXIS_SCROLL)));
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }

}
