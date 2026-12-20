package dev.watashi.tui4j.view;

import dev.watashi.tui4j.render.Cell;
import dev.watashi.tui4j.style.Border;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.style.Width;

import java.util.Objects;

/**
 * Low-level mutable drawing surface handed to {@link View#canvas} painters.
 *
 * <p>Coordinates are zero-based, x to the right and y downwards. Out-of-bounds
 * drawing is silently clipped.
 */
public final class Canvas {

    private final int width;
    private final int height;
    private final Cell[][] grid;

    Canvas(final int width, final int height) {
        this.width = width;
        this.height = height;
        this.grid = new Cell[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                grid[y][x] = Cell.BLANK;
            }
        }
    }

    /**
     * Returns the canvas width.
     *
     * @return canvas columns
     */
    public int width() {
        return width;
    }

    /**
     * Returns the canvas height.
     *
     * @return canvas rows
     */
    public int height() {
        return height;
    }

    /**
     * Paints one code point. Code points of display width 2 occupy this cell
     * and the next one; width-0 code points are ignored. A wide character that
     * does not fit before the right edge is dropped.
     *
     * @param x         column
     * @param y         row
     * @param codePoint code point to paint
     * @param style     style, or {@code null} for the default
     * @return this canvas
     */
    public Canvas set(final int x, final int y, final int codePoint, final Style style) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            return this;
        }
        final Style ink = style == null ? Style.of() : style;
        final int w = Width.of(codePoint);
        if (w == 0) {
            return this;
        }
        if (w == 2) {
            if (x + 1 >= width) {
                return this;
            }
            grid[y][x] = Cell.of(codePoint, ink);
            grid[y][x + 1] = Cell.continuation(ink);
            return this;
        }
        grid[y][x] = Cell.of(codePoint, ink);
        return this;
    }

    /**
     * Paints text starting at a position, advancing by display width.
     *
     * @param x     start column
     * @param y     row
     * @param text  text to paint
     * @param style style, or {@code null} for the default
     * @return this canvas
     */
    public Canvas text(int x, final int y, final String text, final Style style) {
        Objects.requireNonNull(text, "text");
        for (int i = 0; i < text.length(); ) {
            final int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            final int w = Width.of(cp);
            if (w == 0) {
                continue;
            }
            set(x, y, cp, style);
            x += w;
        }
        return this;
    }

    /**
     * Fills a rectangle with one code point.
     *
     * @param x         left column
     * @param y         top row
     * @param w         width in cells
     * @param h         height in rows
     * @param codePoint fill code point
     * @param style     style, or {@code null} for the default
     * @return this canvas
     */
    public Canvas fill(final int x, final int y, final int w, final int h, final int codePoint, final Style style) {
        for (int row = y; row < y + h; row++) {
            for (int col = x; col < x + w; col++) {
                set(col, row, codePoint, style);
            }
        }
        return this;
    }

    /**
     * Draws a horizontal line.
     *
     * @param x         start column
     * @param y         row
     * @param w         length in cells
     * @param codePoint line glyph
     * @param style     style, or {@code null} for the default
     * @return this canvas
     */
    public Canvas hline(final int x, final int y, final int w, final int codePoint, final Style style) {
        return fill(x, y, w, 1, codePoint, style);
    }

    /**
     * Draws a vertical line.
     *
     * @param x         column
     * @param y         start row
     * @param h         length in rows
     * @param codePoint line glyph
     * @param style     style, or {@code null} for the default
     * @return this canvas
     */
    public Canvas vline(final int x, final int y, final int h, final int codePoint, final Style style) {
        return fill(x, y, 1, h, codePoint, style);
    }

    /**
     * Draws a rectangular box using the glyphs of a border set.
     *
     * @param x      left column
     * @param y      top row
     * @param w      total width including edges
     * @param h      total height including edges
     * @param border border glyph set, {@code null} or {@link Border#NONE} draws nothing
     * @param style  style, or {@code null} for the default
     * @return this canvas
     */
    public Canvas box(final int x, final int y, final int w, final int h, final Border border, final Style style) {
        if (border == null || border == Border.NONE || w <= 0 || h <= 0) {
            return this;
        }
        if (h == 1) {
            hline(x, y, w, border.top(), style);
            return this;
        }
        hline(x, y, w, border.top(), style);
        hline(x, y + h - 1, w, border.bottom(), style);
        if (w == 1) {
            vline(x, y, h, border.left(), style);
            return this;
        }
        vline(x, y, h, border.left(), style);
        vline(x + w - 1, y, h, border.right(), style);
        set(x, y, border.topLeft(), style);
        set(x + w - 1, y, border.topRight(), style);
        set(x, y + h - 1, border.bottomLeft(), style);
        set(x + w - 1, y + h - 1, border.bottomRight(), style);
        return this;
    }

    /**
     * Paints another view onto this canvas at a position, preserving its
     * cells and styles. Parts outside the canvas are clipped. This is how
     * widgets (table, progress bar, list) are embedded inside a larger
     * canvas-drawn layout.
     *
     * @param x    left column of the view
     * @param y    top row of the view
     * @param view view to paint
     * @return this canvas
     */
    public Canvas draw(final int x, final int y, final View view) {
        Objects.requireNonNull(view, "view");
        for (int row = 0; row < view.height(); row++) {
            final int targetY = y + row;
            if (targetY < 0 || targetY >= height) {
                continue;
            }
            for (int col = 0; col < view.width(); col++) {
                final int targetX = x + col;
                if (targetX < 0 || targetX >= width) {
                    continue;
                }
                grid[targetY][targetX] = view.cellAt(col, row);
            }
        }
        return this;
    }

    /**
     * Returns the painted cell at a position.
     *
     * @param x column
     * @param y row
     * @return the cell, or blank when out of bounds
     */
    public Cell cellAt(final int x, final int y) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            return Cell.BLANK;
        }
        return grid[y][x];
    }
}
