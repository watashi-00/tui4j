package dev.watashi.tui4j.runtime;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ManualSchedulerTest {

    @Test
    void runsTasksInDueTimeThenSubmissionOrder() {
        final ManualScheduler scheduler = new ManualScheduler();
        final List<String> order = new ArrayList<>();
        scheduler.schedule(Duration.ofMillis(20), () -> order.add("b"));
        scheduler.schedule(Duration.ofMillis(10), () -> order.add("a1"));
        scheduler.schedule(Duration.ofMillis(10), () -> order.add("a2"));
        scheduler.schedule(Duration.ofMillis(0), () -> order.add("now"));

        assertEquals(1, scheduler.advance(Duration.ZERO), "only the zero-delay task is due at time zero");
        assertEquals(2, scheduler.advance(Duration.ofMillis(10)));
        assertEquals(1, scheduler.advance(Duration.ofMillis(10)));
        assertEquals(List.of("now", "a1", "a2", "b"), order);
        assertEquals(0, scheduler.pendingCount());
    }

    @Test
    void cancelledTasksNeverRun() {
        final ManualScheduler scheduler = new ManualScheduler();
        final AtomicInteger runs = new AtomicInteger();
        final Cancellable handle = scheduler.schedule(Duration.ofMillis(5), runs::incrementAndGet);
        assertEquals(1, scheduler.pendingCount());
        handle.cancel();
        handle.cancel();
        assertEquals(0, scheduler.pendingCount());
        assertEquals(0, scheduler.advance(Duration.ofMillis(10)));
        assertEquals(0, runs.get());
    }

    @Test
    void zeroAdvanceRunsDueTasks() {
        final ManualScheduler scheduler = new ManualScheduler();
        final AtomicInteger runs = new AtomicInteger();
        scheduler.schedule(Duration.ZERO, runs::incrementAndGet);
        assertEquals(1, scheduler.advance(Duration.ZERO));
        assertEquals(1, runs.get());
    }

    @Test
    void tasksScheduledWhileAdvancingArePickedUpWhenDue() {
        final ManualScheduler scheduler = new ManualScheduler();
        final List<String> order = new ArrayList<>();
        scheduler.schedule(Duration.ofMillis(5), () -> {
            order.add("first");
            scheduler.schedule(Duration.ZERO, () -> order.add("immediate"));
            scheduler.schedule(Duration.ofMillis(10), () -> order.add("late"));
        });
        assertEquals(2, scheduler.advance(Duration.ofMillis(5)));
        assertEquals(List.of("first", "immediate"), order);
        assertEquals(1, scheduler.pendingCount());
        assertEquals(1, scheduler.advance(Duration.ofMillis(10)));
        assertEquals(List.of("first", "immediate", "late"), order);
    }

    @Test
    void advanceWithoutArgumentMovesClockToNextTask() {
        final ManualScheduler scheduler = new ManualScheduler();
        final List<String> order = new ArrayList<>();
        scheduler.schedule(Duration.ofMillis(30), () -> order.add("late"));
        scheduler.schedule(Duration.ofMillis(10), () -> order.add("early"));
        assertEquals(1, scheduler.advance());
        assertEquals(Duration.ofMillis(10).toNanos(), scheduler.nowNanos());
        assertEquals(1, scheduler.advance());
        assertEquals(Duration.ofMillis(30).toNanos(), scheduler.nowNanos());
        assertEquals(0, scheduler.advance());
        assertEquals(List.of("early", "late"), order);
    }

    @Test
    void negativeDelayIsTreatedAsZero() {
        final ManualScheduler scheduler = new ManualScheduler();
        final AtomicInteger runs = new AtomicInteger();
        scheduler.schedule(Duration.ofMillis(-5), runs::incrementAndGet);
        assertEquals(1, scheduler.advance(Duration.ZERO));
        assertEquals(1, runs.get());
    }

    @Test
    void advancingNegativeTimeIsRejected() {
        final ManualScheduler scheduler = new ManualScheduler();
        assertThrows(IllegalArgumentException.class, () -> scheduler.advance(Duration.ofMillis(-1)));
    }

    @Test
    void failingTaskDoesNotStopOtherTasks() {
        final ManualScheduler scheduler = new ManualScheduler();
        final AtomicBoolean secondRan = new AtomicBoolean();
        scheduler.schedule(Duration.ZERO, () -> {
            throw new IllegalStateException("boom");
        });
        scheduler.schedule(Duration.ZERO, () -> secondRan.set(true));
        assertEquals(2, scheduler.advance(Duration.ZERO));
        assertTrue(secondRan.get());
    }

    @Test
    void closedSchedulerDropsTasksAndReturnsNoOpHandle() {
        final ManualScheduler scheduler = new ManualScheduler();
        final AtomicInteger runs = new AtomicInteger();
        scheduler.schedule(Duration.ofMillis(1), runs::incrementAndGet);
        scheduler.close();
        assertEquals(0, scheduler.pendingCount());
        final Cancellable handle = scheduler.schedule(Duration.ZERO, runs::incrementAndGet);
        handle.cancel();
        assertEquals(0, scheduler.advance(Duration.ofSeconds(1)));
        assertEquals(0, runs.get());
    }

    @Test
    void cancellingDoesNotAffectOtherTasks() {
        final ManualScheduler scheduler = new ManualScheduler();
        final AtomicInteger first = new AtomicInteger();
        final AtomicInteger second = new AtomicInteger();
        final Cancellable h1 = scheduler.schedule(Duration.ofMillis(5), first::incrementAndGet);
        scheduler.schedule(Duration.ofMillis(5), second::incrementAndGet);
        h1.cancel();
        assertEquals(1, scheduler.pendingCount());
        assertEquals(1, scheduler.advance(Duration.ofMillis(5)));
        assertEquals(0, first.get());
        assertEquals(1, second.get());
        assertFalse(first.get() > 0);
    }
}
