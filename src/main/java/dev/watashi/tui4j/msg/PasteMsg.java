package dev.watashi.tui4j.msg;

import java.util.Objects;

/**
 * Text pasted while bracketed paste mode was enabled.
 *
 * @param text pasted text with line endings normalized to {@code "\n"}
 */
public record PasteMsg(String text) implements Msg {

    /**
     * Validates and normalizes the components.
     *
     * @param text pasted text with line endings normalized to {@code "\n"}
     */
    public PasteMsg {
        Objects.requireNonNull(text, "text");
    }
}
