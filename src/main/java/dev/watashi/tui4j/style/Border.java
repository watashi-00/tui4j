package dev.watashi.tui4j.style;

/**
 * Border character sets. Each constant supplies the eight glyphs needed to
 * draw a rectangular frame; {@link #NONE} means no border is drawn.
 */
public enum Border {
    /** No border. */
    NONE(' ', ' ', ' ', ' ', ' ', ' ', ' ', ' '),
    /** Single-line box drawing characters. */
    NORMAL('\u250C', '\u2500', '\u2510', '\u2502', '\u2518', '\u2500', '\u2514', '\u2502'),
    /** Rounded corners. */
    ROUNDED('\u256D', '\u2500', '\u256E', '\u2502', '\u256F', '\u2500', '\u2570', '\u2502'),
    /** Double-line box drawing characters. */
    DOUBLE('\u2554', '\u2550', '\u2557', '\u2551', '\u255D', '\u2550', '\u255A', '\u2551'),
    /** Heavy box drawing characters. */
    THICK('\u250F', '\u2501', '\u2513', '\u2503', '\u251B', '\u2501', '\u2517', '\u2503'),
    /** Block element border. */
    BLOCK('\u2588', '\u2580', '\u2588', '\u258C', '\u2588', '\u2584', '\u2588', '\u2590'),
    /** Invisible border drawn as spaces. */
    HIDDEN(' ', ' ', ' ', ' ', ' ', ' ', ' ', ' ');

    private final char topLeft;
    private final char top;
    private final char topRight;
    private final char right;
    private final char bottomRight;
    private final char bottom;
    private final char bottomLeft;
    private final char left;

    Border(final char topLeft, final char top, final char topRight, final char right,
           final char bottomRight, final char bottom, final char bottomLeft, final char left) {
        this.topLeft = topLeft;
        this.top = top;
        this.topRight = topRight;
        this.right = right;
        this.bottomRight = bottomRight;
        this.bottom = bottom;
        this.bottomLeft = bottomLeft;
        this.left = left;
    }

    /**
     * Returns the top-left corner glyph.
     *
     * @return top-left corner glyph
     */
    public char topLeft() {
        return topLeft;
    }

    /**
     * Returns the top horizontal edge glyph.
     *
     * @return horizontal edge glyph
     */
    public char top() {
        return top;
    }

    /**
     * Returns the top-right corner glyph.
     *
     * @return top-right corner glyph
     */
    public char topRight() {
        return topRight;
    }

    /**
     * Returns the right vertical edge glyph.
     *
     * @return right edge glyph
     */
    public char right() {
        return right;
    }

    /**
     * Returns the bottom-right corner glyph.
     *
     * @return bottom-right corner glyph
     */
    public char bottomRight() {
        return bottomRight;
    }

    /**
     * Returns the bottom horizontal edge glyph.
     *
     * @return horizontal bottom edge glyph
     */
    public char bottom() {
        return bottom;
    }

    /**
     * Returns the bottom-left corner glyph.
     *
     * @return bottom-left corner glyph
     */
    public char bottomLeft() {
        return bottomLeft;
    }

    /**
     * Returns the left vertical edge glyph.
     *
     * @return left edge glyph
     */
    public char left() {
        return left;
    }
}
