package dev.watashi.tui4j.terminal;

import dev.watashi.tui4j.style.ColorProfile;

/**
 * The only OS boundary of the runtime: terminal size, raw input, output,
 * resize notifications and color capability.
 *
 * <p>Production code uses {@code JLineTerminal}; tests use
 * {@link VirtualTerminal}. The runtime never touches {@code System.in} or
 * {@code System.out} directly.
 */
public interface Terminal extends AutoCloseable {

    /**
     * Returns the current terminal size.
     *
     * @return size in cells; may be zero for a non-interactive stream
     */
    Size size();

    /**
     * Returns whether the terminal is interactive.
     *
     * <p>Dumb terminals, non-TTY streams and zero-sized terminals are not
     * interactive.
     *
     * @return true if a full-screen session is possible
     */
    boolean interactive();

    /**
     * Enters raw input mode.
     *
     * @return a token whose {@link TerminalMode#close()} restores the previous
     *         mode
     */
    TerminalMode enterRawMode();

    /**
     * Returns the blocking input byte source.
     *
     * @return the input source
     */
    InputSource input();

    /**
     * Writes raw output, usually ANSI escape sequences and text.
     *
     * @param ansi output to append; not necessarily flushed
     */
    void write(String ansi);

    /**
     * Flushes buffered output.
     */
    void flush();

    /**
     * Returns the color capability resolved for this terminal.
     *
     * @return active color profile
     */
    ColorProfile colorProfile();

    /**
     * Returns the terminal type, such as {@code "xterm-256color"}, or
     * {@code ""} for dumb terminals.
     *
     * @return terminal type
     */
    String type();

    /**
     * Registers a listener invoked when the terminal is resized.
     *
     * <p>Listeners are invoked on a terminal-owned thread and must be
     * thread-safe and non-blocking.
     *
     * @param listener callback to add
     */
    void onResize(Runnable listener);

    /**
     * Removes a previously registered resize listener.
     *
     * <p>The default implementation does nothing, for terminals that never
     * change size.
     *
     * @param listener callback to remove
     */
    default void removeResizeListener(final Runnable listener) {
    }

    /**
     * Restores terminal state and releases resources. Must be idempotent.
     */
    @Override
    void close();
}
