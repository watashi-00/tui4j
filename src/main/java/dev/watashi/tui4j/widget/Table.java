package dev.watashi.tui4j.widget;

import dev.watashi.tui4j.style.Color;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.style.Width;
import dev.watashi.tui4j.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Tabular widget with width-aware columns, truncation and optional zebra
 * striping.
 */
public final class Table {

    /**
     * Column definition.
     *
     * @param title column header text
     * @param width fixed width in cells, or zero/negative for automatic width
     */
    public record Column(String title, int width) {
        /**
         * Validates and normalizes the components.
         *
         * @param title column header text
         * @param width fixed width in cells, or zero/negative for automatic width
         */
        public Column {
            title = title == null ? "" : title;
        }

        /**
         * Creates an auto-width column.
         *
         * @param title header text
         * @return column definition
         */
        public static Column of(final String title) {
            return new Column(title, 0);
        }

        /**
         * Creates a fixed-width column.
         *
         * @param title header text
         * @param width width in cells
         * @return column definition
         */
        public static Column of(final String title, final int width) {
            return new Column(title, width);
        }
    }

    /**
     * Table state.
     *
     * @param columns       column definitions
     * @param rows          data rows; shorter rows are padded with empty cells
     * @param zebra         whether odd rows are dimmed
     * @param headerStyle   style applied to the header row
     * @param selectedIndex index of the selected row, or -1 for none; the
     *                      selection style is painted across the whole row
     * @param selectedStyle style for the selected row; per-cell foreground
     *                      colors are kept, the selection background and
     *                      attributes are merged in
     * @param maxRows       maximum data rows rendered, or 0 for all; the
     *                      window scrolls to keep the selected row visible
     * @param cellStyles    optional per-cell styles, parallel to
     *                      {@code rows}; missing rows/cells and {@code null}
     *                      entries render with the default style
     */
    public record State(List<Column> columns, List<List<String>> rows, boolean zebra, Style headerStyle,
                        int selectedIndex, Style selectedStyle, int maxRows,
                        List<List<Style>> cellStyles) {

        /**
         * Validates and normalizes the components.
         *
         * @param columns column definitions
         * @param rows data rows; shorter rows are padded with empty cells
         * @param zebra whether odd rows are dimmed
         * @param headerStyle style applied to the header row
         * @param selectedIndex index of the selected row, or -1 for none; the * selection style is painted across the whole row
         * @param selectedStyle style for the selected row; per-cell foreground * colors are kept, the selection background and * attributes are merged in
         * @param maxRows maximum data rows rendered, or 0 for all; the * window scrolls to keep the selected row visible
         * @param cellStyles optional per-cell styles, parallel to * {@code rows}; missing rows/cells and {@code null} * entries render with the default style
         */
        public State {
            columns = List.copyOf(Objects.requireNonNull(columns, "columns"));
            Objects.requireNonNull(rows, "rows");
            final List<List<String>> copy = new ArrayList<>(rows.size());
            for (final List<String> row : rows) {
                if (row == null) {
                    copy.add(List.of());
                } else {
                    final List<String> cells = new ArrayList<>(row.size());
                    for (final String cell : row) {
                        cells.add(cell == null ? "" : cell);
                    }
                    copy.add(List.copyOf(cells));
                }
            }
            rows = List.copyOf(copy);
            headerStyle = headerStyle == null ? Style.of().bold() : headerStyle;
            selectedStyle = selectedStyle == null ? Style.of().reverse() : selectedStyle;
            maxRows = Math.max(0, maxRows);
            if (cellStyles == null) {
                cellStyles = List.of();
            } else {
                final List<List<Style>> stylesCopy = new ArrayList<>(cellStyles.size());
                for (final List<Style> rowStyles : cellStyles) {
                    stylesCopy.add(rowStyles == null ? List.of()
                            : java.util.Collections.unmodifiableList(new ArrayList<>(rowStyles)));
                }
                cellStyles = List.copyOf(stylesCopy);
            }
        }

        /**
         * Creates table state without selection, row limit or cell styles.
         *
         * @param columns     column definitions
         * @param rows        data rows
         * @param zebra       whether odd rows are dimmed
         * @param headerStyle style applied to the header row
         */
        public State(final List<Column> columns, final List<List<String>> rows,
                     final boolean zebra, final Style headerStyle) {
            this(columns, rows, zebra, headerStyle, -1, null, 0, List.of());
        }

        /**
         * Creates an empty table with columns.
         *
         * @param columns columns
         * @return table state
         */
        public static State of(final Column... columns) {
            return new State(List.of(columns), List.of(), false, Style.of().bold());
        }

        /**
         * Returns a copy with additional rows.
         *
         * @param newRows rows to append
         * @return new state
         */
        @SafeVarargs
        public final State withRows(final List<String>... newRows) {
            final List<List<String>> all = new ArrayList<>(rows);
            for (final List<String> row : newRows) {
                all.add(row);
            }
            return new State(columns, all, zebra, headerStyle, selectedIndex, selectedStyle, maxRows, cellStyles);
        }

        /**
         * Returns a copy with additional rows from arrays.
         *
         * @param newRows rows to append, each an array of cell strings
         * @return new state
         */
        public State addRows(final String[]... newRows) {
            final List<List<String>> all = new ArrayList<>(rows);
            for (final String[] row : newRows) {
                if (row == null) {
                    all.add(List.of());
                    continue;
                }
                final List<String> cells = new ArrayList<>(row.length);
                for (final String cell : row) {
                    cells.add(cell == null ? "" : cell);
                }
                all.add(List.copyOf(cells));
            }
            return new State(columns, all, zebra, headerStyle, selectedIndex, selectedStyle, maxRows, cellStyles);
        }

        /**
         * Returns a copy with zebra striping toggled.
         *
         * @param newZebra whether odd rows are dimmed
         * @return new state
         */
        public State withZebra(final boolean newZebra) {
            return new State(columns, rows, newZebra, headerStyle, selectedIndex, selectedStyle, maxRows, cellStyles);
        }

        /**
         * Returns a copy with a different header style.
         *
         * @param newHeaderStyle header style
         * @return new state
         */
        public State withHeaderStyle(final Style newHeaderStyle) {
            return new State(columns, rows, zebra, newHeaderStyle, selectedIndex, selectedStyle, maxRows, cellStyles);
        }

        /**
         * Returns a copy with the selected row set, keeping the current
         * selection style.
         *
         * @param newSelectedIndex row index, or -1 for no selection
         * @return new state
         */
        public State withSelectedIndex(final int newSelectedIndex) {
            return new State(columns, rows, zebra, headerStyle, newSelectedIndex, selectedStyle, maxRows, cellStyles);
        }

        /**
         * Returns a copy with a different selection style.
         *
         * @param newSelectedStyle selection style
         * @return new state
         */
        public State withSelectedStyle(final Style newSelectedStyle) {
            return new State(columns, rows, zebra, headerStyle, selectedIndex, newSelectedStyle, maxRows, cellStyles);
        }

        /**
         * Returns a copy rendering at most {@code newMaxRows} data rows
         * (0 renders all), scrolling to keep the selection visible.
         *
         * @param newMaxRows row limit, 0 for unlimited
         * @return new state
         */
        public State withMaxRows(final int newMaxRows) {
            return new State(columns, rows, zebra, headerStyle, selectedIndex, selectedStyle, newMaxRows, cellStyles);
        }

        /**
         * Returns a copy with per-cell styles, parallel to {@code rows}.
         * Missing rows/cells and {@code null} entries use the default style.
         *
         * @param newCellStyles per-cell styles
         * @return new state
         */
        public State withCellStyles(final List<List<Style>> newCellStyles) {
            return new State(columns, rows, zebra, headerStyle, selectedIndex, selectedStyle, maxRows, newCellStyles);
        }
    }

    private static final String SEPARATOR = " \u2502 ";

    private Table() {
    }

    /**
     * Renders the header followed by the data rows (at most
     * {@link State#maxRows()} of them, scrolled to keep the selection
     * visible), painting per-cell styles and the selection style.
     *
     * @param state table state
     * @return view
     */
    public static View view(final State state) {
        Objects.requireNonNull(state, "state");
        if (state.columns().isEmpty()) {
            return View.EMPTY;
        }
        final int[] widths = resolveWidths(state);
        int totalWidth = 0;
        for (int c = 0; c < widths.length; c++) {
            totalWidth += widths[c] + (c > 0 ? SEPARATOR.length() : 0);
        }
        final int rowCount = state.rows().size();
        final int visible = state.maxRows() > 0 ? Math.min(state.maxRows(), rowCount) : rowCount;
        int offset = 0;
        if (visible < rowCount && state.selectedIndex() >= visible) {
            offset = Math.min(state.selectedIndex() - visible + 1, rowCount - visible);
        }
        final int firstRow = offset;
        final int renderedWidth = totalWidth;
        return View.canvas(renderedWidth, 1 + visible, canvas -> {
            paintRow(canvas, 0, titles(state), widths, null, state.headerStyle(), false);
            for (int i = 0; i < visible; i++) {
                final int rowIndex = firstRow + i;
                final boolean selected = rowIndex == state.selectedIndex();
                final Style rowBase = state.zebra() && rowIndex % 2 == 1
                        ? Style.of().faint() : Style.of();
                if (selected) {
                    canvas.fill(0, 1 + i, renderedWidth, 1, ' ', state.selectedStyle());
                }
                paintRow(canvas, 1 + i, state.rows().get(rowIndex), widths,
                        cellStylesOf(state, rowIndex), rowBase, selected, state.selectedStyle());
            }
        });
    }

    private static List<Style> cellStylesOf(final State state, final int rowIndex) {
        return rowIndex < state.cellStyles().size() ? state.cellStyles().get(rowIndex) : List.of();
    }

    private static void paintRow(final dev.watashi.tui4j.view.Canvas canvas, final int y,
                                 final List<String> cells, final int[] widths,
                                 final List<Style> cellStyles, final Style base,
                                 final boolean selected) {
        paintRow(canvas, y, cells, widths, cellStyles, base, selected, null);
    }

    private static void paintRow(final dev.watashi.tui4j.view.Canvas canvas, final int y,
                                 final List<String> cells, final int[] widths,
                                 final List<Style> cellStyles, final Style base,
                                 final boolean selected, final Style selectedStyle) {
        int x = 0;
        for (int c = 0; c < widths.length; c++) {
            if (c > 0) {
                canvas.text(x, y, SEPARATOR, merge(base, selected, selectedStyle));
                x += SEPARATOR.length();
            }
            Style style = cellStyles != null && c < cellStyles.size() && cellStyles.get(c) != null
                    ? cellStyles.get(c) : base;
            style = merge(style, selected, selectedStyle);
            final String raw = c < cells.size() ? cells.get(c) : "";
            canvas.text(x, y, pad(Width.truncate(raw, widths[c]), widths[c]), style);
            x += widths[c];
        }
    }

    /** Merges the selection background/attributes into a cell style. */
    private static Style merge(final Style style, final boolean selected, final Style selectedStyle) {
        if (!selected || selectedStyle == null) {
            return style;
        }
        final Color fg = style.fg() instanceof Color.Default ? selectedStyle.fg() : style.fg();
        return Style.ink(fg, selectedStyle.bg(),
                style.isBold() || selectedStyle.isBold(),
                style.isFaint() && !selectedStyle.isBold(),
                style.isItalic() || selectedStyle.isItalic(),
                style.isUnderline() || selectedStyle.isUnderline(),
                style.isReverse() || selectedStyle.isReverse(),
                style.isStrikethrough() || selectedStyle.isStrikethrough());
    }

    private static List<String> titles(final State state) {
        final List<String> titles = new ArrayList<>(state.columns().size());
        for (final Column column : state.columns()) {
            titles.add(column.title());
        }
        return titles;
    }

    private static int[] resolveWidths(final State state) {
        final int n = state.columns().size();
        final int[] widths = new int[n];
        for (int c = 0; c < n; c++) {
            final Column column = state.columns().get(c);
            if (column.width() > 0) {
                widths[c] = column.width();
                continue;
            }
            int max = Math.max(1, Width.of(column.title()));
            for (final List<String> row : state.rows()) {
                if (c < row.size()) {
                    max = Math.max(max, Width.of(row.get(c)));
                }
            }
            widths[c] = max;
        }
        return widths;
    }

    private static String pad(final String text, final int width) {
        final int w = Width.of(text);
        return w >= width ? text : text + " ".repeat(width - w);
    }
}
