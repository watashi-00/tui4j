package dev.watashi.tui4j.msg;

import java.util.Objects;

/**
 * Delivered when a command failed with an exception.
 *
 * <p>Commands never crash the runtime: thrown exceptions are captured and
 * surfaced to the update function as this message.
 *
 * @param error the thrown exception
 */
public record CmdFailedMsg(Throwable error) implements Msg {

    /**
     * Validates and normalizes the components.
     *
     * @param error the thrown exception
     */
    public CmdFailedMsg {
        Objects.requireNonNull(error, "error");
    }
}
