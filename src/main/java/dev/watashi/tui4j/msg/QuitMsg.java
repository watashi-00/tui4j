package dev.watashi.tui4j.msg;

/**
 * Terminates the program.
 *
 * <p>Handled by the runtime and never delivered to the update function. Use
 * {@link #INSTANCE}.
 */
public record QuitMsg() implements Msg {

    /** The single quit message. */
    public static final QuitMsg INSTANCE = new QuitMsg();
}
