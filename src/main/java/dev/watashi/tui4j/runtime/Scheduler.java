package dev.watashi.tui4j.runtime;

import java.time.Duration;

/**
 * Schedules delayed tasks for ticks and the escape-key timeout.
 *
 * <p>Production code uses {@link SystemScheduler}; tests use
 * {@link ManualScheduler} to advance time deterministically.
 */
public interface Scheduler extends AutoCloseable {

    /**
     * Schedules {@code task} to run after {@code delay}.
     *
     * <p>Negative delays are treated as zero. If the scheduler is already
     * closed the task is dropped and {@link Cancellable#NONE} is returned.
     *
     * @param delay time to wait before running the task
     * @param task  work to run
     * @return a handle that cancels the task before it runs
     */
    Cancellable schedule(Duration delay, Runnable task);

    /**
     * Releases scheduler resources. The default implementation does nothing.
     */
    @Override
    default void close() {
    }
}
