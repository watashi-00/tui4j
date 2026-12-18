package dev.watashi.tui4j.runtime;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * A {@link Scheduler} backed by a single daemon thread.
 *
 * <p>The daemon thread does not keep the JVM alive on its own. Close the
 * scheduler to release it deterministically.
 */
public final class SystemScheduler implements Scheduler {

    private final ScheduledExecutorService executor;
    private volatile boolean closed;

    /**
     * Creates a scheduler with its own daemon thread named
     * {@code "tui4j-scheduler"}.
     */
    public SystemScheduler() {
        this.executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            final Thread thread = new Thread(runnable, "tui4j-scheduler");
            thread.setDaemon(true);
            return thread;
        });
    }

    @Override
    public Cancellable schedule(final Duration delay, final Runnable task) {
        Objects.requireNonNull(delay, "delay");
        Objects.requireNonNull(task, "task");
        if (closed) {
            return Cancellable.NONE;
        }
        final long nanos = nanos(delay);
        try {
            final var future = executor.schedule(() -> {
                try {
                    task.run();
                } catch (final Throwable ignored) {
                    // A scheduled task must never kill the scheduler thread.
                }
            }, nanos, TimeUnit.NANOSECONDS);
            return () -> future.cancel(false);
        } catch (final java.util.concurrent.RejectedExecutionException e) {
            return Cancellable.NONE;
        }
    }

    @Override
    public void close() {
        closed = true;
        executor.shutdownNow();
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
}
