package dev.watashi.tui4j.runtime;

import dev.watashi.tui4j.App;
import dev.watashi.tui4j.NonInteractive;
import dev.watashi.tui4j.Step;
import dev.watashi.tui4j.TuiException;
import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.input.KeyDecoder;
import dev.watashi.tui4j.msg.CmdFailedMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.msg.NoopMsg;
import dev.watashi.tui4j.msg.QuitMsg;
import dev.watashi.tui4j.msg.WindowSizeMsg;
import dev.watashi.tui4j.render.Renderer;
import dev.watashi.tui4j.terminal.InputSource;
import dev.watashi.tui4j.terminal.Size;
import dev.watashi.tui4j.terminal.Terminal;
import dev.watashi.tui4j.terminal.TerminalMode;
import dev.watashi.tui4j.view.View;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Runs an {@link App} against a {@link Terminal}.
 *
 * <p>The event loop owns the UI thread: {@code init}, {@code update} and
 * {@code view} are invoked only on the thread that calls {@link #run}. Input,
 * commands, ticks and resize notifications are marshalled onto an unbounded
 * message queue. Rendering is throttled to the configured frame rate and
 * messages that are already queued are processed before the next frame.
 *
 * <p>The terminal is restored and closed before {@code run} returns or throws.
 */
public final class EventLoop {

    private static final String ENTER_ALT_SCREEN = "\u001b[?1049h";
    private static final String LEAVE_ALT_SCREEN = "\u001b[?1049l";
    private static final String HIDE_CURSOR = "\u001b[?25l";
    private static final String SHOW_CURSOR = "\u001b[?25h";
    private static final String PASTE_ON = "\u001b[?2004h";
    private static final String PASTE_OFF = "\u001b[?2004l";
    private static final String MOUSE_ON = "\u001b[?1000h\u001b[?1006h";
    private static final String MOUSE_OFF = "\u001b[?1000l\u001b[?1006l";
    private static final String CLEAR_SCREEN = "\u001b[2J\u001b[H";
    private static final String RESET_STYLE = "\u001b[0m";
    private static final long RESIZE_POLL_MILLIS = 250L;
    private static final long INPUT_JOIN_MILLIS = 500L;

    private EventLoop() {
    }

    /**
     * Runtime options assembled by {@code Program.Builder}.
     *
     * @param altScreen            use the alternate screen buffer
     * @param mouse                enable SGR mouse reporting
     * @param fps                  maximum frames per second, clamped to 1..120
     * @param title                window title, or {@code null} for none
     * @param disableBracketedPaste disable bracketed paste mode
     * @param nonInteractive       behavior when the terminal is not interactive
     */
    public record Options(boolean altScreen, boolean mouse, int fps, String title,
                          boolean disableBracketedPaste, NonInteractive nonInteractive) {

        /**
         * Validates and normalizes the components.
         *
         * @param altScreen use the alternate screen buffer
         * @param mouse enable SGR mouse reporting
         * @param fps maximum frames per second, clamped to 1..120
         * @param title window title, or {@code null} for none
         * @param disableBracketedPaste disable bracketed paste mode
         * @param nonInteractive behavior when the terminal is not interactive
         */
        public Options {
            fps = Math.max(1, Math.min(120, fps));
            nonInteractive = nonInteractive == null ? NonInteractive.PRINT : nonInteractive;
        }

        /**
         * Returns the minimum time between rendered frames in nanoseconds.
         *
         * @return frame interval
         */
        public long frameIntervalNanos() {
            return 1_000_000_000L / fps;
        }
    }

    /**
     * Runs the program to completion.
     *
     * @param app      application
     * @param options  runtime options
     * @param terminal terminal to drive; restored and closed before return
     * @param scheduler timer source for ticks and escape timeouts
     * @param <M>      model type
     * @return the final model
     * @throws TuiException if application code fails or non-interactive
     *                      {@link NonInteractive#FAIL} mode is selected
     */
    public static <M> M run(final App<M> app, final Options options, final Terminal terminal, final Scheduler scheduler) {
        Objects.requireNonNull(app, "app");
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(terminal, "terminal");
        Objects.requireNonNull(scheduler, "scheduler");
        return run(app, options, terminal, scheduler, new LinkedBlockingQueue<>());
    }

    /**
     * Runs the program to completion, delivering messages offered to
     * {@code externalQueue} (from any thread) to {@code update} in order,
     * interleaved with input, command and tick messages.
     *
     * @param app           application
     * @param options       runtime options
     * @param terminal      terminal to drive; restored and closed before return
     * @param scheduler     timer source for ticks and escape timeouts
     * @param externalQueue queue for externally injected messages
     * @param <M>           model type
     * @return the final model
     */
    public static <M> M run(final App<M> app, final Options options, final Terminal terminal,
                            final Scheduler scheduler, final BlockingQueue<Msg> externalQueue) {
        Objects.requireNonNull(app, "app");
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(terminal, "terminal");
        Objects.requireNonNull(scheduler, "scheduler");
        Objects.requireNonNull(externalQueue, "externalQueue");
        return new Session<>(app, options, terminal, scheduler, externalQueue).run();
    }

    private static final class Session<M> {
        private final App<M> app;
        private final Options options;
        private final Terminal terminal;
        private final Scheduler scheduler;
        private final BlockingQueue<Msg> queue;
        private final long frameIntervalNanos;
        private final AtomicReference<Size> lastSize = new AtomicReference<>(new Size(1, 1));
        private final Object restoreLock = new Object();

        private M model;
        private CommandRunner runner;
        private Renderer renderer;
        private KeyDecoder decoder;
        private InputSource inputSource;
        private Thread inputThread;
        private Thread resizePoller;
        private Runnable resizeListener;
        private Thread shutdownHook;
        private TerminalMode rawToken;
        private volatile boolean running;
        private boolean restored;
        private boolean cursorHidden;
        private boolean pasteEnabled;
        private boolean mouseEnabled;

        private Session(final App<M> app, final Options options, final Terminal terminal,
                        final Scheduler scheduler, final BlockingQueue<Msg> queue) {
            this.queue = queue;
            this.app = app;
            this.options = options;
            this.terminal = terminal;
            this.scheduler = scheduler;
            this.frameIntervalNanos = options.frameIntervalNanos();
        }

        private M run() {
            if (!terminal.interactive()) {
                return runNonInteractive();
            }
            final Step<M> initial;
            try {
                initial = app.init();
            } catch (final Throwable failure) {
                throw wrap("init", failure);
            }
            if (initial == null) {
                throw new TuiException("init returned null");
            }
            model = initial.model();
            lastSize.set(initialRenderSize(terminal.size()));

            Throwable failure = null;
            try {
                start(initial);
                loop();
            } catch (final Throwable thrown) {
                failure = thrown;
            } finally {
                cleanup();
            }
            if (failure != null) {
                if (failure instanceof TuiException tui) {
                    throw tui;
                }
                throw wrap("program", failure);
            }
            return model;
        }

        private M runNonInteractive() {
            if (options.nonInteractive() == NonInteractive.FAIL) {
                throw new TuiException("stdin/stdout is not a terminal");
            }
            final Step<M> initial;
            try {
                initial = app.init();
            } catch (final Throwable failure) {
                throw wrap("init", failure);
            }
            if (initial == null) {
                throw new TuiException("init returned null");
            }
            final View view;
            try {
                view = app.view(initial.model());
            } catch (final Throwable failure) {
                throw wrap("view", failure);
            }
            if (view == null) {
                throw new TuiException("view returned null");
            }
            final String text = view.plain();
            if (!text.isEmpty()) {
                terminal.write(text);
                if (!text.endsWith("\n")) {
                    terminal.write("\n");
                }
                terminal.flush();
            }
            return initial.model();
        }

        private void start(final Step<M> initial) {
            rawToken = terminal.enterRawMode();
            writeStartSequences();
            renderer = new Renderer(terminal.colorProfile());

            shutdownHook = new Thread(this::restoreTerminal, "tui4j-shutdown");
            Runtime.getRuntime().addShutdownHook(shutdownHook);

            running = true;
            runner = new CommandRunner(scheduler, queue::offer);
            decoder = new KeyDecoder(KeyDecoder.DEFAULT_ESC_DELAY, scheduler, options.mouse());

            resizeListener = this::pollResize;
            terminal.onResize(resizeListener);
            resizePoller = new Thread(this::resizeLoop, "tui4j-resize");
            resizePoller.setDaemon(true);
            resizePoller.start();

            inputSource = terminal.input();
            inputThread = new Thread(this::inputLoop, "tui4j-input");
            inputThread.setDaemon(true);
            inputThread.start();

            // Deliver the initial size synchronously, before the first frame
            // and before init command results, so the first view already
            // renders at the real terminal size instead of an app default.
            final Size startSize = lastSize.get();
            applyUpdate(new WindowSizeMsg(startSize.columns(), startSize.rows()));
            runner.dispatch(initial.cmd());
        }

        private void applyUpdate(final Msg msg) {
            final Step<M> step;
            try {
                step = app.update(model, msg);
            } catch (final Throwable failure) {
                throw wrap("update", failure);
            }
            if (step == null) {
                throw new TuiException("update returned null");
            }
            model = step.model();
            runner.dispatch(step.cmd());
        }

        private void loop() {
            renderFrame();
            boolean dirty = false;
            long nextFrameNanos = System.nanoTime() + frameIntervalNanos;

            while (running) {
                final Msg msg;
                if (dirty) {
                    final long waitNanos = nextFrameNanos - System.nanoTime();
                    if (waitNanos > 0) {
                        try {
                            msg = queue.poll(waitNanos, TimeUnit.NANOSECONDS);
                        } catch (final InterruptedException e) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                        if (msg == null) {
                            renderFrame();
                            dirty = false;
                            nextFrameNanos = System.nanoTime() + frameIntervalNanos;
                            continue;
                        }
                    } else {
                        msg = queue.poll();
                        if (msg == null) {
                            renderFrame();
                            dirty = false;
                            nextFrameNanos = System.nanoTime() + frameIntervalNanos;
                            continue;
                        }
                    }
                } else {
                    try {
                        msg = queue.take();
                    } catch (final InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }

                if (msg instanceof QuitMsg) {
                    if (dirty) {
                        renderFrame();
                    }
                    break;
                }
                if (msg instanceof NoopMsg) {
                    continue;
                }

                applyUpdate(msg);
                dirty = true;
            }
        }

        private void renderFrame() {
            final View view;
            try {
                view = app.view(model);
            } catch (final Throwable failure) {
                throw wrap("view", failure);
            }
            if (view == null) {
                throw new TuiException("view returned null");
            }
            final Size size = lastSize.get();
            final String frame = renderer.render(view, size.columns(), size.rows());
            if (!frame.isEmpty()) {
                terminal.write(frame);
                terminal.flush();
            }
        }

        private void writeStartSequences() {
            final StringBuilder out = new StringBuilder();
            if (options.altScreen()) {
                out.append(ENTER_ALT_SCREEN);
            }
            out.append(HIDE_CURSOR);
            cursorHidden = true;
            if (!options.disableBracketedPaste()) {
                out.append(PASTE_ON);
                pasteEnabled = true;
            }
            if (options.mouse()) {
                out.append(MOUSE_ON);
                mouseEnabled = true;
            }
            if (options.title() != null) {
                out.append("\u001b]2;").append(sanitizeTitle(options.title())).append("\u001b\\");
            }
            terminal.write(out.toString());
            terminal.flush();
        }

        private static String sanitizeTitle(final String title) {
            final StringBuilder out = new StringBuilder(title.length());
            for (int i = 0; i < title.length(); i++) {
                final char c = title.charAt(i);
                out.append(c < 0x20 || c == 0x7F ? ' ' : c);
            }
            return out.toString();
        }

        private void inputLoop() {
            final byte[] buffer = new byte[1024];
            try {
                while (running) {
                    final int count = inputSource.read(buffer, 0, buffer.length);
                    if (count < 0) {
                        if (running) {
                            queue.offer(QuitMsg.INSTANCE);
                        }
                        return;
                    }
                    if (count > 0) {
                        decoder.feed(buffer, 0, count, queue::offer);
                    }
                }
            } catch (final IOException e) {
                if (running) {
                    queue.offer(QuitMsg.INSTANCE);
                }
            } catch (final Throwable failure) {
                if (running) {
                    queue.offer(new CmdFailedMsg(failure));
                }
            }
        }

        private void resizeLoop() {
            while (running) {
                try {
                    Thread.sleep(RESIZE_POLL_MILLIS);
                } catch (final InterruptedException e) {
                    return;
                }
                if (!running) {
                    return;
                }
                pollResize();
            }
        }

        private void pollResize() {
            if (!running) {
                return;
            }
            final Size size = terminal.size();
            if (size.columns() <= 0 || size.rows() <= 0) {
                return;
            }
            final Size previous = lastSize.getAndSet(size);
            if (!size.equals(previous)) {
                queue.offer(new WindowSizeMsg(size.columns(), size.rows()));
            }
        }

        private static Size initialRenderSize(final Size size) {
            return new Size(Math.max(1, size.columns()), Math.max(1, size.rows()));
        }

        private void cleanup() {
            running = false;
            if (resizeListener != null) {
                terminal.removeResizeListener(resizeListener);
            }
            if (resizePoller != null) {
                resizePoller.interrupt();
            }
            if (inputThread != null) {
                inputThread.interrupt();
            }
            if (runner != null) {
                runner.close();
            }
            if (decoder != null) {
                decoder.reset();
            }
            restoreTerminal();
            if (shutdownHook != null) {
                try {
                    Runtime.getRuntime().removeShutdownHook(shutdownHook);
                } catch (final IllegalStateException ignored) {
                    // JVM shutdown is already in progress; the hook restores idempotently.
                }
            }
            joinQuietly(resizePoller);
            if (inputSource != null) {
                try {
                    inputSource.close();
                } catch (final IOException ignored) {
                    // Best effort during shutdown.
                }
            }
            try {
                terminal.close();
            } catch (final RuntimeException ignored) {
                // Best effort during shutdown; state was already restored.
            }
            joinQuietly(inputThread);
        }

        private static void joinQuietly(final Thread thread) {
            if (thread == null || thread == Thread.currentThread()) {
                return;
            }
            try {
                thread.join(INPUT_JOIN_MILLIS);
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        private void restoreTerminal() {
            synchronized (restoreLock) {
                if (restored) {
                    return;
                }
                restored = true;
            }
            final StringBuilder out = new StringBuilder();
            if (mouseEnabled) {
                out.append(MOUSE_OFF);
            }
            if (pasteEnabled) {
                out.append(PASTE_OFF);
            }
            out.append(RESET_STYLE);
            if (cursorHidden) {
                out.append(SHOW_CURSOR);
            }
            if (options.altScreen()) {
                out.append(LEAVE_ALT_SCREEN);
            }
            if (!out.isEmpty()) {
                try {
                    terminal.write(out.toString());
                    terminal.flush();
                } catch (final RuntimeException ignored) {
                    // Best effort: still restore raw mode if writing failed.
                }
            }
            if (rawToken != null) {
                try {
                    rawToken.close();
                } catch (final RuntimeException ignored) {
                    // Best effort during shutdown.
                }
            }
        }

        private static TuiException wrap(final String stage, final Throwable failure) {
            if (failure instanceof TuiException tui) {
                return tui;
            }
            final String detail = failure.getMessage();
            final String message = detail == null || detail.isBlank()
                    ? stage + " failed: " + failure.getClass().getSimpleName()
                    : stage + " failed: " + detail;
            return new TuiException(message, failure);
        }
    }
}
