package dev.watashi.tui4j.widget;

import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.style.Align;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.style.Width;
import dev.watashi.tui4j.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Scrollable viewport over a list of text lines, with an optional scrollbar.
 */
public final class Viewport {

    /** Default viewport width in cells. */
    public static final int DEFAULT_WIDTH = 40;

    /** Default key bindings: same navigation keys as {@code List.DEFAULT_KEYS}. */
    public static final KeyMap DEFAULT_KEYS = KeyMap.empty()
            .bind("up", "up", "k")
            .bind("down", "down", "j")
            .bind("page-up", "pgup", "pageup")
            .bind("page-down", "pgdown", "pgdn", "pagedown")
            .bind("home", "g", "home")
            .bind("end", "G", "end");

    /** Default viewport height in rows. */
    public static final int DEFAULT_HEIGHT = 10;

    /**
     * Viewport state.
     *
     * @param lines     content lines
     * @param width     width in cells including the scrollbar column
     * @param height    height in rows
     * @param yOffset   index of the first visible line
     * @param scrollbar whether to draw a scrollbar in the last column
     */
    public record State(List<String> lines, int width, int height, int yOffset, boolean scrollbar) {

        /**
         * Validates and normalizes the components.
         *
         * @param lines content lines
         * @param width width in cells including the scrollbar column
         * @param height height in rows
         * @param yOffset index of the first visible line
         * @param scrollbar whether to draw a scrollbar in the last column
         */
        public State {
            lines = List.copyOf(Objects.requireNonNull(lines, "lines"));
            width = Math.max(1, width);
            height = Math.max(1, height);
            yOffset = Math.max(0, Math.min(maxOffsetFor(lines.size(), height), yOffset));
        }

        /**
         * Creates state with the default size.
         *
         * @param lines content lines
         * @return viewport state
         */
        public static State of(final List<String> lines) {
            return new State(lines, DEFAULT_WIDTH, DEFAULT_HEIGHT, 0, false);
        }

        /**
         * Creates state with the default size.
         *
         * @param lines content lines
         * @return viewport state
         */
        public static State of(final String... lines) {
            return of(List.of(lines));
        }

        /**
         * Returns a copy with a different width.
         *
         * @param newWidth width in cells, at least 1
         * @return new state
         */
        public State withWidth(final int newWidth) {
            return new State(lines, newWidth, height, yOffset, scrollbar);
        }

        /**
         * Returns a copy with a different height.
         *
         * @param newHeight height in rows, at least 1
         * @return new state
         */
        public State withHeight(final int newHeight) {
            return new State(lines, width, newHeight, yOffset, scrollbar);
        }

        /**
         * Returns a copy with a different offset (clamped to valid range).
         *
         * @param newOffset desired first visible line
         * @return new state
         */
        public State withOffset(final int newOffset) {
            return new State(lines, width, height, newOffset, scrollbar);
        }

        /**
         * Returns a copy with the scrollbar toggled.
         *
         * @param show whether to show the scrollbar
         * @return new state
         */
        public State withScrollbar(final boolean show) {
            return new State(lines, width, height, yOffset, show);
        }

        /**
         * Returns the largest valid offset.
         *
         * @return maximum offset
         */
        public int maxOffset() {
            return maxOffsetFor(lines.size(), height);
        }

        /**
         * Returns whether the viewport is scrolled to the top.
         *
         * @return true at offset 0
         */
        public boolean atTop() {
            return yOffset == 0;
        }

        /**
         * Returns whether the last line is visible.
         *
         * @return true at the maximum offset
         */
        public boolean atBottom() {
            return yOffset >= maxOffset();
        }
    }

    private Viewport() {
    }

    private static int maxOffsetFor(final int lineCount, final int height) {
        return Math.max(0, lineCount - height);
    }

    /**
     * Handles scrolling keys: {@code up/k}, {@code down/j}, {@code pgup},
     * {@code pgdn}, {@code home/g} and {@code end/G}. The aliases
     * {@code pgdn}, {@code pageup} and {@code pagedown} are also accepted.
     *
     * <p>This overload uses {@link #DEFAULT_KEYS}.
     *
     * @param state current state
     * @param msg   incoming message
     * @return new state
     */
    public static State update(final State state, final Msg msg) {
        return update(state, msg, DEFAULT_KEYS);
    }

    /**
     * Handles scrolling according to the supplied key bindings.
     *
     * @param state current state
     * @param msg   incoming message
     * @param keys  key bindings
     * @return new state
     */
    public static State update(final State state, final Msg msg, final KeyMap keys) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(keys, "keys");
        if (!(msg instanceof KeyMsg key)) {
            return state;
        }
        if (keys.matches("up", key)) {
            return state.withOffset(state.yOffset() - 1);
        }
        if (keys.matches("down", key)) {
            return state.withOffset(state.yOffset() + 1);
        }
        if (keys.matches("page-up", key)) {
            return state.withOffset(state.yOffset() - state.height());
        }
        if (keys.matches("page-down", key)) {
            return state.withOffset(state.yOffset() + state.height());
        }
        if (keys.matches("home", key)) {
            return state.withOffset(0);
        }
        if (keys.matches("end", key)) {
            return state.withOffset(state.maxOffset());
        }
        return state;
    }

    /**
     * Renders the visible slice of lines, truncated to the viewport width.
     *
     * @param state current state
     * @return view sized exactly width × height
     */
    public static View view(final State state) {
        Objects.requireNonNull(state, "state");
        final boolean bar = state.scrollbar();
        final int contentWidth = bar ? Math.max(1, state.width() - 1) : state.width();
        final int total = state.lines().size();
        final int thumbSize = total == 0 ? 0
                : Math.min(state.height(),
                        Math.max(1, (int) Math.round((double) state.height() * state.height() / total)));
        final int thumbStart;
        if (state.maxOffset() == 0 || total == 0) {
            thumbStart = 0;
        } else {
            thumbStart = (int) Math.round((double) state.yOffset() * (state.height() - thumbSize)
                    / state.maxOffset());
        }
        final List<View> rows = new ArrayList<>(state.height());
        for (int row = 0; row < state.height(); row++) {
            final int index = state.yOffset() + row;
            final String line = index < total ? Width.truncate(state.lines().get(index), contentWidth) : "";
            final View content = View.text(line).place(contentWidth, 1, Align.LEFT, Align.TOP);
            if (!bar) {
                rows.add(content);
            } else {
                final boolean thumb = thumbSize > 0 && row >= thumbStart && row < thumbStart + thumbSize;
                final View track = View.text(thumb ? "\u2588" : "\u2502")
                        .style(Style.of().faint());
                rows.add(View.row(content, track));
            }
        }
        return View.column(rows.toArray(View[]::new));
    }
}
