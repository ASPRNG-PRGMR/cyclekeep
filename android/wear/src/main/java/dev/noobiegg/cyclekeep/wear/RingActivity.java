// SPDX-License-Identifier: MIT OR Apache-2.0
package dev.noobiegg.cyclekeep.wear;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class RingActivity extends Activity {
    private static final int CYCLES = 0, HISTORY = 1, CARE = 2;
    private static final int TODAY = 11;
    static final int PINK = 0xffff90aa;
    static final int MINT = 0xffabe1b1;
    private static final int PEACH = 0xffffdaab;
    private static final int MUTED = 0xffb8bdbb;
    private static final int SURFACE = 0xff202523;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);

    private int day = TODAY;
    private final boolean[] flow = new boolean[DialMath.DAYS + 1];
    private WatchPager pager;
    private CycleDial ring;
    private TextView date, number, caption, action, count;
    private LinearLayout records;
    private ScrollView history;
    private enum Dose { NONE, TAKEN, SKIPPED }
    private Dose dose = Dose.NONE;
    private TextView taken, skipped;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setDecorFitsSystemWindows(false);
        pager = new WatchPager(this);
        pager.setBackgroundColor(Color.BLACK);
        setContentView(pager);
        getWindow().getInsetsController().hide(WindowInsets.Type.systemBars());
        java.util.Arrays.fill(flow, 1, 6, true);
        cyclesPage();
        historyPage();
        carePage();
        settingsPage();
        select(TODAY);
        refreshHistory();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private FrameLayout page(String title, int accent) {
        FrameLayout panel = new FrameLayout(this);
        panel.setAccessibilityPaneTitle(title);
        pager.addView(panel);
        if (accent != 0) label(panel, 21, -64, 32, accent).setText(title);
        return panel;
    }

    private void place(FrameLayout panel, View view, int width, int height, int y) {
        panel.addView(view, new FrameLayout.LayoutParams(dp(width), dp(height), Gravity.CENTER));
        view.setTranslationY(dp(y));
    }

    private TextView text(int size, int color) {
        TextView view = new TextView(this);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine();
        view.setTextSize(size);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setTextColor(color);
        return view;
    }

    private TextView label(FrameLayout panel, int size, int y, int height, int color) {
        TextView view = text(size, color);
        place(panel, view, 146, height, y);
        return view;
    }

    private Drawable pill(int color, int x, int y) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(30));
        shape.setColor(color);
        Drawable ripple = new RippleDrawable(ColorStateList.valueOf(0x44ffffff), shape, null);
        return new InsetDrawable(ripple, dp(x), dp(y), dp(x), dp(y));
    }

    private void cyclesPage() {
        FrameLayout panel = page("Cycles", 0);
        ring = new CycleDial(this, flow, TODAY, this::select);
        panel.addView(ring);
        date = label(panel, 14, -53, 30, MINT);
        number = label(panel, 34, -19, 46, Color.WHITE);
        caption = label(panel, 12, 10, 22, MUTED);
        action = label(panel, 14, 43, 48, MINT);
        action.setOnClickListener(v -> {
            pager.feedback();
            if (day == TODAY) {
                flow[day] = !flow[day];
                refreshHistory();
            }
            select(TODAY);
        });
    }

    private LocalDate dateOf(int index) {
        return LocalDate.now().plusDays(index - TODAY);
    }

    private void select(int value) {
        day = Math.max(1, Math.min(DialMath.DAYS, value));
        int accent = flow[day] ? PINK : MINT;
        date.setText(dateOf(day).format(DATE));
        date.setTextColor(accent);
        number.setText("Day " + day);
        caption.setText(flow[day] ? "DEMO  ·  FLOW" : "DEMO  ·  28 DAYS");
        action.setText(day == TODAY ? (flow[day] ? "Undo flow" : "Log flow") : "Today");
        action.setTextColor(accent);
        action.setBackground(pill(flow[day] ? 0xff411e2b : 0xff173527, 20, 7));
        ring.moveTo(day);
    }

    private void historyPage() {
        FrameLayout panel = page("History", PINK);
        count = label(panel, 12, -39, 22, MUTED);
        history = new ScrollView(this);
        history.setVerticalScrollBarEnabled(true);
        history.setScrollbarFadingEnabled(false);
        records = new LinearLayout(this);
        records.setOrientation(LinearLayout.VERTICAL);
        history.addView(records);
        place(panel, history, 156, 96, 18);
    }

    private void refreshHistory() {
        records.removeAllViews();
        if (dose != Dose.NONE) {
            record(TODAY, dose == Dose.TAKEN ? "Taken" : "Skipped", PEACH, CARE);
        }
        for (int i = TODAY; i >= 1; i--) {
            if (flow[i]) record(i, "Flow", PINK, CYCLES);
        }
        count.setText(records.getChildCount() + " entries  ·  Demo");
        history.scrollTo(0, 0);
    }

    private void record(int index, String status, int accent, int target) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(pill(SURFACE, 5, 3));
        TextView when = text(14, Color.WHITE);
        when.setText(index == TODAY ? "Today" : dateOf(index).format(SHORT_DATE));
        TextView what = text(13, accent);
        what.setText(status);
        row.addView(when, new LinearLayout.LayoutParams(0, -1, 1));
        row.addView(what, new LinearLayout.LayoutParams(0, -1, 1));
        row.setOnClickListener(v -> {
            if (target == CYCLES) select(index);
            pager.goTo(target);
        });
        records.addView(row, new LinearLayout.LayoutParams(-1, dp(48)));
    }

    private void carePage() {
        FrameLayout panel = page("Care", PEACH);
        label(panel, 12, -39, 22, MUTED).setText("Demo pill  ·  Today");
        taken = label(panel, 15, -6, 48, MINT);
        skipped = label(panel, 15, 42, 48, PEACH);
        taken.setOnClickListener(v -> checkIn(Dose.TAKEN));
        skipped.setOnClickListener(v -> checkIn(Dose.SKIPPED));
        renderDose();
    }

    private void checkIn(Dose choice) {
        pager.feedback();
        dose = dose == choice ? Dose.NONE : choice;
        renderDose();
        refreshHistory();
    }

    private void renderDose() {
        taken.setText(dose == Dose.TAKEN ? "✓  Taken" : "Taken");
        taken.setSelected(dose == Dose.TAKEN);
        taken.setBackground(pill(taken.isSelected() ? 0xff19432c : SURFACE, 0, 3));
        skipped.setText(dose == Dose.SKIPPED ? "✓  Skipped" : "Skipped");
        skipped.setSelected(dose == Dose.SKIPPED);
        skipped.setBackground(pill(skipped.isSelected() ? 0xff47311b : SURFACE, 0, 3));
    }

    private Switch toggle(FrameLayout panel, String title, int y) {
        Switch control = new Switch(this);
        control.setText(title);
        control.setTextSize(14);
        control.setTextColor(Color.WHITE);
        control.setChecked(true);
        control.setBackground(pill(SURFACE, 0, 3));
        control.setPadding(dp(14), 0, dp(10), 0);
        control.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}}, new int[]{MINT, MUTED}));
        place(panel, control, 150, 48, y);
        return control;
    }

    private void settingsPage() {
        FrameLayout panel = page("Settings", MINT);
        label(panel, 12, -39, 22, MUTED).setText("Watch demo");
        toggle(panel, "Motion", -6).setOnCheckedChangeListener((v, enabled) -> {
            pager.animate = enabled;
            ring.setMotionEnabled(enabled);
        });
        toggle(panel, "Haptics", 42).setOnCheckedChangeListener((v, enabled) -> {
            pager.haptics = enabled;
            pager.feedback();
        });
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)
                && event.getAction() == MotionEvent.ACTION_SCROLL) {
            int step = -(int)Math.signum(event.getAxisValue(MotionEvent.AXIS_SCROLL));
            if (pager.current() == CYCLES) {
                select(day + step);
            } else if (pager.current() == HISTORY) {
                if (pager.animate) history.smoothScrollBy(0, step * dp(48));
                else history.scrollBy(0, step * dp(48));
            } else return super.dispatchGenericMotionEvent(event);
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }
}
