// SPDX-License-Identifier: MIT OR Apache-2.0
package dev.noobiegg.cyclekeep.wear;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Same synthetic calendar as the design studio. Day 1 is 1 December 2026. */
final class WatchDemo {
    static final int TODAY = 22;
    static final int[] LENGTHS = {28, 30, 27, 29, 26, 28, 28};
    static final int CURRENT = LENGTHS.length - 1;
    static final String[] OPTIONS = {"Bleeding", "Cramps", "Headache", "Tired",
            "Period", "Follicular", "Ovulation", "Luteal"};
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.UK);
    private static final DateTimeFormatter WEEK = DateTimeFormatter.ofPattern("EEE", Locale.UK);
    private static final LocalDate BASE = LocalDate.of(2026, 11, 30);
    // Low four bits store independent symptoms, high four one explicit phase.
    private final Map<Integer, Integer> logs = new HashMap<>();
    private final int[] starts = new int[LENGTHS.length];
    boolean taken;
    int day = TODAY;
    int draft;
    int start, length, cycle;

    WatchDemo() {
        int[] periods = {5, 4, 5, 5, 4, 5, 5};
        int end = 35;
        for (int i = CURRENT; i >= 0; i--) {
            starts[i] = end -= LENGTHS[i];
            for (int j = 0; j < periods[i]; j++) logs.put(end + j, 1);
            int[] offsets = {0, periods[i], i == CURRENT ? 12 : 13, i == CURRENT ? 13 : 14};
            for (int j = 0; j < offsets.length; j++) mark(end + offsets[j], j + 4);
        }
        for (int n : new int[]{18, -28, -102}) mark(n, 1);
        for (int n : new int[]{14, -11, -42}) mark(n, 2);
        for (int n : new int[]{21, -8, -58}) mark(n, 3);
        select(TODAY);
    }

    private void mark(int n, int option) { logs.put(n, entry(n) | (1 << option)); }
    int entry(int n) { return logs.getOrDefault(n, 0); }
    int startOf(int index) { return starts[index]; }
    String date(int n) { return BASE.plusDays(n).format(SHORT); }
    String heading() { return (day == TODAY ? "Today" : BASE.plusDays(day).format(WEEK)) + " · " + date(day); }

    void select(int n) {
        day = n;
        cancel();
        for (cycle = CURRENT; cycle >= 0; cycle--) {
            if (n >= starts[cycle] && n < starts[cycle] + LENGTHS[cycle]) {
                start = starts[cycle];
                length = LENGTHS[cycle];
                return;
            }
        }
        LocalDate d = BASE.plusDays(n);
        start = n - d.getDayOfMonth() + 1;
        length = d.lengthOfMonth();
    }

    void toggle(int option) {
        if (day > TODAY) return;
        int bit = 1 << option;
        if (option >= 4 && (draft & bit) == 0) draft &= 15;
        draft ^= bit;
    }

    void cancel() { draft = entry(day); }
    void save() { if (day <= TODAY) logs.put(day, draft); }

    int phase(int n) {
        if (n > TODAY) return -1;
        for (int d = n; d >= starts[0]; d--) {
            int bits = entry(d) >> 4;
            if (bits != 0) return Integer.numberOfTrailingZeros(bits);
        }
        return -1;
    }

    int count(boolean bleeding) {
        int total = 0;
        for (int n = start; n < start + length; n++)
            if (bleeding ? (entry(n) & 1) != 0 : logs.containsKey(n)) total++;
        return total;
    }

    String next() {
        if (cycle == CURRENT) return "Next ≈ 4 Jan";
        if (cycle >= 0) return "From " + date(start);
        if (day >= 35 && day <= 39) return "Est. period";
        return BASE.plusDays(day).getMonth().getDisplayName(java.time.format.TextStyle.FULL, Locale.UK);
    }

    String info() {
        if ((entry(day) & 1) != 0) return "Bleeding logged";
        if (day == 27) return "Visit · 10:30";
        if (day >= 17 && day <= 50) {
            String status = day == 19 ? "Skipped" : day < TODAY || (day == TODAY && taken) ? "Taken" : "09:00";
            return "Pill · " + status;
        }
        return count(false) + " days logged";
    }
}
