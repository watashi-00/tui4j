package dev.watashi.tui4j.render;

import dev.watashi.tui4j.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * A mutable rectangular grid of {@link Cell}s used to rasterize views.
 */
public final class Surface {

    private final int width;
    private final int height;
    private final Cell[][] rows;

    /**
     * Creates a surface filled with blank cells.
     *
     * @param width  columns, non-negative
     * @param height rows, non-negative
     */
    public Surface(final int width, final int height) {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException("surface size must be non-negative");
        }
        this.width = width;
        this.height = height;
        this.rows = new Cell[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                rows[y][x] = Cell.BLANK;
            }
        }
    }

    /**
     * Returns the surface width.
     *
     * @return columns
     */
    public int width() {
        return width;
    }

    /**
     * Returns the surface height.
     *
     * @return rows
     */
    public int height() {
        return height;
    }

    /**
     * Returns the cell at a position; out-of-bounds reads return blank.
     *
     * @param x column
     * @param y row
     * @return the cell
     */
    public Cell get(final int x, final int y) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            return Cell.BLANK;
        }
        return rows[y][x];
    }

    /**
     * Writes a cell; out-of-bounds writes are ignored.
     *
     * @param x    column
     * @param y    row
     * @param cell cell to store
     */
    public void set(final int x, final int y, final Cell cell) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            return;
        }
        rows[y][x] = cell;
    }

    /**
     * Returns a row as an immutable list.
     *
     * @param y row index
     * @return cells of the row
     */
    public List<Cell> row(final int y) {
        if (y < 0 || y >= height) {
            return List.of();
        }
        final List<Cell> out = new ArrayList<>(width);
        for (int x = 0; x < width; x++) {
            out.add(rows[y][x]);
        }
        return List.copyOf(out);
    }

    /**
     * Fills the whole surface with one cell.
     *
     * @param cell fill cell
     */
    public void fill(final Cell cell) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                rows[y][x] = cell;
            }
        }
    }

    /**
     * Copies the top-left portion of a view onto this surface, clipping at the
     * surface bounds. A wide character that would straddle the right edge is
     * dropped.
     *
     * @param view view to draw
     * @param originX destination column of the view's left edge
     * @param originY destination row of the view's top edge
     */
    public void blit(final View view, final int originX, final int originY) {
        for (int vy = 0; vy < view.height(); vy++) {
            final int dy = originY + vy;
            if (dy < 0 || dy >= height) {
                continue;
            }
            for (int vx = 0; vx < view.width(); vx++) {
                final int dx = originX + vx;
                if (dx < 0 || dx >= width) {
                    continue;
                }
                final Cell cell = view.cellAt(vx, vy);
                if (!cell.continuation() && dx + 1 >= width && isWideBase(view, vx, vy)) {
                    rows[dy][dx] = Cell.BLANK;
                    continue;
                }
                rows[dy][dx] = cell;
            }
        }
    }

    private static boolean isWideBase(final View view, final int x, final int y) {
        return x + 1 < view.width() && view.cellAt(x + 1, y).continuation();
    }
}
