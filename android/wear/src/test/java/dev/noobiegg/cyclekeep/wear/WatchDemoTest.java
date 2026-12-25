package dev.noobiegg.cyclekeep.wear;

import org.junit.Test;
import static org.junit.Assert.*;

public class WatchDemoTest {
    private final WatchDemo demo = new WatchDemo();

    @Test public void studioDefaults() {
        assertEquals("Today · 22 Dec", demo.heading());
        assertEquals(16, demo.day - demo.start + 1);
        assertEquals(3, demo.phase(demo.day));
        assertEquals(5, demo.count(true));
        assertEquals(11, demo.count(false));
        assertEquals("Pill · 09:00", demo.info());
        demo.taken = true;
        assertEquals("Pill · Taken", demo.info());
    }

    @Test public void changesAreDraftsUntilSavedAndPhasesAreExclusive() {
        demo.toggle(0);
        demo.toggle(5);
        demo.cancel();
        assertEquals(0, demo.draft);
        demo.toggle(1);
        demo.toggle(5);
        demo.toggle(6);
        demo.save();
        assertEquals(2 | (1 << 6), demo.entry(22));
        assertEquals(2, demo.phase(22));
        assertEquals(-1, demo.phase(23));
        demo.select(23);
        demo.toggle(2);
        demo.save();
        assertEquals(0, demo.entry(23));
    }

    @Test public void historyAndCareOpenDatesOutsideCurrentCycle() {
        demo.select(demo.startOf(5));
        assertEquals("9 Nov", demo.date(demo.day));
        assertEquals("6 Dec", demo.date(demo.day + demo.length - 1));
        demo.select(35);
        assertEquals("4 Jan", demo.date(demo.day));
        assertEquals("Est. period", demo.next());
        assertEquals(31, demo.length);
    }
}
