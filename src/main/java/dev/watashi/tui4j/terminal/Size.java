package dev.watashi.tui4j.terminal;

/**
 * Terminal dimensions in cells.
 *
 * @param columns number of columns (width)
 * @param rows    number of rows (height)
 */
public record Size(int columns, int rows) {

    /** A zero-sized terminal, as reported by non-interactive streams. */
    public static final Size ZERO = new Size(0, 0);

    /**
     * Validates and normalizes the components.
     *
     * @param columns number of columns (width)
     * @param rows number of rows (height)
     */
    public Size {
        if (columns < 0) {
            throw new IllegalArgumentException("columns must not be negative: " + columns);
        }
        if (rows < 0) {
            throw new IllegalArgumentException("rows must not be negative: " + rows);
        }
    }

    /**
     * Returns whether either dimension is zero.
     *
     * @return true if the size has no cells
     */
    public boolean isEmpty() {
        return columns == 0 || rows == 0;
    }
}
