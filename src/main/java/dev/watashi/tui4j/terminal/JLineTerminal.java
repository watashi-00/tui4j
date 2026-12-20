package dev.watashi.tui4j.terminal;

import dev.watashi.tui4j.TuiException;
import dev.watashi.tui4j.render.ColorProfileResolver;
import dev.watashi.tui4j.style.ColorProfile;
import org.jline.terminal.Attributes;
import org.jline.terminal.Terminal.Signal;
import org.jline.terminal.Terminal.SignalHandler;
import org.jline.terminal.TerminalBuilder;
import org.jline.utils.NonBlockingInputStream;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * A {@link Terminal} backed by JLine.
 *
 * <p>JLine provides raw mode, terminal size, signal handling and native
 * helpers on Windows (ConPTY), macOS and Linux. This class adds:
 * <ul>
 *   <li>interactive detection (dumb terminal, unsupported type or zero size
 *       means non-interactive),</li>
 *   <li>UTF-8 output encoding,</li>
 *   <li>resize notifications via {@code SIGWINCH} plus a 250 ms size poll for
 *       platforms where signals are unavailable,</li>
 *   <li>color profile resolution from the environment and terminal type.</li>
 * </ul>
 *
 * <p>On JDK 25+, JLine's native loader emits a restricted-method warning
 * unless the JVM is started with {@code --enable-native-access=ALL-UNNAMED}
 * (or the application jar declares {@code Enable-Native-Access}).
 */
public final class JLineTerminal implements Terminal {

    private static final long RESIZE_POLL_MILLIS = 250L;
    private static final long INPUT_POLL_MILLIS = 100L;

    private final org.jline.terminal.Terminal terminal;
    private final InputStream rawInput;
    private final boolean interactive;
    private final boolean dumb;
    private final String type;
    private final ColorProfile colorProfile;
    private final CopyOnWriteArrayList<Runnable> resizeListeners = new CopyOnWriteArrayList<>();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicBoolean inputClosed = new AtomicBoolean();

    private final Object rawLock = new Object();
    private int rawDepth;
    private Attributes savedAttributes;

    private final Object resizeLock = new Object();
    private Size lastSize;
    private Thread resizePoller;
    private boolean winchInstalled;
    private SignalHandler previousWinch;

    private JLineTerminal(final org.jline.terminal.Terminal terminal) {
        this.terminal = Objects.requireNonNull(terminal, "terminal");
        this.rawInput = terminal.input();
        final String rawType = terminal.getType();
        this.dumb = terminal.getClass().getSimpleName().contains("Dumb")
                || rawType == null || rawType.isBlank() || rawType.equalsIgnoreCase("dumb");
        final Size size = readSize();
        this.interactive = !dumb && !size.isEmpty();
        this.type = dumb ? "" : rawType;
        this.colorProfile = ColorProfileResolver.resolve(System.getenv(), dumb ? "dumb" : type);
        this.lastSize = size;
    }

    /**
     * Opens the system terminal (stdin/stdout) through JLine.
     *
     * <p>The returned terminal may be non-interactive; use
     * {@link #interactive()} to check. On a non-TTY JLine falls back to a dumb
     * terminal with size 0×0.
     *
     * @return the opened terminal
     * @throws TuiException if the terminal cannot be opened
     */
    public static JLineTerminal system() {
        try {
            final org.jline.terminal.Terminal built = TerminalBuilder.builder()
                    .system(true)
                    .encoding(StandardCharsets.UTF_8)
                    .build();
            return new JLineTerminal(built);
        } catch (final IOException e) {
            throw new TuiException("failed to open terminal: " + e.getMessage(), e);
        }
    }

    /**
     * Wraps an existing JLine terminal. The wrapper takes ownership and
     * closes it in {@link #close()}.
     *
     * @param terminal JLine terminal to wrap
     * @return the wrapped terminal
     */
    public static JLineTerminal wrap(final org.jline.terminal.Terminal terminal) {
        return new JLineTerminal(terminal);
    }

    @Override
    public Size size() {
        return readSize();
    }

    @Override
    public boolean interactive() {
        return interactive;
    }

    @Override
    public TerminalMode enterRawMode() {
        synchronized (rawLock) {
            if (rawDepth == 0) {
                savedAttributes = terminal.getAttributes();
                terminal.enterRawMode();
            }
            rawDepth++;
        }
        return this::exitRawMode;
    }

    private void exitRawMode() {
        synchronized (rawLock) {
            if (rawDepth == 0) {
                return;
            }
            rawDepth--;
            if (rawDepth == 0) {
                final Attributes original = savedAttributes;
                savedAttributes = null;
                if (original != null) {
                    terminal.setAttributes(original);
                }
            }
        }
    }

    private void restoreRawFully() {
        synchronized (rawLock) {
            while (rawDepth > 0) {
                exitRawMode();
            }
        }
    }

    @Override
    public InputSource input() {
        return new InputSource() {
            @Override
            public int read(final byte[] buffer, final int offset, final int length) throws IOException {
                Objects.requireNonNull(buffer, "buffer");
                if (offset < 0 || length < 0 || offset + length > buffer.length) {
                    throw new IndexOutOfBoundsException("offset=" + offset + ", length=" + length + ", capacity=" + buffer.length);
                }
                if (length == 0) {
                    return 0;
                }
                while (true) {
                    // Read with a timeout: a plain blocking read holds the
                    // NonBlockingInputStream monitor indefinitely, which
                    // deadlocks shutdown() in close() below.
                    final int count = rawInput instanceof NonBlockingInputStream nonBlocking
                            ? nonBlocking.readBuffered(buffer, offset, length, INPUT_POLL_MILLIS)
                            : rawInput.read(buffer, offset, length);
                    if (count == NonBlockingInputStream.READ_EXPIRED) {
                        if (inputClosed.get() || closed.get()) {
                            return -1;
                        }
                        continue;
                    }
                    return count;
                }
            }

            @Override
            public void close() throws IOException {
                inputClosed.set(true);
                if (rawInput instanceof NonBlockingInputStream nonBlocking) {
                    nonBlocking.shutdown();
                } else {
                    rawInput.close();
                }
            }
        };
    }

    @Override
    public void write(final String ansi) {
        Objects.requireNonNull(ansi, "ansi");
        terminal.writer().write(ansi);
    }

    @Override
    public void flush() {
        terminal.flush();
    }

    @Override
    public ColorProfile colorProfile() {
        return colorProfile;
    }

    @Override
    public String type() {
        return type;
    }

    @Override
    public void onResize(final Runnable listener) {
        Objects.requireNonNull(listener, "listener");
        resizeListeners.add(listener);
        ensureResizeSupport();
    }

    @Override
    public void removeResizeListener(final Runnable listener) {
        resizeListeners.remove(listener);
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        final Thread poller;
        synchronized (resizeLock) {
            poller = resizePoller;
            resizePoller = null;
        }
        if (poller != null) {
            poller.interrupt();
        }
        restoreRawFully();
        if (winchInstalled) {
            winchInstalled = false;
            try {
                terminal.handle(Signal.WINCH, previousWinch != null ? previousWinch : SignalHandler.SIG_DFL);
            } catch (final RuntimeException ignored) {
                // Signal handling is best effort; the terminal is closing anyway.
            }
        }
        try {
            terminal.close();
        } catch (final IOException ignored) {
            // Best effort close.
        }
    }

    private Size readSize() {
        final org.jline.terminal.Size size = terminal.getSize();
        if (size == null) {
            return Size.ZERO;
        }
        return new Size(Math.max(0, size.getColumns()), Math.max(0, size.getRows()));
    }

    private void ensureResizeSupport() {
        synchronized (resizeLock) {
            if (closed.get()) {
                return;
            }
            if (!winchInstalled) {
                try {
                    previousWinch = terminal.handle(Signal.WINCH, signal -> pollResize());
                    winchInstalled = true;
                } catch (final RuntimeException ignored) {
                    // The poller below still detects size changes.
                }
            }
            if (resizePoller == null) {
                resizePoller = new Thread(this::pollLoop, "tui4j-jline-resize");
                resizePoller.setDaemon(true);
                resizePoller.start();
            }
        }
    }

    private void pollLoop() {
        while (!closed.get()) {
            try {
                Thread.sleep(RESIZE_POLL_MILLIS);
            } catch (final InterruptedException e) {
                return;
            }
            pollResize();
        }
    }

    private void pollResize() {
        if (closed.get()) {
            return;
        }
        final Size current = readSize();
        if (current.isEmpty()) {
            return;
        }
        final List<Runnable> snapshot;
        synchronized (resizeLock) {
            if (current.equals(lastSize)) {
                return;
            }
            lastSize = current;
            snapshot = List.copyOf(resizeListeners);
        }
        for (final Runnable listener : snapshot) {
            try {
                listener.run();
            } catch (final RuntimeException ignored) {
                // A failing listener must not stop resize delivery.
            }
        }
    }
}
