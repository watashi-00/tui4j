package dev.watashi.tui4j.runtime;

/**
 * A handle that cancels a scheduled task.
 */
@FunctionalInterface
public interface Cancellable {

    /** A handle that does nothing, used when a task already fired. */
    Cancellable NONE = () -> {
    };

    /**
     * Cancels the associated task. Calling cancel more than once is harmless.
     */
    void cancel();
}
