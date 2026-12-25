// SPDX-License-Identifier: MIT OR Apache-2.0
package dev.noobiegg.cyclekeep.wear;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.*;
import static dev.noobiegg.cyclekeep.wear.WatchDemo.*;

public class RingActivity extends Activity {
    static final int INK = 0xfffaf2f0, MUTED = 0xffc9bcc5;
    private static final int PINK = 0xffffb1b5, ON = 0xff40191f, TILE = 0xff201c22;
    private static final int SAGE = 0xffa2d9c3, GREEN = 0xff283c35, TINT = 0xff573237;
    private static final int[] ICONS = {R.drawable.ic_drop, R.drawable.ic_bolt,
            R.drawable.ic_head, R.drawable.ic_moon, R.drawable.ic_period, R.drawable.ic_sprout,
            R.drawable.ic_flower, R.drawable.ic_leaf};
    private final WatchDemo model = new WatchDemo();
    private WatchPager pager;
    private FrameLayout calendar, check, care, history, stats;
    private CycleDial ring;
    private boolean more, phases;
    private int option, plan, cycle = CURRENT - 1;
    private float scale;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setDecorFitsSystemWindows(false);
        scale = getResources().getDisplayMetrics().widthPixels / 450f;
        pager = new WatchPager(this, this::home);
        pager.setBackgroundColor(Color.BLACK);
        setContentView(pager);
        getWindow().getInsetsController().hide(WindowInsets.Type.systemBars());
        calendar = page("Calendar");
        check = page("Check-in");
        care = page("Care");
        history = page("History");
        ring = new CycleDial(this, model, this::select);
        calendar.addView(ring);
        stats = new FrameLayout(this);
        place(calendar, stats, 225, 225, 324, 300);
        stats.setOnClickListener(v -> {
            more = !more;
            stats(0);
        });
        stats(0);
        checkIn(0);
        care(0);
        history(0);
    }

    private FrameLayout page(String title) {
        FrameLayout panel = new FrameLayout(this);
        panel.setAccessibilityPaneTitle(title);
        pager.addView(panel);
        return panel;
    }

    // Positions are centers in the 450-pixel Watch4 Classic design.
    private int px(float size) { return Math.round(size * scale); }

    private void place(FrameLayout parent, View view, float x, float y, float w, float h) {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(px(w), px(h));
        params.leftMargin = px(x - w / 2);
        params.topMargin = px(y - h / 2);
        parent.addView(view, params);
    }

    private TextView text(FrameLayout panel, String value, float x, float y, float size,
                          int color, Typeface face, float width, float height) {
        TextView view = new TextView(this);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine();
        view.setIncludeFontPadding(false);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * scale);
        view.setTypeface(face);
        view.setTextColor(color);
        view.setText(value);
        place(panel, view, x, y, width, height);
        return view;
    }

    private TextView label(FrameLayout panel, String value, float y, float size, int color) {
        return text(panel, value, 225, y, size, color, Typeface.DEFAULT_BOLD, 400, size * 1.35f);
    }

    private GradientDrawable shape(int color, float radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(radius));
        bg.setColor(color);
        return bg;
    }

    private void button(View view, int color, float radius, boolean focus, Runnable action) {
        GradientDrawable bg = shape(color, radius);
        if (focus) bg.setStroke(px(3), PINK);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff), bg, null));
        view.setOnClickListener(v -> action.run());
    }

    private void action(FrameLayout panel, String value, int y, int width, boolean done, Runnable tap) {
        TextView view = text(panel, value, 225, y, 32, done ? SAGE : ON,
                Typeface.DEFAULT_BOLD, width, 86);
        button(view, done ? GREEN : PINK, 44, false, tap);
    }

    private ImageView icon(FrameLayout panel, int id, float x, float y, float size, int tint) {
        ImageView image = new ImageView(this);
        image.setImageResource(id);
        if (tint != 0) image.setColorFilter(tint);
        place(panel, image, x, y, size, size);
        return image;
    }

    private void enter(View view, int dir, float distance) {
        if (dir == 0 || !android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        view.setTranslationY(dir * px(distance));
        view.setAlpha(.25f);
        view.animate().translationY(0).alpha(1).setDuration(275)
                .setInterpolator(new PathInterpolator(.22f, .7f, .25f, 1)).start();
    }

    private void home() {
        more = false;
        select(TODAY);
        pager.goTo(0);
    }

    private void select(int day) {
        int dir = Integer.compare(day, model.day);
        model.select(day);
        ring.update();
        stats(dir);
        phases = false;
        option = 0;
        checkIn(0);
    }

    private void stats(int dir) {
        stats.removeAllViews();
        text(stats, model.heading(), 162, more ? 55 : 43, 29, PINK, Typeface.DEFAULT_BOLD, 310, 38);
        String info = model.info();
        if (more) {
            int days = model.count(true);
            String[] lines = {days + (days == 1 ? " day" : " days") + " bleeding",
                    model.count(false) + " entries", "Start · " + model.date(model.start)};
            for (int i = 0; i < lines.length; i++)
                text(stats, lines[i], 162, 117 + i * 42, 29, INK, Typeface.DEFAULT_BOLD, 314, 39);
            int end = model.start + model.length;
            info = model.cycle == CURRENT ? "Next in ~" + (end - model.day) + "d" : "End · " + model.date(end - 1);
        } else {
            String prefix = model.cycle < 0 ? "Date" : "Day";
            String number = String.valueOf(model.day - model.start + 1);
            String suffix = "/ " + (model.cycle == CURRENT ? "~" : "") + model.length;
            int width = number.length() == 1 ? 54 : 101;
            int center = model.cycle == CURRENT ? 154 : 166;
            text(stats, prefix, center - width/2f - 39, 139, 31, INK, Typeface.DEFAULT, 76, 42);
            TextView day = text(stats, number, center, 112, 103, INK, Typeface.SERIF, 126, 132);
            day.setLetterSpacing(-.04f);
            enter(day, dir, 32);
            text(stats, suffix, center + width/2f + 44, 139, 31, MUTED, Typeface.DEFAULT, 90, 42);
            int phase = model.phase(model.day);
            String name = phase < 0 ? (model.day > TODAY ? "Upcoming" : "No phase") : OPTIONS[4 + phase];
            TextView tag = text(stats, name, 162, 189, 31, INK, Typeface.DEFAULT_BOLD, 310, 44);
            if (phase >= 0) {
                Drawable graphic = getDrawable(ICONS[phase + 4]);
                graphic.setBounds(0, 0, px(38), px(38));
                tag.setCompoundDrawablePadding(px(7));
                tag.setCompoundDrawables(graphic, null, null, null);
                tag.getLayoutParams().width = px(48) + (int)Math.ceil(tag.getPaint().measureText(name));
                ((FrameLayout.LayoutParams)tag.getLayoutParams()).leftMargin = px(162) - tag.getLayoutParams().width/2;
            }
            text(stats, model.next(), 162, 232, 29, INK, Typeface.DEFAULT_BOLD, 316, 38);
        }
        text(stats, info, 162, more ? 263 : 274, 28, MUTED, Typeface.DEFAULT, 300, 40);
    }

    private void checkIn(int dir) {
        check.removeAllViews();
        if (model.day > TODAY) {
            label(check, model.date(model.day), 143, 31, PINK);
            text(check, "Future date", 225, 199, 54, INK, Typeface.SERIF, 380, 72);
            action(check, "Go to today", 289, 250, false, this::home);
            return;
        }
        label(check, model.date(model.day), 60, 28, PINK);
        for (int i = 0; i < 2; i++) {
            boolean phaseTab = i == 1;
            boolean active = phases == phaseTab;
            TextView tab = text(check, phaseTab ? "Phase" : "Symptoms", phaseTab ? 315 : 164,
                    112, 27, active ? ON : INK, Typeface.DEFAULT_BOLD, phaseTab ? 115 : 175, 59);
            tab.setSelected(active);
            button(tab, active ? PINK : TILE, 30, false, () -> {
                phases = phaseTab;
                option = 0;
                checkIn(0);
            });
        }
        for (int i = 0; i < 4; i++) {
            int index = i + (phases ? 4 : 0);
            boolean chosen = (model.draft & (1 << index)) != 0;
            int color = chosen ? PINK : INK;
            FrameLayout tile = new FrameLayout(this);
            place(check, tile, 129 + 192 * (i % 2), 192 + 92 * (i / 2), 186, 85);
            button(tile, chosen ? TINT : TILE, 27, option == i, () -> {
                option = index % 4;
                model.toggle(index);
                checkIn(0);
            });
            tile.setSelected(chosen);
            tile.setContentDescription(OPTIONS[index]);
            icon(tile, ICONS[index], 93, 25, 36, phases ? 0 : color);
            text(tile, OPTIONS[index], 93, 61, 28, color, Typeface.DEFAULT_BOLD, 183, 37);
            if (chosen) text(tile, "✓", 161, 24, 27, PINK, Typeface.DEFAULT_BOLD, 32, 36);
            if (option == i) enter(tile, dir, 30);
        }
        ImageView cancel = icon(check, R.drawable.ic_close, 153, 369, 72, INK);
        cancel.setPadding(px(13), px(13), px(13), px(13));
        cancel.setContentDescription("Cancel check-in");
        button(cancel, 0xff30292f, 36, false, () -> {
            model.cancel();
            checkIn(0);
            pager.goTo(0);
        });
        TextView save = text(check, "Save", 268, 369, 32, ON, Typeface.DEFAULT_BOLD, 130, 72);
        button(save, PINK, 36, false, () -> pager.commitAfterTap(() -> {
            model.save();
            ring.update();
            stats(0);
            pager.goTo(0);
        }));
    }

    private void care(int dir) {
        care.removeAllViews();
        boolean done = plan == 0 && model.taken;
        int[] icons = {done ? R.drawable.ic_check : R.drawable.ic_pill, R.drawable.ic_visit, R.drawable.ic_drop};
        String[] names = {"Sample pill", "Check-up", "Next period"};
        String[] notes = {done ? "Taken · Today" : "Today · 09:00", "27 Dec · 10:30", "Around 4 Jan"};
        int delta = plan == 0 ? 0 : 20;
        icon(care, icons[plan], 225, 83 + delta, 68, done ? SAGE : 0xffc6bdf2);
        enter(text(care, names[plan], 225, 154 + delta, 54, INK, Typeface.SERIF, 425, 72), dir, 21);
        label(care, notes[plan], 211 + delta, 31, PINK);
        if (plan == 0) {
            for (int i = 0; i < 7; i++) {
                boolean missed = i == 2;
                boolean marked = i < 5 || (i == 5 && done);
                String value = missed ? "×" : marked ? "✓" : String.valueOf(17 + i);
                TextView dose = text(care, value, 63 + i * 54, 273, 26, missed ? PINK : marked ? SAGE : INK,
                        Typeface.DEFAULT_BOLD, 50, 50);
                GradientDrawable bg = shape(missed ? TINT : marked ? GREEN : TILE, 18);
                if (i == 5) bg.setStroke(px(1), PINK);
                dose.setBackground(bg);
            }
            action(care, done ? "Undo taken" : "Mark taken", 358, 232, done, () -> pager.commitAfterTap(() -> {
                model.taken = !model.taken;
                care(0);
                stats(0);
            }));
        } else {
            for (int i = 0; i < 3; i++) {
                View dot = new View(this);
                dot.setBackground(shape(plan == i ? PINK : 0xff443a43, 9));
                place(care, dot, 193 + 32 * i, 272, 18, 18);
            }
            action(care, "View date", 338, 215, false, () -> {
                select(plan == 1 ? 27 : 35);
                pager.goTo(0);
            });
        }
    }

    private void history(int dir) {
        history.removeAllViews();
        label(history, "Cycle length", 76, 31, PINK);
        for (int i = 0; i < CURRENT; i++) {
            int index = i;
            float h = (LENGTHS[i] - 20) * 9.45f;
            int x = 90 + i * 54;
            boolean active = i == cycle;
            TextView length = text(history, String.valueOf(LENGTHS[i]), x, 222 - h, 27,
                    active ? PINK : MUTED, Typeface.DEFAULT_BOLD, 54, 36);
            FrameLayout bar = new FrameLayout(this);
            place(history, bar, x, 242 - h/2, 45, h);
            button(bar, active ? PINK : 0xff76637d, 9, false, () -> {
                cycle = index;
                history(0);
            });
            bar.setContentDescription(LENGTHS[i] + " days from " + model.date(model.startOf(i)));
            if (active) enter(length, dir, 15);
        }
        int start = model.startOf(cycle);
        label(history, model.date(start) + " – " + model.date(start + LENGTHS[cycle] - 1), 277, 32, INK);
        action(history, "View", 349, 136, false, () -> {
            select(start);
            pager.goTo(0);
        });
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (!event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)
                || event.getAction() != MotionEvent.ACTION_SCROLL) return super.dispatchGenericMotionEvent(event);
        int step = -(int)Math.signum(event.getAxisValue(MotionEvent.AXIS_SCROLL));
        switch (pager.current()) {
            case 0: select(model.day + step); break;
            case 1: option = Math.floorMod(option + step, 4); checkIn(step); break;
            case 2: plan = Math.floorMod(plan + step, 3); care(step); break;
            case 3: cycle = Math.floorMod(cycle + step, CURRENT); history(step); break;
        }
        return true;
    }
}
