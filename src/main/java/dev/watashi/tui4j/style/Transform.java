package dev.watashi.tui4j.style;

/**
 * Case and whitespace transforms applied to a view's text before layout.
 */
public enum Transform {
    /** Convert letters to upper case. */
    UPPERCASE,
    /** Convert letters to lower case. */
    LOWERCASE,
    /** Trim leading and trailing spaces on every line. */
    TRIM
}
