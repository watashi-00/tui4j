package dev.watashi.tui4j.style;

/**
 * Horizontal and vertical alignment inside a box.
 */
public enum Align {
    /** Align to the leading (left) edge. */
    LEFT,
    /** Center horizontally. */
    CENTER,
    /** Align to the trailing (right) edge. */
    RIGHT,
    /** Align to the top edge. */
    TOP,
    /** Center vertically. */
    MIDDLE,
    /** Align to the bottom edge. */
    BOTTOM;

    /**
     * Returns whether this constant is a horizontal alignment.
     *
     * @return true for {@link #LEFT}, {@link #CENTER} and {@link #RIGHT}
     */
    public boolean isHorizontal() {
        return this == LEFT || this == CENTER || this == RIGHT;
    }

    /**
     * Returns whether this constant is a vertical alignment.
     *
     * @return true for {@link #TOP}, {@link #CENTER} and {@link #MIDDLE}
     *         and {@link #BOTTOM}
     */
    public boolean isVertical() {
        return this == TOP || this == MIDDLE || this == BOTTOM;
    }

    /**
     * Resolves a vertical alignment, mapping horizontal values to
     * {@link #TOP}.
     *
     * @return vertical alignment
     */
    public Align asVertical() {
        return isVertical() ? this : TOP;
    }

    /**
     * Resolves a horizontal alignment, mapping vertical values to
     * {@link #LEFT}.
     *
     * @return horizontal alignment
     */
    public Align asHorizontal() {
        return isHorizontal() ? this : LEFT;
    }
}
