package dev.watashi.tui4j.terminal;

/**
 * A token representing an acquired terminal mode, such as raw input.
 *
 * <p>Closing the token restores the previous mode. Closing it more than once
 * is harmless.
 */
@FunctionalInterface
public interface TerminalMode extends AutoCloseable {

    /** A mode token that restores nothing. */
    TerminalMode NONE = () -> {
    };

    /**
     * Restores the terminal state captured when the mode was entered.
     */
    @Override
    void close();
}
