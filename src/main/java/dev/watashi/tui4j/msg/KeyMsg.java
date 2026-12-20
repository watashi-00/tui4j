package dev.watashi.tui4j.msg;

import java.util.Objects;

/**
 * Keyboard input.
 *
 * <p>{@code key} is the canonical key name, for example {@code "a"},
 * {@code "enter"}, {@code "ctrl+c"} or {@code "alt+left"}. {@code text} holds
 * the typed characters for rune keys and is empty for named keys. {@code alt}
 * is true when the key was produced with the Alt/Meta modifier.
 *
 * @param key  canonical key name
 * @param text typed characters, or {@code ""} for non-rune keys
 * @param alt  whether Alt/Meta was held
 */
public record KeyMsg(String key, String text, boolean alt) implements Msg {

    /**
     * Validates and normalizes the components.
     *
     * @param key canonical key name
     * @param text typed characters, or {@code ""} for non-rune keys
     * @param alt whether Alt/Meta was held
     */
    public KeyMsg {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(text, "text");
    }

    /**
     * Creates a named key with no text and no Alt modifier.
     *
     * @param key canonical key name
     * @return the message
     */
    public static KeyMsg of(final String key) {
        return new KeyMsg(key, "", false);
    }

    /**
     * Creates a rune key for typed text.
     *
     * @param text one Unicode code point as text
     * @return the message
     */
    public static KeyMsg rune(final String text) {
        Objects.requireNonNull(text, "text");
        if (text.isEmpty()) {
            throw new IllegalArgumentException("rune text must not be empty");
        }
        return new KeyMsg(text, text, false);
    }

    /**
     * Returns whether {@link #key()} equals any of the given key names.
     *
     * @param keys key names to compare against
     * @return true on the first match
     */
    public boolean is(final String... keys) {
        for (final String candidate : keys) {
            if (key.equals(candidate)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns whether this message carries typed characters.
     *
     * @return true if {@link #text()} is non-empty
     */
    public boolean isRune() {
        return !text.isEmpty();
    }
}
