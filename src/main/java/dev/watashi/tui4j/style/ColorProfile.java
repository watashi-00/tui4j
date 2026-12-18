package dev.watashi.tui4j.style;

/**
 * The amount of color a terminal can display.
 */
public enum ColorProfile {
    /** No color at all; text attributes may still be emitted. */
    NO_COLOR,
    /** The 16 standard ANSI colors. */
    ANSI16,
    /** The xterm 256-color palette. */
    ANSI256,
    /** 24-bit RGB color. */
    TRUECOLOR
}
