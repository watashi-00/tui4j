package dev.watashi.tui4j.style;

import java.util.Locale;
import java.util.Objects;

/**
 * A terminal color: default (unset), one of the 16 ANSI colors, an index into
 * the xterm 256-color palette, or a 24-bit RGB value.
 */
public sealed interface Color permits Color.Default, Color.Ansi, Color.Indexed, Color.Rgb {

    /**
     * Returns the unset/default color.
     *
     * @return the default color
     */
    static Color defaultColor() {
        return Default.INSTANCE;
    }

    /**
     * Creates an RGB color from a {@code "#rrggbb"} string.
     *
     * @param hex six hex digits, optionally prefixed with {@code #}
     * @return the color
     */
    static Color hex(final String hex) {
        Objects.requireNonNull(hex, "hex");
        final String digits = hex.startsWith("#") ? hex.substring(1) : hex;
        if (digits.length() != 6) {
            throw new IllegalArgumentException("expected #rrggbb, got: " + hex);
        }
        try {
            final int r = Integer.parseInt(digits.substring(0, 2), 16);
            final int g = Integer.parseInt(digits.substring(2, 4), 16);
            final int b = Integer.parseInt(digits.substring(4, 6), 16);
            return rgb(r, g, b);
        } catch (final NumberFormatException e) {
            throw new IllegalArgumentException("expected #rrggbb, got: " + hex, e);
        }
    }

    /**
     * Creates an RGB color, clamping each component to 0..255.
     *
     * @param r red 0..255
     * @param g green 0..255
     * @param b blue 0..255
     * @return the color
     */
    static Color rgb(final int r, final int g, final int b) {
        return new Rgb(clamp(r, 255), clamp(g, 255), clamp(b, 255));
    }

    /**
     * Creates an xterm 256-color palette entry, clamping the index to 0..255.
     *
     * @param n palette index
     * @return the color
     */
    static Color indexed(final int n) {
        return new Indexed(clamp(n, 255));
    }

    /**
     * Creates one of the 16 ANSI colors.
     *
     * @param n index 0..15
     * @return the color
     */
    static Color ansi(final int n) {
        if (n < 0 || n > 15) {
            throw new IllegalArgumentException("ansi color must be 0..15, got: " + n);
        }
        return new Ansi(n);
    }

    private static int clamp(final int value, final int max) {
        return Math.max(0, Math.min(max, value));
    }

    /** The unset color. */
    record Default() implements Color {
        static final Default INSTANCE = new Default();
    }

    /**
     * One of the 16 standard ANSI colors.
     *
     * @param index 0..15
     */
    record Ansi(int index) implements Color {
        /**
         * Validates and normalizes the components.
         *
         * @param index 0..15
         */
        public Ansi {
            if (index < 0 || index > 15) {
                throw new IllegalArgumentException("ansi color must be 0..15, got: " + index);
            }
        }
    }

    /**
     * An xterm 256-color palette entry.
     *
     * @param index 0..255
     */
    record Indexed(int index) implements Color {
        /**
         * Validates and normalizes the components.
         *
         * @param index 0..255
         */
        public Indexed {
            if (index < 0 || index > 255) {
                throw new IllegalArgumentException("indexed color must be 0..255, got: " + index);
            }
        }
    }

    /**
     * A 24-bit RGB color.
     *
     * @param r red 0..255
     * @param g green 0..255
     * @param b blue 0..255
     */
    record Rgb(int r, int g, int b) implements Color {
        /**
         * Validates and normalizes the components.
         *
         * @param r red 0..255
         * @param g green 0..255
         * @param b blue 0..255
         */
        public Rgb {
            if (r < 0 || r > 255 || g < 0 || g > 255 || b < 0 || b > 255) {
                throw new IllegalArgumentException("rgb components must be 0..255");
            }
        }

        /**
         * Formats the color as lowercase {@code #rrggbb}.
         *
         * @return hex string
         */
        public String toHex() {
            return String.format(Locale.ROOT, "#%02x%02x%02x", r, g, b);
        }
    }
}
