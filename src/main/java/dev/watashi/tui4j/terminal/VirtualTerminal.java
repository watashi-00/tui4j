package dev.watashi.tui4j.terminal;

import dev.watashi.tui4j.style.ColorProfile;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * An in-memory {@link Terminal} for tests and embedding.
 *
 * <p>Output is collected in a buffer, input is injected with
 * {@link #sendBytes}, {@link #type} or {@link #sendKey}, and resizing notifies
 * listeners synchronously. No real terminal or OS call is involved.
 */
public final class VirtualTerminal implements Terminal {

    private static final byte[] EOF = new byte[0];

    private final Object outputLock = new Object();
    private final Object readLock = new Object();
    private final StringBuilder output = new StringBuilder();
    private final BlockingQueue<byte[]> inputQueue = new LinkedBlockingQueue<>();
    private final CopyOnWriteArrayList<Runnable> resizeListeners = new CopyOnWriteArrayList<>();

    private final ColorProfile colorProfile;
    private final boolean interactive;
    private final String type;

    private volatile Size size;
    private volatile boolean rawMode;
    private volatile boolean closed;

    private byte[] current;
    private int currentOffset;
    private boolean eofReached;

    /**
     * Creates an interactive 80×24 truecolor virtual terminal.
     */
    public VirtualTerminal() {
        this(80, 24);
    }

    /**
     * Creates an interactive truecolor virtual terminal of the given size.
     *
     * @param columns number of columns
     * @param rows    number of rows
     */
    public VirtualTerminal(final int columns, final int rows) {
        this(columns, rows, ColorProfile.TRUECOLOR, true);
    }

    /**
     * Creates an interactive virtual terminal with an explicit color profile.
     *
     * @param columns      number of columns
     * @param rows         number of rows
     * @param colorProfile color capability to report
     */
    public VirtualTerminal(final int columns, final int rows, final ColorProfile colorProfile) {
        this(columns, rows, colorProfile, true);
    }

    /**
     * Creates a virtual terminal.
     *
     * @param columns      number of columns
     * @param rows         number of rows
     * @param colorProfile color capability to report
     * @param interactive  whether the terminal reports itself as interactive
     */
    public VirtualTerminal(final int columns, final int rows, final ColorProfile colorProfile, final boolean interactive) {
        this.size = new Size(columns, rows);
        this.colorProfile = Objects.requireNonNull(colorProfile, "colorProfile");
        this.interactive = interactive;
        this.type = interactive ? "xterm-256color" : "dumb";
    }

    @Override
    public Size size() {
        return size;
    }

    @Override
    public boolean interactive() {
        return interactive;
    }

    @Override
    public TerminalMode enterRawMode() {
        rawMode = true;
        return () -> rawMode = false;
    }

    /**
     * Returns whether raw mode is currently active.
     *
     * @return true between {@link #enterRawMode()} and closing its token
     */
    public boolean rawMode() {
        return rawMode;
    }

    @Override
    public InputSource input() {
        return new InputSource() {
            @Override
            public int read(final byte[] buffer, final int offset, final int length) throws IOException {
                return readBytes(buffer, offset, length);
            }

            @Override
            public void close() {
                VirtualTerminal.this.close();
            }
        };
    }

    @Override
    public void write(final String ansi) {
        Objects.requireNonNull(ansi, "ansi");
        synchronized (outputLock) {
            output.append(ansi);
            outputLock.notifyAll();
        }
    }

    @Override
    public void flush() {
        // Output is captured immediately by write().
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
        resizeListeners.add(Objects.requireNonNull(listener, "listener"));
    }

    @Override
    public void removeResizeListener(final Runnable listener) {
        resizeListeners.remove(listener);
    }

    @Override
    public void close() {
        closed = true;
        inputQueue.offer(EOF);
        synchronized (outputLock) {
            outputLock.notifyAll();
        }
    }

    /**
     * Returns everything written so far, including escape sequences.
     *
     * @return raw output
     */
    public String output() {
        synchronized (outputLock) {
            return output.toString();
        }
    }

    /**
     * Returns everything written so far with ANSI escape sequences removed.
     *
     * @return plain text output
     */
    public String plainOutput() {
        return stripAnsi(output());
    }

    /**
     * Discards all captured output.
     */
    public void clearOutput() {
        synchronized (outputLock) {
            output.setLength(0);
        }
    }

    /**
     * Waits until the captured output matches a predicate.
     *
     * @param condition predicate evaluated against the current raw output
     * @param timeout   maximum time to wait
     * @return true if the predicate matched before the timeout
     * @throws InterruptedException if the waiting thread is interrupted
     */
    public boolean awaitOutput(final Predicate<String> condition, final Duration timeout) throws InterruptedException {
        Objects.requireNonNull(condition, "condition");
        Objects.requireNonNull(timeout, "timeout");
        final long timeoutNanos;
        try {
            timeoutNanos = timeout.toNanos();
        } catch (final ArithmeticException e) {
            throw new IllegalArgumentException("timeout too large", e);
        }
        final long deadline = System.nanoTime() + timeoutNanos;
        synchronized (outputLock) {
            while (true) {
                if (condition.test(output.toString())) {
                    return true;
                }
                final long remaining = deadline - System.nanoTime();
                if (remaining <= 0) {
                    return false;
                }
                TimeUnit.NANOSECONDS.timedWait(outputLock, remaining);
            }
        }
    }

    /**
     * Waits until the raw output contains {@code text}.
     *
     * @param text    substring to look for
     * @param timeout maximum time to wait
     * @return true if the text appeared before the timeout
     * @throws InterruptedException if the waiting thread is interrupted
     */
    public boolean awaitOutput(final String text, final Duration timeout) throws InterruptedException {
        Objects.requireNonNull(text, "text");
        return awaitOutput(current -> current.contains(text), timeout);
    }

    /**
     * Changes the terminal size and notifies resize listeners synchronously.
     *
     * @param columns new number of columns
     * @param rows    new number of rows
     */
    public void resize(final int columns, final int rows) {
        size = new Size(columns, rows);
        for (final Runnable listener : resizeListeners) {
            listener.run();
        }
    }

    /**
     * Injects raw bytes as if typed by the user.
     *
     * @param bytes bytes to append to the input queue
     */
    public void sendBytes(final byte... bytes) {
        Objects.requireNonNull(bytes, "bytes");
        inputQueue.offer(bytes.clone());
    }

    /**
     * Injects UTF-8 encoded text.
     *
     * @param text text to type
     */
    public void type(final String text) {
        Objects.requireNonNull(text, "text");
        sendBytes(text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Injects the byte sequence for a canonical key name, for example
     * {@code "enter"}, {@code "ctrl+c"}, {@code "alt+x"} or {@code "up"}.
     *
     * <p>This is a test helper mirroring {@link dev.watashi.tui4j.msg.KeyMsg}
     * names. Keys the terminal protocol cannot distinguish (for example
     * {@code ctrl+m} versus {@code enter}) are encoded the usual way.
     *
     * @param key canonical key name
     * @throws IllegalArgumentException if the name is not recognized
     */
    public void sendKey(final String key) {
        Objects.requireNonNull(key, "key");
        sendBytes(encodeKey(key));
    }

    /**
     * Signals end of input without closing the terminal.
     */
    public void sendEof() {
        inputQueue.offer(EOF);
    }

    private int readBytes(final byte[] buffer, final int offset, final int length) throws IOException {
        Objects.requireNonNull(buffer, "buffer");
        if (offset < 0 || length < 0 || offset + length > buffer.length) {
            throw new IndexOutOfBoundsException("offset=" + offset + ", length=" + length + ", capacity=" + buffer.length);
        }
        if (length == 0) {
            return 0;
        }
        synchronized (readLock) {
            if (current == null || currentOffset >= current.length) {
                if (closed || eofReached) {
                    return -1;
                }
                try {
                    current = inputQueue.take();
                } catch (final InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new InterruptedIOException("interrupted while waiting for input");
                }
                currentOffset = 0;
                if (current == EOF) {
                    eofReached = true;
                    current = null;
                    return -1;
                }
            }
            final int count = Math.min(length, current.length - currentOffset);
            System.arraycopy(current, currentOffset, buffer, offset, count);
            currentOffset += count;
            if (currentOffset >= current.length) {
                current = null;
            }
            return count;
        }
    }

    /**
     * Removes ANSI escape sequences from {@code text}.
     *
     * @param text text possibly containing escape sequences
     * @return text with CSI, OSC, DCS, APC, PM and two-byte escapes removed
     */
    public static String stripAnsi(final String text) {
        Objects.requireNonNull(text, "text");
        if (text.indexOf('\u001b') < 0) {
            return text;
        }
        final StringBuilder out = new StringBuilder(text.length());
        final int len = text.length();
        int i = 0;
        while (i < len) {
            final char ch = text.charAt(i);
            if (ch != '\u001b') {
                out.append(ch);
                i++;
                continue;
            }
            if (i + 1 >= len) {
                i++;
                continue;
            }
            final char kind = text.charAt(i + 1);
            switch (kind) {
                case '[' -> {
                    int j = i + 2;
                    while (j < len && !(text.charAt(j) >= 0x40 && text.charAt(j) <= 0x7E)) {
                        j++;
                    }
                    i = j < len ? j + 1 : len;
                }
                case ']', 'P', '^', '_' -> {
                    int j = i + 2;
                    while (j < len) {
                        final char c = text.charAt(j);
                        if (c == '\u0007') {
                            j++;
                            break;
                        }
                        if (c == '\u001b' && j + 1 < len && text.charAt(j + 1) == '\\') {
                            j += 2;
                            break;
                        }
                        j++;
                    }
                    i = j;
                }
                default -> i += 2;
            }
        }
        return out.toString();
    }

    private static byte[] encodeKey(final String key) {
        int mods = 0;
        String base = key;
        while (true) {
            if (base.startsWith("ctrl+") && base.length() > 5) {
                mods |= 4;
                base = base.substring(5);
            } else if (base.startsWith("alt+") && base.length() > 4) {
                mods |= 2;
                base = base.substring(4);
            } else if (base.startsWith("shift+") && base.length() > 6) {
                mods |= 1;
                base = base.substring(6);
            } else {
                break;
            }
        }
        return encodeBase(base, mods).getBytes(StandardCharsets.UTF_8);
    }

    private static String encodeBase(final String base, final int mods) {
        final String named = base.equals("space") && mods != 0 ? null : encodeNamed(base, mods);
        if (named != null) {
            return named;
        }
        final String literal = base.equals("space") ? " " : base;
        final int codePoint = literal.codePointAt(0);
        if (literal.codePointCount(0, literal.length()) != 1 || codePoint < 0x20 || codePoint == 0x7F) {
            throw new IllegalArgumentException("unknown key: " + base);
        }
        if ((mods & 4) != 0) {
            final int control = controlCode(codePoint);
            if (control < 0) {
                throw new IllegalArgumentException("unsupported ctrl key: " + base);
            }
            final String prefix = (mods & 2) != 0 ? "\u001b" : "";
            return prefix + (char) control;
        }
        String text = literal;
        if ((mods & 1) != 0 && codePoint >= 'a' && codePoint <= 'z') {
            text = text.toUpperCase(java.util.Locale.ROOT);
        }
        return (mods & 2) != 0 ? "\u001b" + text : text;
    }

    private static int controlCode(final int codePoint) {
        if (codePoint == ' ') {
            return 0;
        }
        if (codePoint == '@') {
            return 0;
        }
        if (codePoint >= 'a' && codePoint <= 'z') {
            return codePoint - 'a' + 1;
        }
        if (codePoint >= 'A' && codePoint <= 'Z') {
            return codePoint - 'A' + 1;
        }
        return switch (codePoint) {
            case '[' -> 27;
            case '\\' -> 28;
            case ']' -> 29;
            case '^' -> 30;
            case '_' -> 31;
            default -> -1;
        };
    }

    private static String encodeNamed(final String base, final int mods) {
        final int m = mods + 1;
        switch (base) {
            case "enter" -> {
                if (mods == 0) {
                    return "\r";
                }
                if (mods == 2) {
                    return "\u001b\r";
                }
            }
            case "tab" -> {
                if (mods == 0) {
                    return "\t";
                }
                if (mods == 1) {
                    return "\u001b[Z";
                }
                if (mods == 2) {
                    return "\u001b\t";
                }
            }
            case "backspace" -> {
                if (mods == 0) {
                    return "\u007f";
                }
                if (mods == 2) {
                    return "\u001b\u007f";
                }
            }
            case "esc" -> {
                if (mods == 0) {
                    return "\u001b";
                }
                if (mods == 2) {
                    return "\u001b\u001b";
                }
            }
            case "space" -> {
                if (mods == 0) {
                    return " ";
                }
            }
            case "up", "down", "right", "left", "home", "end" -> {
                final char finalByte = switch (base) {
                    case "up" -> 'A';
                    case "down" -> 'B';
                    case "right" -> 'C';
                    case "left" -> 'D';
                    case "home" -> 'H';
                    default -> 'F';
                };
                return mods == 0 ? "\u001b[" + finalByte : "\u001b[1;" + m + finalByte;
            }
            case "insert", "delete", "pgup", "pgdown", "f5", "f6", "f7", "f8", "f9", "f10", "f11", "f12" -> {
                final int code = switch (base) {
                    case "insert" -> 2;
                    case "delete" -> 3;
                    case "pgup" -> 5;
                    case "pgdown" -> 6;
                    case "f5" -> 15;
                    case "f6" -> 17;
                    case "f7" -> 18;
                    case "f8" -> 19;
                    case "f9" -> 20;
                    case "f10" -> 21;
                    case "f11" -> 23;
                    default -> 24;
                };
                return mods == 0 ? "\u001b[" + code + "~" : "\u001b[" + code + ";" + m + "~";
            }
            case "f1", "f2", "f3", "f4" -> {
                final char finalByte = (char) ('P' + (base.charAt(1) - '1'));
                return mods == 0 ? "\u001bO" + finalByte : "\u001b[1;" + m + finalByte;
            }
            default -> {
                return null;
            }
        }
        throw new IllegalArgumentException("unsupported key combination: " + base + " (mods=" + mods + ")");
    }
}
