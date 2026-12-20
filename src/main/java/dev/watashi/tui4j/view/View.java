package dev.watashi.tui4j.view;

import dev.watashi.tui4j.render.Cell;
import dev.watashi.tui4j.style.Align;
import dev.watashi.tui4j.style.Border;
import dev.watashi.tui4j.style.Color;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.style.Transform;
import dev.watashi.tui4j.style.Width;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * An immutable rectangular grid of styled cells.
 *
 * <p>Views are composed with {@link #text}, {@link #column}, {@link #row} and
 * {@link #canvas}, laid out with {@link #place}, and decorated with
 * {@link #style(Style)}. Composition pads smaller operands so the result is
 * always a full rectangle; wide characters occupy a base cell and a
 * continuation cell.
 */
public final class View {

    /** The empty 0×0 view. */
    public static final View EMPTY = new View(new Cell[0][0], 0, 0);

    /**
     * One row of a view with its plain text and cells.
     *
     * @param text  row text without continuation cells
     * @param cells row cells, width long
     */
    public record Line(String text, List<Cell> cells) {
        /**
         * Validates and normalizes the components.
         *
         * @param text row text without continuation cells
         * @param cells row cells, width long
         */
        public Line {
            cells = List.copyOf(cells);
        }
    }

    private final Cell[][] grid;
    private final int width;
    private final int height;

    private View(final Cell[][] grid, final int width, final int height) {
        this.width = width;
        this.height = height;
        this.grid = new Cell[height][];
        for (int y = 0; y < height; y++) {
            final Cell[] source = grid[y];
            final Cell[] copy = new Cell[width];
            for (int x = 0; x < width; x++) {
                copy[x] = x < source.length && source[x] != null ? source[x] : Cell.BLANK;
            }
            this.grid[y] = copy;
        }
    }

    static View fromGrid(final Cell[][] grid, final int width, final int height) {
        return new View(grid, width, height);
    }

    /**
     * Creates a text view using the default style. {@code "\n"} splits lines; a
     * trailing newline produces a trailing empty line, and a trailing
     * {@code "\r"} on each line is removed. The empty string yields
     * {@link #EMPTY}.
     *
     * @param text text to display
     * @return the view
     */
    public static View text(final String text) {
        Objects.requireNonNull(text, "text");
        if (text.isEmpty()) {
            return EMPTY;
        }
        final String[] parts = text.split("\n", -1);
        final List<List<Cell>> raw = new ArrayList<>(parts.length);
        int width = 0;
        for (final String part : parts) {
            final String line = part.endsWith("\r") ? part.substring(0, part.length() - 1) : part;
            final List<Cell> cells = textCells(line);
            width = Math.max(width, cells.size());
            raw.add(cells);
        }
        final int height = raw.size();
        final Cell[][] grid = new Cell[height][width];
        for (int y = 0; y < height; y++) {
            final List<Cell> cells = raw.get(y);
            for (int x = 0; x < width; x++) {
                grid[y][x] = x < cells.size() ? cells.get(x) : Cell.BLANK;
            }
        }
        return new View(grid, width, height);
    }

    private static List<Cell> textCells(final String line) {
        final List<Cell> cells = new ArrayList<>(line.length());
        for (int i = 0; i < line.length(); ) {
            final int cp = line.codePointAt(i);
            i += Character.charCount(cp);
            final int w = Width.of(cp);
            if (w == 0) {
                continue;
            }
            final Style style = Style.of();
            if (w == 2) {
                cells.add(Cell.of(cp, style));
                cells.add(Cell.continuation(style));
            } else {
                cells.add(Cell.of(cp, style));
            }
        }
        return cells;
    }

    /**
     * Stacks views vertically, top-aligned. Shorter children are padded with
     * blank cells on the right to the widest child.
     *
     * @param children views to stack
     * @return the composed view
     */
    public static View column(final View... children) {
        Objects.requireNonNull(children, "children");
        int width = 0;
        int height = 0;
        for (final View child : children) {
            Objects.requireNonNull(child, "child");
            width = Math.max(width, child.width);
            height += child.height;
        }
        if (width == 0 && height == 0) {
            return EMPTY;
        }
        final Cell[][] grid = blankGrid(width, height);
        int y = 0;
        for (final View child : children) {
            copyInto(child, grid, 0, y, 0, 0, width, height);
            y += child.height;
        }
        return new View(grid, width, height);
    }

    /**
     * Places views side by side, left-aligned. Shorter children are padded with
     * blank rows below to the tallest child.
     *
     * @param children views to place
     * @return the composed view
     */
    public static View row(final View... children) {
        Objects.requireNonNull(children, "children");
        int height = 0;
        int width = 0;
        for (final View child : children) {
            Objects.requireNonNull(child, "child");
            height = Math.max(height, child.height);
            width += child.width;
        }
        if (height == 0) {
            return EMPTY;
        }
        final Cell[][] grid = blankGrid(width, height);
        int x = 0;
        for (final View child : children) {
            copyInto(child, grid, x, 0, 0, 0, width, height);
            x += child.width;
        }
        return new View(grid, width, height);
    }

    /**
     * Creates a view by painting on a mutable canvas.
     *
     * @param width  canvas width in cells, non-negative
     * @param height canvas height in rows, non-negative
     * @param painter drawing callback
     * @return the painted view
     */
    public static View canvas(final int width, final int height, final Consumer<Canvas> painter) {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException("canvas size must be non-negative");
        }
        Objects.requireNonNull(painter, "painter");
        final Canvas canvas = new Canvas(width, height);
        painter.accept(canvas);
        final Cell[][] grid = new Cell[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                grid[y][x] = canvas.cellAt(x, y);
            }
        }
        return new View(grid, width, height);
    }

    /**
     * Returns the view width.
     *
     * @return width in terminal cells
     */
    public int width() {
        return width;
    }

    /**
     * Returns the view height.
     *
     * @return height in terminal rows
     */
    public int height() {
        return height;
    }

    /**
     * Returns the cell at a position, or a blank cell when out of bounds.
     *
     * @param x column
     * @param y row
     * @return the cell
     */
    public Cell cellAt(final int x, final int y) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            return Cell.BLANK;
        }
        return grid[y][x];
    }

    /**
     * Returns the rows of this view for introspection.
     *
     * @return immutable list of rows
     */
    public List<Line> lines() {
        final List<Line> result = new ArrayList<>(height);
        for (int y = 0; y < height; y++) {
            final StringBuilder text = new StringBuilder(width);
            final List<Cell> cells = new ArrayList<>(width);
            for (int x = 0; x < width; x++) {
                final Cell cell = grid[y][x];
                cells.add(cell);
                if (!cell.continuation()) {
                    text.appendCodePoint(cell.codePoint());
                }
            }
            result.add(new Line(text.toString(), cells));
        }
        return List.copyOf(result);
    }

    /**
     * Returns the view as plain text with no escape sequences, lines joined by
     * {@code "\n"}. Trailing blank padding is preserved.
     *
     * @return plain text
     */
    public String plain() {
        final StringBuilder out = new StringBuilder();
        for (int y = 0; y < height; y++) {
            if (y > 0) {
                out.append('\n');
            }
            int end = width;
            while (end > 0 && grid[y][end - 1].isInvisibleBlank()) {
                end--;
            }
            for (int x = 0; x < end; x++) {
                final Cell cell = grid[y][x];
                if (!cell.continuation()) {
                    out.appendCodePoint(cell.codePoint());
                }
            }
        }
        return out.toString();
    }

    /**
     * Places this view inside an explicit box, aligned horizontally and
     * vertically. Content that does not fit is clipped.
     *
     * @param boxWidth   resulting width in cells, non-negative
     * @param boxHeight  resulting height in rows, non-negative
     * @param horizontal horizontal alignment (vertical values map to left)
     * @param vertical   vertical alignment (horizontal values map to top)
     * @return the placed view
     */
    public View place(final int boxWidth, final int boxHeight, final Align horizontal, final Align vertical) {
        if (boxWidth < 0 || boxHeight < 0) {
            throw new IllegalArgumentException("box size must be non-negative");
        }
        Objects.requireNonNull(horizontal, "horizontal");
        Objects.requireNonNull(vertical, "vertical");
        if (boxWidth == 0 && boxHeight == 0) {
            return EMPTY;
        }
        final Cell[][] out = blankGrid(boxWidth, boxHeight);
        final int offsetX = alignOffset(boxWidth, width, horizontal.asHorizontal());
        final int offsetY = alignOffset(boxHeight, height, vertical.asVertical());
        copyInto(this, out, offsetX, offsetY, 0, 0, boxWidth, boxHeight);
        return new View(out, boxWidth, boxHeight);
    }

    /**
     * Returns a restyled copy of this view. See the class documentation of
     * {@link Style} for the box model; the style's colors and attributes are
     * inherited by content cells unless the cell already specifies its own.
     *
     * @param style style to apply
     * @return the styled view
     */
    public View style(final Style style) {
        Objects.requireNonNull(style, "style");
        final View transformed = style.transform() == null ? this : applyTransform(style.transform());
        final int gw = transformed.width;
        final int gh = transformed.height;

        Cell[][] src = transformed.grid;
        int boxW;
        if (style.width() != null) {
            boxW = style.width();
        } else if (style.maxWidth() != null && gw > style.maxWidth()) {
            src = wrapGrid(transformed.grid, gw, gh, style.maxWidth());
            boxW = style.maxWidth();
        } else {
            boxW = gw;
        }
        final int srcW = boxW > 0 && src.length > 0 ? src[0].length : (style.maxWidth() != null && gw > style.maxWidth() ? boxW : gw);
        final int contentH = src.length;

        final int boxH;
        if (style.height() != null) {
            boxH = style.height();
        } else if (style.maxHeight() != null) {
            boxH = Math.min(contentH, style.maxHeight());
        } else {
            boxH = contentH;
        }

        final Style ink = inkOf(style);
        final Cell inkBlank = Cell.of(' ', ink);
        final Cell[][] contentBox = fillGrid(boxW, boxH, inkBlank);
        final int offsetX = alignOffset(boxW, srcW, style.alignH());
        final int offsetY = alignOffset(boxH, contentH, style.alignV());
        for (int y = 0; y < src.length; y++) {
            final int dy = offsetY + y;
            if (dy < 0 || dy >= boxH) {
                continue;
            }
            for (int x = 0; x < src[y].length; x++) {
                final int dx = offsetX + x;
                if (dx < 0 || dx >= boxW) {
                    continue;
                }
                final Cell cell = src[y][x];
                contentBox[dy][dx] = cell.withStyle(mergeInk(ink, cell.style()));
            }
        }

        final int padW = boxW + style.padLeft() + style.padRight();
        final int padH = boxH + style.padTop() + style.padBottom();
        Cell[][] area = fillGrid(padW, padH, inkBlank);
        paste(contentBox, area, style.padLeft(), style.padTop());

        final Border border = style.border();
        if (border != null) {
            final Style borderInk = inkWithFg(ink,
                    style.borderColor() instanceof Color.Default ? ink.fg() : style.borderColor());
            final Cell h = Cell.of(border.top(), borderInk);
            final Cell bottomH = Cell.of(border.bottom(), borderInk);
            final Cell v = Cell.of(border.left(), borderInk);
            final Cell vRight = Cell.of(border.right(), borderInk);
            final Cell[][] framed = fillGrid(padW + 2, padH + 2, inkBlank);
            paste(area, framed, 1, 1);
            for (int x = 0; x < padW; x++) {
                framed[0][x + 1] = h;
                framed[padH + 1][x + 1] = bottomH;
            }
            for (int y = 0; y < padH; y++) {
                framed[y + 1][0] = v;
                framed[y + 1][padW + 1] = vRight;
            }
            if (style.borderTitle() != null && padW >= 6) {
                final String label = "┤ " + style.borderTitle() + " ├";
                int x = 2;
                for (int i = 0; i < label.length() && x <= padW; i++) {
                    final int cp = label.codePointAt(i);
                    if (Character.isSupplementaryCodePoint(cp)) {
                        i++;
                    }
                    framed[0][x++] = Cell.of(cp, borderInk);
                }
            }
            framed[0][0] = Cell.of(border.topLeft(), borderInk);
            framed[0][padW + 1] = Cell.of(border.topRight(), borderInk);
            framed[padH + 1][0] = Cell.of(border.bottomLeft(), borderInk);
            framed[padH + 1][padW + 1] = Cell.of(border.bottomRight(), borderInk);
            area = framed;
        }

        final int mTop = style.marginTop();
        final int mRight = style.marginRight();
        final int mBottom = style.marginBottom();
        final int mLeft = style.marginLeft();
        final int areaW = padW + (border != null ? 2 : 0);
        final int areaH = padH + (border != null ? 2 : 0);
        final int outW = areaW + mLeft + mRight;
        final int outH = areaH + mTop + mBottom;
        final Cell[][] out = blankGrid(outW, outH);
        paste(area, out, mLeft, mTop);
        return new View(out, outW, outH);
    }

    // ------------------------------------------------------------------
    // Internals
    // ------------------------------------------------------------------

    private View applyTransform(final Transform transform) {
        return switch (transform) {
            case UPPERCASE, LOWERCASE -> {
                final Cell[][] out = new Cell[height][width];
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        final Cell cell = grid[y][x];
                        if (cell.continuation()) {
                            out[y][x] = cell;
                        } else {
                            final int cp = transform == Transform.UPPERCASE
                                    ? Character.toUpperCase(cell.codePoint())
                                    : Character.toLowerCase(cell.codePoint());
                            out[y][x] = new Cell(cp, cell.style(), false);
                        }
                    }
                }
                yield new View(out, width, height);
            }
            case TRIM -> {
                final int[] starts = new int[height];
                final int[] ends = new int[height];
                int newWidth = 0;
                for (int y = 0; y < height; y++) {
                    int start = 0;
                    int end = width;
                    while (start < end && isSpaceCell(grid[y][start])) {
                        start++;
                    }
                    while (end > start && isSpaceCell(grid[y][end - 1])) {
                        end--;
                    }
                    starts[y] = start;
                    ends[y] = end;
                    newWidth = Math.max(newWidth, end - start);
                }
                final Cell[][] out = blankGrid(newWidth, height);
                for (int y = 0; y < height; y++) {
                    for (int x = starts[y]; x < ends[y]; x++) {
                        out[y][x - starts[y]] = grid[y][x];
                    }
                }
                yield new View(out, newWidth, height);
            }
        };
    }

    private static boolean isSpaceCell(final Cell cell) {
        return !cell.continuation() && cell.codePoint() == ' ';
    }

    private static Cell[][] wrapGrid(final Cell[][] src, final int gw, final int gh, final int limit) {
        if (limit <= 0 || gw == 0) {
            return new Cell[0][0];
        }
        final int chunks = (gw + limit - 1) / limit;
        final Cell[][] out = blankGrid(limit, gh * chunks);
        int row = 0;
        for (int y = 0; y < gh; y++) {
            for (int chunk = 0; chunk < chunks; chunk++) {
                final int start = chunk * limit;
                for (int i = 0; i < limit; i++) {
                    final int sx = start + i;
                    if (sx >= gw) {
                        continue;
                    }
                    final Cell cell = src[y][sx];
                    if (i == 0 && cell.continuation()) {
                        continue;
                    }
                    if (i == limit - 1 && !cell.continuation() && sx + 1 < gw
                            && src[y][sx + 1].continuation()) {
                        continue;
                    }
                    out[row][i] = cell;
                }
                row++;
            }
        }
        return out;
    }

    private static Style inkOf(final Style s) {
        return Style.ink(s.fg(), s.bg(), s.isBold(), s.isFaint(), s.isItalic(), s.isUnderline(),
                s.isReverse(), s.isStrikethrough());
    }

    private static Style inkWithFg(final Style ink, final Color fg) {
        return Style.ink(fg, ink.bg(), ink.isBold(), ink.isFaint(), ink.isItalic(), ink.isUnderline(),
                ink.isReverse(), ink.isStrikethrough());
    }

    private static Style mergeInk(final Style parent, final Style child) {
        final Color fg = child.fg() instanceof Color.Default ? parent.fg() : child.fg();
        final Color bg = child.bg() instanceof Color.Default ? parent.bg() : child.bg();
        return Style.ink(fg, bg,
                parent.isBold() || child.isBold(),
                parent.isFaint() || child.isFaint(),
                parent.isItalic() || child.isItalic(),
                parent.isUnderline() || child.isUnderline(),
                parent.isReverse() || child.isReverse(),
                parent.isStrikethrough() || child.isStrikethrough());
    }

    private static Cell[][] blankGrid(final int width, final int height) {
        return fillGrid(width, height, Cell.BLANK);
    }

    private static Cell[][] fillGrid(final int width, final int height, final Cell fill) {
        final Cell[][] grid = new Cell[Math.max(0, height)][Math.max(0, width)];
        for (int y = 0; y < grid.length; y++) {
            for (int x = 0; x < grid[y].length; x++) {
                grid[y][x] = fill;
            }
        }
        return grid;
    }

    private static void paste(final Cell[][] src, final Cell[][] dst, final int originX, final int originY) {
        for (int y = 0; y < src.length; y++) {
            final int dy = originY + y;
            if (dy < 0 || dy >= dst.length) {
                continue;
            }
            for (int x = 0; x < src[y].length; x++) {
                final int dx = originX + x;
                if (dx < 0 || dx >= dst[dy].length) {
                    continue;
                }
                dst[dy][dx] = src[y][x];
            }
        }
    }

    private static void copyInto(final View view, final Cell[][] dst, final int originX, final int originY,
                                 final int srcX, final int srcY, final int maxW, final int maxH) {
        for (int y = 0; y < view.height; y++) {
            final int dy = originY + y;
            if (dy < 0 || dy >= maxH || dy >= dst.length) {
                continue;
            }
            for (int x = 0; x < view.width; x++) {
                final int dx = originX + x;
                if (dx < 0 || dx >= maxW || dx >= dst[dy].length) {
                    continue;
                }
                dst[dy][dx] = view.grid[srcY + y][srcX + x];
            }
        }
    }

    private static int alignOffset(final int container, final int content, final Align align) {
        return switch (align) {
            case LEFT, TOP -> 0;
            case CENTER, MIDDLE -> Math.max(0, (container - content) / 2);
            case RIGHT, BOTTOM -> Math.max(0, container - content);
        };
    }
}
