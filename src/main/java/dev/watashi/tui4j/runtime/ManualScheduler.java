package dev.watashi.tui4j.runtime;

import java.time.Duration;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * A deterministic {@link Scheduler} driven by a virtual clock.
 *
 * <p>Tasks run only when a test calls {@link #advance(Duration)} or
 * {@link #advance()}. This removes timing flakiness from event-loop tests:
 * ticks fire exactly when the test decides.
 */
public final class ManualScheduler implements Scheduler {

    private final PriorityQueue<Task> queue = new PriorityQueue<>();
    private long nowNanos;
    private long sequence;
    private boolean closed;

    /**
     * Creates a scheduler with the virtual clock at zero.
     */
    public ManualScheduler() {
    }

    @Override
    public Cancellable schedule(final Duration delay, final Runnable task) {
        Objects.requireNonNull(delay, "delay");
        Objects.requireNonNull(task, "task");
        final Task entry;
        synchronized (this) {
            if (closed) {
                return Cancellable.NONE;
            }
            final long due = saturatingAdd(nowNanos, nanos(delay));
            entry = new Task(due, sequence++, task);
            queue.add(entry);
        }
        return () -> entry.cancel();
    }

    /**
     * Advances the virtual clock by {@code delta} and runs every task that
     * becomes due, in due-time and scheduling order.
     *
     * <p>Tasks scheduled by a running task are picked up in the same call when
     * they are due at or before the new clock value.
     *
     * @param delta non-negative amount to advance
     * @return the number of tasks run
     */
    public int advance(final Duration delta) {
        Objects.requireNonNull(delta, "delta");
        if (delta.isNegative()) {
            throw new IllegalArgumentException("delta must not be negative");
        }
        synchronized (this) {
            nowNanos = saturatingAdd(nowNanos, nanos(delta));
        }
        return runDue();
    }

    /**
     * Advances the virtual clock to the next scheduled task and runs it.
     *
     * @return the number of tasks run (0 when nothing is scheduled)
     */
    public int advance() {
        final long nextDue;
        synchronized (this) {
            final Task next = firstLive();
            if (next == null) {
                return 0;
            }
            nextDue = next.dueNanos;
            if (nextDue > nowNanos) {
                nowNanos = nextDue;
            }
        }
        return runDue();
    }

    /**
     * Returns the virtual clock value in nanoseconds.
     *
     * @return elapsed virtual time
     */
    public synchronized long nowNanos() {
        return nowNanos;
    }

    /**
     * Returns the number of tasks waiting to run, excluding cancelled tasks.
     *
     * @return pending task count
     */
    public synchronized int pendingCount() {
        int count = 0;
        for (final Task task : queue) {
            if (!task.cancelled) {
                count++;
            }
        }
        return count;
    }

    @Override
    public void close() {
        synchronized (this) {
            closed = true;
            for (final Task task : queue) {
                task.cancelled = true;
            }
            queue.clear();
        }
    }

    private int runDue() {
        int ran = 0;
        while (true) {
            final Task task;
            synchronized (this) {
                task = firstLive();
                if (task == null || task.dueNanos > nowNanos) {
                    return ran;
                }
                queue.remove(task);
            }
            if (task.cancelled) {
                continue;
            }
            try {
                task.runnable.run();
            } catch (final Throwable ignored) {
                // A failing task must not prevent the remaining tasks from running.
            }
            ran++;
        }
    }

    private Task firstLive() {
        while (!queue.isEmpty() && queue.peek().cancelled) {
            queue.poll();
        }
        return queue.peek();
    }

    private static long nanos(final Duration delay) {
        if (delay.isNegative()) {
            return 0L;
        }
        try {
            return delay.toNanos();
        } catch (final ArithmeticException e) {
            return Long.MAX_VALUE;
        }
    }

    private static long saturatingAdd(final long a, final long b) {
        final long sum = a + b;
        return ((a ^ sum) & (b ^ sum)) < 0 ? Long.MAX_VALUE : sum;
    }

    private static final class Task implements Comparable<Task> {
        private final long dueNanos;
        private final long order;
        private final Runnable runnable;
        private volatile boolean cancelled;

        private Task(final long dueNanos, final long order, final Runnable runnable) {
            this.dueNanos = dueNanos;
            this.order = order;
            this.runnable = runnable;
        }

        private void cancel() {
            cancelled = true;
        }

        @Override
        public int compareTo(final Task other) {
            final int byDue = Long.compare(dueNanos, other.dueNanos);
            return byDue != 0 ? byDue : Long.compare(order, other.order);
        }
    }
}
