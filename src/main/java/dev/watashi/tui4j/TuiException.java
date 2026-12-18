package dev.watashi.tui4j;

/**
 * Thrown when the program cannot start or when application code
 * ({@code init}, {@code update}, {@code view}) throws.
 *
 * <p>The terminal is always restored before this exception leaves
 * {@link Program#run()}. Command failures are not thrown; they are delivered
 * to {@code update} as
 * {@link dev.watashi.tui4j.msg.CmdFailedMsg}.
 */
public class TuiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception with a message.
     *
     * @param message description of the failure
     */
    public TuiException(final String message) {
        super(message);
    }

    /**
     * Creates an exception with a message and cause.
     *
     * @param message description of the failure
     * @param cause   underlying failure
     */
    public TuiException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
