package dev.watashi.tui4j.render;

import dev.watashi.tui4j.style.Style;

/**
 * One terminal cell: a code point and the style used to paint it.
 *
 * @param codePoint    Unicode code point (ignored for continuation cells)
 * @param style        cell style, never {@code null}
 * @param continuation true for the second cell of a wide character
 */
public record Cell(int codePoint, Style style, boolean continuation) {

    /** A blank cell with the default style. */
    public static final Cell BLANK = new Cell(' ', Style.of(), false);

    /**
     * Validates and normalizes the components.
     *
     * @param codePoint Unicode code point (ignored for continuation cells)
     * @param style cell style, never {@code null}
     * @param continuation true for the second cell of a wide character
     */
    public Cell {
        if (style == null) {
            style = Style.of();
        }
    }

    /**
     * Creates a normal (non-continuation) cell.
     *
     * @param codePoint code point
     * @param style     style
     * @return the cell
     */
    public static Cell of(final int codePoint, final Style style) {
        return new Cell(codePoint, style, false);
    }

    /**
     * Creates the continuation cell that follows a wide character.
     *
     * @param style style shared with the base cell
     * @return the continuation cell
     */
    public static Cell continuation(final Style style) {
        return new Cell(0, style, true);
    }

    /**
     * Returns whether this cell paints nothing: a space in the default style.
     *
     * @return true for an unpainted blank
     */
    public boolean isInvisibleBlank() {
        return !continuation && codePoint == ' ' && !style.isStyled();
    }

    /**
     * Returns a copy of this cell with a different style.
     *
     * @param newStyle replacement style
     * @return the new cell
     */
    public Cell withStyle(final Style newStyle) {
        return new Cell(codePoint, newStyle, continuation);
    }
}
