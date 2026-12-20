package dev.watashi.tui4j.msg;

import java.util.Objects;

/**
 * A one-shot timer fired by {@code Cmd.tick}.
 *
 * @param tag application-defined tag identifying the timer
 */
public record TickMsg(String tag) implements Msg {

    /**
     * Validates and normalizes the components.
     *
     * @param tag application-defined tag identifying the timer
     */
    public TickMsg {
        Objects.requireNonNull(tag, "tag");
    }

    /**
     * Returns whether this tick carries the given tag.
     *
     * @param tag tag to compare against
     * @return true if equal
     */
    public boolean is(final String tag) {
        return this.tag.equals(tag);
    }
}
