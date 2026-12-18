package dev.watashi.tui4j.msg;

/**
 * Internal placeholder produced by commands that complete without a result.
 *
 * <p>Ignored by the runtime and never delivered to the update function. Use
 * {@link #INSTANCE}.
 */
public record NoopMsg() implements Msg {

    /** The single no-op message. */
    public static final NoopMsg INSTANCE = new NoopMsg();
}
