package dev.watashi.tui4j.render;

import dev.watashi.tui4j.style.Color;
import dev.watashi.tui4j.style.ColorProfile;
import dev.watashi.tui4j.style.Palette;
import dev.watashi.tui4j.style.Style;

import java.util.List;
import java.util.Objects;

/**
 * Encodes cells and styles as ANSI SGR sequences, downgrading colors to the
 * target {@link ColorProfile}.
 */
public final class AnsiEncoder {

    private AnsiEncoder() {
    }

    /**
     * Encodes one row of cells without cursor positioning or a trailing reset.
     * Continuation cells are skipped, so a wide glyph is emitted once.
     *
     * @param cells   row cells
     * @param profile target color profile
     * @return ANSI text
     */
    public static String encodeRow(final List<Cell> cells, final ColorProfile profile) {
        Objects.requireNonNull(cells, "cells");
        Objects.requireNonNull(profile, "profile");
        final StringBuilder out = new StringBuilder();
        Style previous = null;
        for (final Cell cell : cells) {
            if (cell.continuation()) {
                continue;
            }
            final Style style = cell.style();
            if (previous == null || !style.sameInk(previous)) {
                if (previous != null) {
                    out.append("\u001b[0m");
                }
                final String sgr = sgr(style, profile);
                if (!sgr.isEmpty()) {
                    out.append("\u001b[").append(sgr).append('m');
                }
                previous = style;
            }
            out.appendCodePoint(cell.codePoint());
        }
        return out.toString();
    }

    /**
     * Returns the SGR parameter string (without {@code ESC [} and {@code m})
     * for a style under a profile.
     *
     * @param style   style
     * @param profile target color profile
     * @return SGR parameters, or {@code ""} for the default style
     */
    public static String sgr(final Style style, final ColorProfile profile) {
        Objects.requireNonNull(style, "style");
        Objects.requireNonNull(profile, "profile");
        final StringBuilder out = new StringBuilder();
        if (style.isBold()) {
            append(out, "1");
        }
        if (style.isFaint()) {
            append(out, "2");
        }
        if (style.isItalic()) {
            append(out, "3");
        }
        if (style.isUnderline()) {
            append(out, "4");
        }
        if (style.isReverse()) {
            append(out, "7");
        }
        if (style.isStrikethrough()) {
            append(out, "9");
        }
        if (profile != ColorProfile.NO_COLOR) {
            final String fg = colorSgr(style.fg(), true, profile);
            if (!fg.isEmpty()) {
                append(out, fg);
            }
            final String bg = colorSgr(style.bg(), false, profile);
            if (!bg.isEmpty()) {
                append(out, bg);
            }
        }
        return out.toString();
    }

    private static void append(final StringBuilder out, final String part) {
        if (!out.isEmpty()) {
            out.append(';');
        }
        out.append(part);
    }

    /**
     * Encodes a single color as SGR parameters for the given profile.
     *
     * @param color     color to encode
     * @param foreground true for foreground, false for background
     * @param profile   target color profile
     * @return SGR parameters, or {@code ""} when the color is dropped
     */
    public static String colorSgr(final Color color, final boolean foreground, final ColorProfile profile) {
        Objects.requireNonNull(color, "color");
        Objects.requireNonNull(profile, "profile");
        if (color instanceof Color.Default || profile == ColorProfile.NO_COLOR) {
            return "";
        }
        return switch (profile) {
            case NO_COLOR -> "";
            case TRUECOLOR -> switch (color) {
                case Color.Rgb rgb -> (foreground ? "38;2;" : "48;2;")
                        + rgb.r() + ";" + rgb.g() + ";" + rgb.b();
                case Color.Indexed indexed -> (foreground ? "38;5;" : "48;5;") + indexed.index();
                case Color.Ansi ansi -> ansiCode(ansi.index(), foreground);
                case Color.Default ignored -> "";
            };
            case ANSI256 -> switch (color) {
                case Color.Rgb rgb -> (foreground ? "38;5;" : "48;5;")
                        + nearest256(rgb.r(), rgb.g(), rgb.b());
                case Color.Indexed indexed -> (foreground ? "38;5;" : "48;5;") + indexed.index();
                case Color.Ansi ansi -> ansiCode(ansi.index(), foreground);
                case Color.Default ignored -> "";
            };
            case ANSI16 -> switch (color) {
                case Color.Rgb rgb -> ansiCode(nearest16(rgb.r(), rgb.g(), rgb.b()), foreground);
                case Color.Indexed indexed -> {
                    final int[] rgb = Palette.rgbOfIndexed(indexed.index());
                    yield ansiCode(nearest16(rgb[0], rgb[1], rgb[2]), foreground);
                }
                case Color.Ansi ansi -> ansiCode(ansi.index(), foreground);
                case Color.Default ignored -> "";
            };
        };
    }

    private static String ansiCode(final int index, final boolean foreground) {
        if (index < 8) {
            return Integer.toString((foreground ? 30 : 40) + index);
        }
        return Integer.toString((foreground ? 90 : 100) + (index - 8));
    }

    /**
     * Finds the nearest xterm 256-color index (16..255) for an RGB color.
     *
     * @param r red 0..255
     * @param g green 0..255
     * @param b blue 0..255
     * @return palette index 16..255
     */
    public static int nearest256(final int r, final int g, final int b) {
        int best = 16;
        long bestDistance = Long.MAX_VALUE;
        for (int i = 16; i < 256; i++) {
            final int[] rgb = Palette.rgbOfIndexed(i);
            final long distance = distance(r, g, b, rgb[0], rgb[1], rgb[2]);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }

    /**
     * Finds the nearest ANSI-16 color index (0..15) for an RGB color.
     *
     * @param r red 0..255
     * @param g green 0..255
     * @param b blue 0..255
     * @return ANSI index 0..15
     */
    public static int nearest16(final int r, final int g, final int b) {
        int best = 0;
        long bestDistance = Long.MAX_VALUE;
        for (int i = 0; i < 16; i++) {
            final int[] rgb = Palette.rgbOfAnsi(i);
            final long distance = distance(r, g, b, rgb[0], rgb[1], rgb[2]);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }

    private static long distance(final int r1, final int g1, final int b1,
                                 final int r2, final int g2, final int b2) {
        final long dr = r1 - r2;
        final long dg = g1 - g2;
        final long db = b1 - b2;
        return dr * dr + dg * dg + db * db;
    }
}
