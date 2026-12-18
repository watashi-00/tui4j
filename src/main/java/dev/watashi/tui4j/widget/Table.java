package dev.watashi.tui4j.widget;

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
     * @param columns     column definitions
     * @param rows        data rows; shorter rows are padded with empty cells
     * @param zebra       whether odd rows are dimmed
     * @param headerStyle style applied to the header row
     */
    public record State(List<Column> columns, List<List<String>> rows, boolean zebra, Style headerStyle) {

        /**
         * Validates and normalizes the components.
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
            return new State(columns, all, zebra, headerStyle);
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
            return new State(columns, all, zebra, headerStyle);
        }

        /**
         * Returns a copy with zebra striping toggled.
         *
         * @param newZebra whether odd rows are dimmed
         * @return new state
         */
        public State withZebra(final boolean newZebra) {
            return new State(columns, rows, newZebra, headerStyle);
        }

        /**
         * Returns a copy with a different header style.
         *
         * @param newHeaderStyle header style
         * @return new state
         */
        public State withHeaderStyle(final Style newHeaderStyle) {
            return new State(columns, rows, zebra, newHeaderStyle);
        }
    }

    private static final String SEPARATOR = " \u2502 ";

    private Table() {
    }

    /**
     * Renders the header followed by all data rows.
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
        final List<View> lines = new ArrayList<>();
        lines.add(View.text(formatRow(titles(state), widths)).style(state.headerStyle()));
        for (int i = 0; i < state.rows().size(); i++) {
            final String line = formatRow(state.rows().get(i), widths);
            final Style style = state.zebra() && i % 2 == 1 ? Style.of().faint() : Style.of();
            lines.add(View.text(line).style(style));
        }
        return View.column(lines.toArray(View[]::new));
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

    private static String formatRow(final List<String> cells, final int[] widths) {
        final StringBuilder out = new StringBuilder();
        for (int c = 0; c < widths.length; c++) {
            if (c > 0) {
                out.append(SEPARATOR);
            }
            final String raw = c < cells.size() ? cells.get(c) : "";
            out.append(pad(Width.truncate(raw, widths[c]), widths[c]));
        }
        return out.toString();
    }

    private static String pad(final String text, final int width) {
        final int w = Width.of(text);
        return w >= width ? text : text + " ".repeat(width - w);
    }
}
