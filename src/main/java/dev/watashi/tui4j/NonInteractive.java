package dev.watashi.tui4j;

/**
 * What {@link Program} does when standard input/output is not an interactive
 * terminal.
 */
public enum NonInteractive {
    /**
     * Run {@code init}, print the plain-text view once and return the model.
     * This is the default.
     */
    PRINT,

    /**
     * Fail with a {@link TuiException}.
     */
    FAIL
}
