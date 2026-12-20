package dev.watashi.tui4j.cmd;

import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.msg.NoopMsg;
import dev.watashi.tui4j.msg.TickMsg;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.function.Supplier;

/**
 * A declarative description of side effects.
 *
 * <p>Commands are values. Update functions return them instead of performing
 * work; the runtime interprets them on worker threads, timers or the message
 * queue. This keeps {@code update} pure and renderable/testable without a
 * terminal.
 *
 * <p>Factories never return {@code null}: an empty command is
 * {@link #none()}, and {@code null} elements passed to {@link #batch} or
 * {@link #sequence} are ignored.
 */
public sealed interface Cmd permits Cmd.None, Cmd.Fn, Cmd.Attempt, Cmd.Run,
        Cmd.Batch, Cmd.Sequence, Cmd.Tick, Cmd.Quit {

    /**
     * Returns the no-op command.
     *
     * @return a command that does nothing
     */
    static Cmd none() {
        return None.INSTANCE;
    }

    /**
     * Runs {@code fn} on a worker thread and queues its message.
     *
     * <p>A {@code null} result becomes {@link NoopMsg}, which the runtime
     * ignores. Any thrown exception becomes a
     * {@link dev.watashi.tui4j.msg.CmdFailedMsg}.
     *
     * @param fn message-producing work
     * @return the command
     */
    static Cmd of(final Supplier<? extends Msg> fn) {
        return new Fn(Objects.requireNonNull(fn, "fn"));
    }

    /**
     * Like {@link #of(Supplier)} but allows checked exceptions.
     *
     * @param fn message-producing work
     * @return the command
     */
    static Cmd attempt(final Callable<? extends Msg> fn) {
        return new Attempt(Objects.requireNonNull(fn, "fn"));
    }

    /**
     * Runs {@code task} on a worker thread and ignores its result.
     *
     * <p>On completion a {@link NoopMsg} is produced internally so that a
     * sequence knows the task has finished. Exceptions become a
     * {@link dev.watashi.tui4j.msg.CmdFailedMsg}.
     *
     * @param task work to run
     * @return the command
     */
    static Cmd run(final Runnable task) {
        return new Run(Objects.requireNonNull(task, "task"));
    }

    /**
     * Runs all commands concurrently. Results are queued as they finish.
     *
     * @param cmds commands to run; {@code null} and no-op entries are ignored
     * @return the batch command, or {@link #none()} when there is nothing to run
     */
    static Cmd batch(final Cmd... cmds) {
        Objects.requireNonNull(cmds, "cmds");
        return batch(java.util.Arrays.asList(cmds));
    }

    /**
     * Runs all commands concurrently. Results are queued as they finish.
     *
     * @param cmds commands to run; {@code null} and no-op entries are ignored
     * @return the batch command, or {@link #none()} when there is nothing to run
     */
    static Cmd batch(final List<Cmd> cmds) {
        Objects.requireNonNull(cmds, "cmds");
        final List<Cmd> active = active(cmds);
        return switch (active.size()) {
            case 0 -> none();
            case 1 -> active.get(0);
            default -> new Batch(List.copyOf(active));
        };
    }

    /**
     * Runs commands one at a time, in order.
     *
     * <p>Each child is started only after the previous child produced its
     * message or failed. A {@code quit} anywhere in the sequence stops it.
     *
     * @param cmds commands to run; {@code null} and no-op entries are ignored
     * @return the sequence command, or {@link #none()} when there is nothing to run
     */
    static Cmd sequence(final Cmd... cmds) {
        Objects.requireNonNull(cmds, "cmds");
        return sequence(java.util.Arrays.asList(cmds));
    }

    /**
     * Runs commands one at a time, in order.
     *
     * <p>Each child is started only after the previous child produced its
     * message or failed. A {@code quit} anywhere in the sequence stops it.
     *
     * @param cmds commands to run; {@code null} and no-op entries are ignored
     * @return the sequence command, or {@link #none()} when there is nothing to run
     */
    static Cmd sequence(final List<Cmd> cmds) {
        Objects.requireNonNull(cmds, "cmds");
        final List<Cmd> active = active(cmds);
        return switch (active.size()) {
            case 0 -> none();
            case 1 -> active.get(0);
            default -> new Sequence(List.copyOf(active));
        };
    }

    /**
     * Fires {@code new TickMsg(tag)} after {@code after}.
     *
     * <p>Ticks are one-shot. Applications reschedule from {@code update}.
     *
     * @param after delay; negative values are treated as zero
     * @param tag   tag carried by the resulting {@link TickMsg}
     * @return the timer command
     */
    static Cmd tick(final Duration after, final String tag) {
        Objects.requireNonNull(tag, "tag");
        return tick(after, () -> new TickMsg(tag));
    }

    /**
     * Fires the message produced by {@code fn} after {@code after}.
     *
     * @param after delay; negative values are treated as zero
     * @param fn    produces the message when the timer fires
     * @return the timer command
     */
    static Cmd tick(final Duration after, final Supplier<? extends Msg> fn) {
        return new Tick(Objects.requireNonNull(after, "after"), Objects.requireNonNull(fn, "fn"));
    }

    /**
     * Stops the program without calling {@code update}.
     *
     * @return the quit command
     */
    static Cmd quit() {
        return Quit.INSTANCE;
    }

    private static List<Cmd> active(final List<Cmd> cmds) {
        final List<Cmd> result = new ArrayList<>(cmds.size());
        for (final Cmd cmd : cmds) {
            if (cmd != null && !(cmd instanceof None)) {
                result.add(cmd);
            }
        }
        return result;
    }

    /**
     * The no-op command. Prefer {@link Cmd#none()}.
     */
    record None() implements Cmd {
        private static final None INSTANCE = new None();
    }

    /**
     * Runs a supplier on a worker thread.
     *
     * @param fn message-producing supplier
     */
    record Fn(Supplier<? extends Msg> fn) implements Cmd {
        /**
         * Validates and normalizes the components.
         *
         * @param fn message-producing supplier
         */
        public Fn {
            Objects.requireNonNull(fn, "fn");
        }
    }

    /**
     * Runs a callable on a worker thread.
     *
     * @param fn message-producing callable
     */
    record Attempt(Callable<? extends Msg> fn) implements Cmd {
        /**
         * Validates and normalizes the components.
         *
         * @param fn message-producing callable
         */
        public Attempt {
            Objects.requireNonNull(fn, "fn");
        }
    }

    /**
     * Runs a fire-and-forget task on a worker thread.
     *
     * @param task work to run
     */
    record Run(Runnable task) implements Cmd {
        /**
         * Validates and normalizes the components.
         *
         * @param task work to run
         */
        public Run {
            Objects.requireNonNull(task, "task");
        }
    }

    /**
     * Runs child commands concurrently.
     *
     * @param cmds active child commands
     */
    record Batch(List<Cmd> cmds) implements Cmd {
        /**
         * Validates and normalizes the components.
         *
         * @param cmds active child commands
         */
        public Batch {
            cmds = List.copyOf(Objects.requireNonNull(cmds, "cmds"));
        }
    }

    /**
     * Runs child commands one at a time in order.
     *
     * @param cmds active child commands
     */
    record Sequence(List<Cmd> cmds) implements Cmd {
        /**
         * Validates and normalizes the components.
         *
         * @param cmds active child commands
         */
        public Sequence {
            cmds = List.copyOf(Objects.requireNonNull(cmds, "cmds"));
        }
    }

    /**
     * Fires a message after a delay.
     *
     * @param after delay; negative values are treated as zero
     * @param msg   supplies the message when the timer fires
     */
    record Tick(Duration after, Supplier<? extends Msg> msg) implements Cmd {
        /**
         * Validates and normalizes the components.
         *
         * @param after delay; negative values are treated as zero
         * @param msg supplies the message when the timer fires
         */
        public Tick {
            Objects.requireNonNull(after, "after");
            Objects.requireNonNull(msg, "msg");
            if (after.isNegative()) {
                after = Duration.ZERO;
            }
        }
    }

    /**
     * Terminates the program. Prefer {@link Cmd#quit()}.
     */
    record Quit() implements Cmd {
        private static final Quit INSTANCE = new Quit();
    }
}
