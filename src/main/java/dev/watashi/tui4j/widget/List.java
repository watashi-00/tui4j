package dev.watashi.tui4j.widget;

import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.style.Width;
import dev.watashi.tui4j.view.View;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Scrollable, optionally filtered list widget with keyboard navigation.
 *
 * @param <T> item type
 */
public final class List<T> {

    /** Default visible row count. */
    public static final int DEFAULT_HEIGHT = 10;

    /** Default width in cells. */
    public static final int DEFAULT_WIDTH = 40;

    /**
     * Default key bindings: {@code up} ({@code up}, {@code k}), {@code down}
     * ({@code down}, {@code j}), {@code page-up} ({@code pgup},
     * {@code pageup}), {@code page-down} ({@code pgdown}, {@code pgdn},
     * {@code pagedown}), {@code home} ({@code g}, {@code home}), {@code end}
     * ({@code G}, {@code end}) and {@code select} ({@code enter}).
     *
     * <p>Customize with {@link KeyMap#rebind(String, String...)} and pass the
     * result to {@link #update(State, Msg, KeyMap)}.
     */
    public static final KeyMap DEFAULT_KEYS = KeyMap.empty()
            .bind("up", "up", "k")
            .bind("down", "down", "j")
            .bind("page-up", "pgup", "pageup")
            .bind("page-down", "pgdown", "pgdn", "pagedown")
            .bind("home", "g", "home")
            .bind("end", "G", "end")
            .bind("select", "enter");

    /**
     * List state. {@code cursor} indexes into {@link #visible()}, {@code offset}
     * is the first visible row.
     *
     * @param items  all items
     * @param cursor selected index within the visible items
     * @param offset first visible row in the visible items
     * @param filter case-insensitive substring filter (empty for none)
     * @param title  optional title, or {@code null}
     * @param height maximum visible rows
     * @param width  width in cells
     * @param <T>    item type
     */
    public record State<T>(java.util.List<T> items, int cursor, int offset, String filter,
                           String title, int height, int width) {

        /**
         * Validates and normalizes the components.
         *
         * @param items all items
         * @param cursor selected index within the visible items
         * @param offset first visible row in the visible items
         * @param filter case-insensitive substring filter (empty for none)
         * @param title optional title, or {@code null}
         * @param height maximum visible rows
         * @param width width in cells
         */
        public State {
            items = java.util.List.copyOf(Objects.requireNonNull(items, "items"));
            filter = filter == null ? "" : filter;
            height = Math.max(1, height);
            width = Math.max(1, width);
            final int n = filterItems(items, filter).size();
            if (n == 0) {
                cursor = 0;
                offset = 0;
            } else {
                cursor = Math.max(0, Math.min(n - 1, cursor));
                offset = Math.max(0, Math.min(Math.max(0, n - height), offset));
                if (cursor < offset) {
                    offset = cursor;
                } else if (cursor >= offset + height) {
                    offset = cursor - height + 1;
                }
            }
        }

        /**
         * Creates state with the default height and width.
         *
         * @param items items
         * @param <T>   item type
         * @return list state
         */
        public static <T> State<T> of(final java.util.List<T> items) {
            return new State<>(items, 0, 0, "", null, DEFAULT_HEIGHT, DEFAULT_WIDTH);
        }

        /**
         * Creates state with the default height and width.
         *
         * @param items items
         * @param <T>   item type
         * @return list state
         */
        @SafeVarargs
        public static <T> State<T> of(final T... items) {
            return of(java.util.List.of(items));
        }

        /**
         * Returns the items that pass the current filter.
         *
         * @return filtered items
         */
        public java.util.List<T> visible() {
            return filterItems(items, filter);
        }

        /**
         * Returns the item under the cursor, or {@code null} when the visible
         * list is empty.
         *
         * @return selected item or {@code null}
         */
        public T selected() {
            final java.util.List<T> visible = visible();
            if (visible.isEmpty()) {
                return null;
            }
            return visible.get(Math.max(0, Math.min(cursor, visible.size() - 1)));
        }

        /**
         * Returns a copy with a different cursor position.
         *
         * @param newCursor new cursor index
         * @return new state
         */
        public State<T> withCursor(final int newCursor) {
            return new State<>(items, newCursor, offset, filter, title, height, width);
        }

        /**
         * Returns a copy with different items, keeping the cursor and offset
         * within valid bounds.
         *
         * @param newItems replacement items
         * @return new state
         */
        public State<T> withItems(final java.util.List<T> newItems) {
            return new State<>(newItems, cursor, offset, filter, title, height, width);
        }

        /**
         * Returns a copy with a different filter.
         *
         * @param newFilter case-insensitive substring filter, or {@code null}
         * @return new state
         */
        public State<T> withFilter(final String newFilter) {
            return new State<>(items, 0, 0, newFilter, title, height, width);
        }

        /**
         * Returns a copy with a title, or without one when {@code null}.
         *
         * @param newTitle title or {@code null}
         * @return new state
         */
        public State<T> withTitle(final String newTitle) {
            return new State<>(items, cursor, offset, filter, newTitle, height, width);
        }

        /**
         * Returns a copy with a different visible row count.
         *
         * @param newHeight rows, at least 1
         * @return new state
         */
        public State<T> withHeight(final int newHeight) {
            return new State<>(items, cursor, offset, filter, title, newHeight, width);
        }

        /**
         * Returns a copy with a different width.
         *
         * @param newWidth width in cells, at least 1
         * @return new state
         */
        public State<T> withWidth(final int newWidth) {
            return new State<>(items, cursor, offset, filter, title, height, newWidth);
        }
    }

    /**
     * Result of a list update.
     *
     * @param state  updated state
     * @param chosen item selected with Enter, or {@code null}
     * @param <T>    item type
     */
    public record Result<T>(State<T> state, T chosen) {
        /**
         * Returns the chosen item wrapped in an {@link Optional}.
         *
         * @return optional chosen item
         */
        public Optional<T> selection() {
            return Optional.ofNullable(chosen);
        }
    }

    private List() {
    }

    /**
     * Handles navigation keys: {@code up/k}, {@code down/j}, {@code pgup},
     * {@code pgdown}, {@code g/home}, {@code G/end} and {@code enter}. The
     * aliases {@code pgdn}, {@code pageup} and {@code pagedown} are also
     * accepted.
     *
     * <p>This overload uses {@link #DEFAULT_KEYS}.
     *
     * @param state current state
     * @param msg   incoming message
     * @param <T>   item type
     * @return updated state and chosen item
     */
    public static <T> Result<T> update(final State<T> state, final Msg msg) {
        return update(state, msg, DEFAULT_KEYS);
    }

    /**
     * Handles navigation according to the supplied key bindings.
     *
     * @param state current state
     * @param msg   incoming message
     * @param keys  key bindings, for example {@link #DEFAULT_KEYS} with
     *              individual bindings replaced
     * @param <T>   item type
     * @return updated state and chosen item
     */
    public static <T> Result<T> update(final State<T> state, final Msg msg, final KeyMap keys) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(keys, "keys");
        if (!(msg instanceof KeyMsg key)) {
            return new Result<>(state, null);
        }
        final java.util.List<T> visible = state.visible();
        final int n = visible.size();
        if (keys.matches("up", key)) {
            return new Result<>(n == 0 ? state : state.withCursor(Math.max(0, state.cursor() - 1)), null);
        }
        if (keys.matches("down", key)) {
            return new Result<>(n == 0 ? state : state.withCursor(Math.min(n - 1, state.cursor() + 1)), null);
        }
        if (keys.matches("page-up", key)) {
            if (n == 0) {
                return new Result<>(state, null);
            }
            final int cursor = Math.max(0, state.cursor() - state.height());
            final int offset = Math.max(0, state.offset() - state.height());
            return new Result<>(new State<>(state.items(), cursor, offset, state.filter(), state.title(),
                    state.height(), state.width()), null);
        }
        if (keys.matches("page-down", key)) {
            if (n == 0) {
                return new Result<>(state, null);
            }
            final int cursor = Math.min(n - 1, state.cursor() + state.height());
            return new Result<>(new State<>(state.items(), cursor, state.offset(), state.filter(), state.title(),
                    state.height(), state.width()), null);
        }
        if (keys.matches("home", key)) {
            return new Result<>(n == 0 ? state : state.withCursor(0), null);
        }
        if (keys.matches("end", key)) {
            return new Result<>(n == 0 ? state : state.withCursor(n - 1), null);
        }
        if (keys.matches("select", key)) {
            return new Result<>(state, state.selected());
        }
        return new Result<>(state, null);
    }

    /**
     * Renders the title (if any) and the visible slice of items.
     *
     * @param state list state
     * @param <T>   item type
     * @return view
     */
    public static <T> View view(final State<T> state) {
        Objects.requireNonNull(state, "state");
        final java.util.List<View> rows = new ArrayList<>();
        if (state.title() != null) {
            rows.add(row(Width.truncate(state.title(), state.width()).toString(), Style.of().bold()));
        }
        final java.util.List<T> visible = state.visible();
        if (visible.isEmpty()) {
            rows.add(row("  (empty)", Style.of().faint()));
        } else {
            final int end = Math.min(visible.size(), state.offset() + state.height());
            for (int i = state.offset(); i < end; i++) {
                final boolean selected = i == state.cursor();
                final String text = (selected ? "\u25b8 " : "  ") + visible.get(i);
                rows.add(row(Width.truncate(text, state.width()), selected ? Style.of().reverse().bold() : Style.of()));
            }
        }
        return View.column(rows.toArray(View[]::new));
    }

    private static View row(final String text, final Style style) {
        return View.text(text).style(style);
    }

    private static <T> java.util.List<T> filterItems(final java.util.List<T> items, final String filter) {
        if (filter == null || filter.isEmpty()) {
            return items;
        }
        final String needle = filter.toLowerCase(Locale.ROOT);
        final java.util.List<T> result = new ArrayList<>();
        for (final T item : items) {
            if (String.valueOf(item).toLowerCase(Locale.ROOT).contains(needle)) {
                result.add(item);
            }
        }
        return java.util.List.copyOf(result);
    }
}
