package dev.watashi.tui4j;

import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.runtime.EventLoop;
import dev.watashi.tui4j.runtime.Scheduler;
import dev.watashi.tui4j.runtime.SystemScheduler;
import dev.watashi.tui4j.terminal.JLineTerminal;
import dev.watashi.tui4j.terminal.Terminal;

import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Wires an {@link App} to a terminal and runs the event loop.
 *
 * <pre>{@code
 * Program.start(new Counter());
 * }</pre>
 *
 * <p>By default the program opens the system terminal via JLine, enters raw
 * mode and the alternate screen, and restores everything on exit. Tests inject
 * a {@link dev.watashi.tui4j.terminal.VirtualTerminal} and a
 * {@link dev.watashi.tui4j.runtime.ManualScheduler} through {@link #builder}.
 *
 * <p>The terminal passed to the builder (or opened by {@code run()}) is closed
 * when {@code run()} returns or throws.
 *
 * @param <M> model type
 */
public final class Program<M> {

    private final App<M> app;
    private final EventLoop.Options options;
    private final Terminal terminal;
    private final Scheduler scheduler;
    private final BlockingQueue<Msg> externalQueue = new LinkedBlockingQueue<>();

    private Program(final Builder<M> builder) {
        this.app = builder.app;
        this.terminal = builder.terminal;
        this.scheduler = builder.scheduler;
        this.options = new EventLoop.Options(
                builder.altScreen,
                builder.mouse,
                builder.fps,
                builder.title,
                builder.disableBracketedPaste,
                builder.nonInteractive);
    }

    /**
     * Creates a program with default options for {@code app}.
     *
     * @param app application to run
     * @param <M> model type
     * @return a new program
     */
    public static <M> Program<M> of(final App<M> app) {
        return builder(app).build();
    }

    /**
     * Returns a builder for configuring the program.
     *
     * @param app application to run
     * @param <M> model type
     * @return a new builder
     */
    public static <M> Builder<M> builder(final App<M> app) {
        return new Builder<>(app);
    }

    /**
     * Runs {@code app} with default options on the system terminal.
     *
     * @param app application to run
     * @param <M> model type
     * @return the final model
     * @throws TuiException if the terminal cannot be opened or application
     *                      code fails
     */
    public static <M> M start(final App<M> app) {
        return of(app).run();
    }

    /**
     * Runs the program to completion and returns the final model.
     *
     * @return final model
     * @throws TuiException if the terminal cannot be opened, non-interactive
     *                      {@link NonInteractive#FAIL} is configured, or
     *                      {@code init}/{@code update}/{@code view} throws
     */
    public M run() {
        final Terminal activeTerminal = terminal != null ? terminal : JLineTerminal.system();
        final boolean ownedScheduler = scheduler == null;
        final Scheduler activeScheduler = ownedScheduler ? new SystemScheduler() : scheduler;
        try {
            return EventLoop.run(app, options, activeTerminal, activeScheduler, externalQueue);
        } finally {
            if (ownedScheduler) {
                try {
                    activeScheduler.close();
                } catch (final RuntimeException ignored) {
                    // Best effort.
                }
            }
            try {
                activeTerminal.close();
            } catch (final RuntimeException ignored) {
                // EventLoop already restored and closed it; this covers early failures.
            }
        }
    }

    /**
     * Injects a message into the running program from any thread, for
     * example to surface external events (a message bus, a log stream, a
     * background job) in {@code update}. Messages sent before {@link #run()}
     * starts are queued and delivered in order once the loop starts;
     * messages sent after it returns are queued but never delivered.
     *
     * @param msg message to deliver to {@code update}
     */
    public void send(final Msg msg) {
        externalQueue.offer(Objects.requireNonNull(msg, "msg"));
    }

    /**
     * Configures a {@link Program}.
     *
     * @param <M> model type
     */
    public static final class Builder<M> {

        private final App<M> app;
        private boolean altScreen = true;
        private boolean mouse;
        private int fps = 60;
        private String title;
        private boolean disableBracketedPaste;
        private NonInteractive nonInteractive = NonInteractive.PRINT;
        private Terminal terminal;
        private Scheduler scheduler;

        private Builder(final App<M> app) {
            this.app = Objects.requireNonNull(app, "app");
        }

        /**
         * Enables or disables the alternate screen buffer (default true).
         *
         * <p>With {@code false} the user's scrollback is preserved and the
         * final view stays on screen.
         *
         * @param on whether to use the alternate screen
         * @return this builder
         */
        public Builder<M> altScreen(final boolean on) {
            this.altScreen = on;
            return this;
        }

        /**
         * Enables or disables SGR mouse reporting (default false).
         *
         * @param on whether to request mouse events
         * @return this builder
         */
        public Builder<M> mouse(final boolean on) {
            this.mouse = on;
            return this;
        }

        /**
         * Sets the maximum frame rate, clamped to 1..120 (default 60).
         *
         * @param fps target frames per second
         * @return this builder
         */
        public Builder<M> fps(final int fps) {
            this.fps = Math.max(1, Math.min(120, fps));
            return this;
        }

        /**
         * Sets the terminal window title, written with OSC 2 at startup.
         *
         * @param title window title, or {@code null} for none
         * @return this builder
         */
        public Builder<M> title(final String title) {
            this.title = title;
            return this;
        }

        /**
         * Disables bracketed paste mode (default false, paste is enabled).
         *
         * @param disable whether to disable bracketed paste
         * @return this builder
         */
        public Builder<M> disableBracketedPaste(final boolean disable) {
            this.disableBracketedPaste = disable;
            return this;
        }

        /**
         * Sets the behavior when the terminal is not interactive (default
         * {@link NonInteractive#PRINT}).
         *
         * @param mode non-interactive mode
         * @return this builder
         */
        public Builder<M> nonInteractive(final NonInteractive mode) {
            this.nonInteractive = Objects.requireNonNull(mode, "mode");
            return this;
        }

        /**
         * Supplies the terminal instead of opening JLine. The program takes
         * ownership and closes it when {@code run()} finishes.
         *
         * @param terminal terminal to use
         * @return this builder
         */
        public Builder<M> terminal(final Terminal terminal) {
            this.terminal = Objects.requireNonNull(terminal, "terminal");
            return this;
        }

        /**
         * Supplies the timer source instead of creating a
         * {@link SystemScheduler}. An injected scheduler is not closed by the
         * program.
         *
         * @param scheduler scheduler for ticks and escape timeouts
         * @return this builder
         */
        public Builder<M> scheduler(final Scheduler scheduler) {
            this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
            return this;
        }

        /**
         * Builds the program.
         *
         * @return the configured program
         */
        public Program<M> build() {
            return new Program<>(this);
        }
    }
}
