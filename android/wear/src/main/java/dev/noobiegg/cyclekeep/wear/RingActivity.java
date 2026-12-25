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
    private TextView careLabel;
    private GradientDrawable careButton;
    private boolean more, phases;
    private int option, plan, cycle = CURRENT - 1;
    private float scale;
    private Typeface bold, regular, serif;
    private TextView heading, prefix, dayNumber, suffix, phaseTag, next, caption;
    private final TextView[] totals = new TextView[3];
    private final FrameLayout[] options = new FrameLayout[4];
    private final GradientDrawable[] outlines = new GradientDrawable[4];
    private int displayedPhase = Integer.MIN_VALUE;
    private boolean checkDirty;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setDecorFitsSystemWindows(false);
        scale = getResources().getDisplayMetrics().widthPixels / 450f;
        bold = getResources().getFont(R.font.liberation_bold);
        regular = getResources().getFont(R.font.liberation_sans);
        serif = getResources().getFont(R.font.liberation_serif);
        pager = new WatchPager(this, this::home);
        pager.setBackgroundColor(Color.BLACK);
        setContentView(pager);
        getWindow().getInsetsController().hide(WindowInsets.Type.systemBars());
        calendar = page("Calendar");
        check = new FrameLayout(this) {
            @Override protected void onVisibilityChanged(View changed, int visibility) {
                super.onVisibilityChanged(changed, visibility);
                if (visibility == VISIBLE && checkDirty) checkIn();
            }
        };
        check.setAccessibilityPaneTitle("Check-in");
        pager.addView(check);
        FrameLayout carePage = page("Care");
        care = new FrameLayout(this);
        carePage.addView(care);
        // Keep the button and its touch target fixed while the plan changes.
        FrameLayout control = new FrameLayout(this);
        place(carePage, control, 225, 358, 232, 86);
        careLabel = text(control, "", 116, 43, 32, ON, bold, 232, 86);
        careButton = button(control, PINK, 44, false, this::performCareAction);
        history = page("History");
        ring = new CycleDial(this, model, this::select);
        calendar.addView(ring);
        stats = new FrameLayout(this);
        place(calendar, stats, 225, 225, 324, 300);
        createStats();
        stats.setOnClickListener(v -> {
            more = !more;
            stats(0);
        });
        stats(0);
        checkIn();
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
        return text(panel, value, 225, y, size, color, bold, 400, size * 1.35f);
    }

    private GradientDrawable shape(int color, float radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(radius));
        bg.setColor(color);
        return bg;
    }

    private GradientDrawable button(View view, int color, float radius, boolean focus, Runnable action) {
        GradientDrawable bg = shape(color, radius);
        if (focus) bg.setStroke(px(3), PINK);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff), bg, null));
        view.setOnClickListener(v -> action.run());
        return bg;
    }

    private void action(FrameLayout panel, String value, int y, int width, Runnable tap) {
        TextView view = text(panel, value, 225, y, 32, ON, bold, width, 86);
        button(view, PINK, 44, false, tap);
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
        // An invisible check-in previously rebuilt its entire grid on every detent.
        checkDirty = true;
        if (check.getVisibility() == View.VISIBLE) checkIn();
    }

    private void createStats() {
        heading = text(stats, "", 162, 43, 29, PINK, bold, 310, 38);
        prefix = text(stats, "", 69.5f, 139, 31, INK, regular, 76, 42);
        dayNumber = text(stats, "", 154, 114, 103, INK, serif, 126, 132);
        dayNumber.setLetterSpacing(-.04f);
        suffix = text(stats, "", 245.5f, 139, 31, MUTED, regular, 90, 42);
        phaseTag = text(stats, "", 162, 189, 31, INK, bold, 310, 44);
        phaseTag.setCompoundDrawablePadding(px(7));
        next = text(stats, "", 162, 232, 29, INK, bold, 316, 38);
        for (int i = 0; i < totals.length; i++)
            totals[i] = text(stats, "", 162, 117 + i * 42, 29, INK, bold, 314, 39);
        caption = text(stats, "", 162, 274, 28, MUTED, regular, 300, 40);
    }

    private void setText(TextView label, String value) {
        if (!value.contentEquals(label.getText())) label.setText(value);
    }

    private void stats(int dir) {
        setText(heading, model.heading());
        heading.setTranslationY(more ? px(12) : 0);
        caption.setTranslationY(more ? -px(11) : 0);
        int visible = more ? View.INVISIBLE : View.VISIBLE;
        prefix.setVisibility(visible);
        dayNumber.setVisibility(visible);
        suffix.setVisibility(visible);
        phaseTag.setVisibility(visible);
        next.setVisibility(visible);
        for (TextView total : totals) total.setVisibility(more ? View.VISIBLE : View.INVISIBLE);
        if (more) {
            int days = model.count(true);
            setText(totals[0], days + (days == 1 ? " day" : " days") + " bleeding");
            setText(totals[1], model.count(false) + " entries");
            setText(totals[2], "Start · " + model.date(model.start));
            int end = model.start + model.length;
            setText(caption, model.cycle == CURRENT ? "Next in ~" + (end - model.day) + "d"
                    : "End · " + model.date(end - 1));
            return;
        }

        int index = model.day - model.start + 1;
        int offset = model.cycle == CURRENT ? 0 : 12;
        int inset = index < 10 ? 23 : 0;
        prefix.setTranslationX(px(offset + inset));
        dayNumber.setTranslationX(px(offset));
        suffix.setTranslationX(px(offset - inset));
        setText(prefix, model.cycle < 0 ? "Date" : "Day");
        setText(dayNumber, String.valueOf(index));
        setText(suffix, "/ " + (model.cycle == CURRENT ? "~" : "") + model.length);
        enter(dayNumber, dir, 32);
        setText(next, model.next());
        setText(caption, model.info());
        updatePhase();
    }

    private void updatePhase() {
        int phase = model.day > TODAY ? -2 : model.phase(model.day);
        if (phase == displayedPhase) return;
        displayedPhase = phase;
        String name = phase < 0 ? (phase == -2 ? "Upcoming" : "No phase") : OPTIONS[4 + phase];
        phaseTag.setText(name);
        Drawable graphic = null;
        int width = px(310);
        if (phase >= 0) {
            graphic = getDrawable(ICONS[phase + 4]);
            graphic.setBounds(0, 0, px(38), px(38));
            width = px(48) + (int)Math.ceil(phaseTag.getPaint().measureText(name));
        }
        phaseTag.setCompoundDrawables(graphic, null, null, null);
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams)phaseTag.getLayoutParams();
        params.width = width;
        params.leftMargin = px(162) - width/2;
        phaseTag.setLayoutParams(params);
    }

    private void turnOption(int step) {
        if (model.day > TODAY) return;
        outlines[option].setStroke(0, Color.TRANSPARENT);
        option = Math.floorMod(option + step, 4);
        outlines[option].setStroke(px(3), PINK);
        enter(options[option], step, 30);
    }

    private void checkIn() {
        checkDirty = false;
        check.removeAllViews();
        if (model.day > TODAY) {
            label(check, model.date(model.day), 143, 31, PINK);
            text(check, "Future date", 225, 199, 54, INK, serif, 380, 72);
            action(check, "Go to today", 289, 250, this::home);
            return;
        }
        label(check, model.date(model.day), 60, 28, PINK);
        for (int i = 0; i < 2; i++) {
            boolean phaseTab = i == 1;
            boolean active = phases == phaseTab;
            TextView tab = text(check, phaseTab ? "Phase" : "Symptoms", phaseTab ? 315 : 164,
                    112, 27, active ? ON : INK, bold, phaseTab ? 115 : 175, 59);
            tab.setSelected(active);
            button(tab, active ? PINK : TILE, 30, false, () -> {
                phases = phaseTab;
                option = 0;
                checkIn();
            });
        }
        for (int i = 0; i < 4; i++) {
            int index = i + (phases ? 4 : 0);
            boolean chosen = (model.draft & (1 << index)) != 0;
            int color = chosen ? PINK : INK;
            FrameLayout tile = new FrameLayout(this);
            place(check, tile, 129 + 192 * (i % 2), 192 + 92 * (i / 2), 186, 85);
            options[i] = tile;
            outlines[i] = button(tile, chosen ? TINT : TILE, 27, option == i, () -> {
                option = index % 4;
                model.toggle(index);
                checkIn();
            });
            tile.setSelected(chosen);
            tile.setContentDescription(OPTIONS[index]);
            icon(tile, ICONS[index], 93, 25, 36, phases ? 0 : color);
            text(tile, OPTIONS[index], 93, 61, 28, color, bold, 183, 37);
            if (chosen) text(tile, "✓", 161, 24, 27, PINK, bold, 32, 36);
        }
        ImageView cancel = icon(check, R.drawable.ic_close, 153, 369, 72, INK);
        cancel.setPadding(px(13), px(13), px(13), px(13));
        cancel.setContentDescription("Cancel check-in");
        button(cancel, 0xff30292f, 36, false, () -> {
            model.cancel();
            checkIn();
            pager.goTo(0);
        });
        TextView save = text(check, "Save", 268, 369, 32, ON, bold, 130, 72);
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
        for (int i = 0; i < names.length; i++) {
            View dot = new View(this);
            dot.setBackground(shape(plan == i ? PINK : 0xff443a43, 9));
            place(care, dot, 193 + 32 * i, 28, 18, 18);
        }
        int delta = plan == 0 ? 0 : 20;
        icon(care, icons[plan], 225, 83 + delta, 68, done ? SAGE : 0xffc6bdf2);
        enter(text(care, names[plan], 225, 155 + delta, 54, INK, serif, 425, 72), dir, 21);
        label(care, notes[plan], 211 + delta, 31, PINK);
        if (plan == 0) {
            for (int i = 0; i < 7; i++) {
                boolean missed = i == 2;
                boolean marked = i < 5 || (i == 5 && done);
                String value = missed ? "×" : marked ? "✓" : String.valueOf(17 + i);
                TextView dose = text(care, value, 63 + i * 54, 273, 26, missed ? PINK : marked ? SAGE : INK,
                        bold, 50, 50);
                GradientDrawable bg = shape(missed ? TINT : marked ? GREEN : TILE, 18);
                if (i == 5) bg.setStroke(px(1), PINK);
                dose.setBackground(bg);
            }
        }
        String value = plan != 0 ? "View date" : done ? "Undo taken" : "Mark taken";
        if (value.contentEquals(careLabel.getText())) return;
        boolean animate = careLabel.length() > 0 && android.animation.ValueAnimator.areAnimatorsEnabled();
        careLabel.animate().cancel();
        careButton.setColor(done ? GREEN : PINK);
        careLabel.setTextColor(done ? SAGE : ON);
        careLabel.setText(value);
        careLabel.setTranslationY(animate ? px(5) : 0);
        careLabel.setAlpha(animate ? .35f : 1f);
        if (animate) careLabel.animate().alpha(1).translationY(0).setDuration(160).start();
    }

    private void performCareAction() {
        if (plan == 0) {
            pager.commitAfterTap(() -> {
                model.taken = !model.taken;
                care(0);
                stats(0);
            });
        } else {
            select(plan == 1 ? 27 : 35);
            pager.goTo(0);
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
                    active ? PINK : MUTED, bold, 54, 36);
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
        action(history, "View", 349, 136, () -> {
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
            case 1: turnOption(step); break;
            case 2: plan = Math.floorMod(plan + step, 3); care(step); break;
            case 3: cycle = Math.floorMod(cycle + step, CURRENT); history(step); break;
        }
        return true;
    }
}
