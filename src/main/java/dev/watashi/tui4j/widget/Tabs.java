package dev.watashi.tui4j.widget;

import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.theme.Theme;
import dev.watashi.tui4j.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Horizontal tab bar widget.
 */
public final class Tabs {

    /** Separator painted between tab titles. */
    public static final String SEPARATOR = "  ";

    /** Default key bindings: {@code prev} ({@code left}, {@code h}, {@code esc})
     *  and {@code next} ({@code right}, {@code l}, {@code tab}).
     *
     * <p>{@code tab} cycles forward and {@code esc} cycles backward through
     * the tabs, matching common desktop UI conventions. */
    public static final KeyMap DEFAULT_KEYS = KeyMap.empty()
            .bind("prev", "left", "h", "esc")
            .bind("next", "right", "l", "tab");

    /**
     * Tabs state.
     *
     * @param titles      tab labels
     * @param activeIndex index of the active tab (clamped)
     */
    public record State(List<String> titles, int activeIndex) {
        /**
         * Validates and normalizes the components.
         *
         * @param titles tab labels
         * @param activeIndex index of the active tab (clamped)
         */
        public State {
            titles = List.copyOf(Objects.requireNonNull(titles, "titles"));
            activeIndex = titles.isEmpty() ? 0 : Math.max(0, Math.min(titles.size() - 1, activeIndex));
        }

        /**
         * Creates state with the first tab active.
         *
         * @param titles tab labels
         * @return tabs state
         */
        public static State of(final String... titles) {
            return new State(List.of(titles), 0);
        }

        /**
         * Returns a copy with a different active tab, clamped to valid range.
         *
         * @param newIndex desired active index
         * @return new state
         */
        public State withActive(final int newIndex) {
            return new State(titles, newIndex);
        }

        /**
         * Returns the active tab title, or {@code null} when empty.
         *
         * @return active title
         */
        public String activeTitle() {
            return titles.isEmpty() ? null : titles.get(activeIndex);
        }
    }

    private Tabs() {
    }

    /**
     * Handles {@code left/h} and {@code right/l} to move the active tab.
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
     * Handles navigation according to the supplied key bindings.
     *
     * @param state current state
     * @param msg   incoming message
     * @param keys  key bindings
     * @return new state
     */
    public static State update(final State state, final Msg msg, final KeyMap keys) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(keys, "keys");
        if (!(msg instanceof KeyMsg key) || state.titles().isEmpty()) {
            return state;
        }
        if (keys.matches("prev", key)) {
            return state.withActive(Math.max(0, state.activeIndex() - 1));
        }
        if (keys.matches("next", key)) {
            return state.withActive(Math.min(state.titles().size() - 1, state.activeIndex() + 1));
        }
        return state;
    }

    /**
     * Renders the tab bar; the active tab is bold, underlined and colored with
     * the brand color, inactive tabs are faint.
     *
     * @param state tabs state
     * @return view
     */
    public static View view(final State state) {
        Objects.requireNonNull(state, "state");
        if (state.titles().isEmpty()) {
            return View.EMPTY;
        }
        final Style active = Style.of().bold().underline().fg(Theme.dark().brand());
        final Style inactive = Style.of().faint();
        final List<View> parts = new ArrayList<>(state.titles().size() * 2 - 1);
        for (int i = 0; i < state.titles().size(); i++) {
            if (i > 0) {
                parts.add(View.text(SEPARATOR));
            }
            final boolean isActive = i == state.activeIndex();
            parts.add(View.text(state.titles().get(i)).style(isActive ? active : inactive));
        }
        return View.row(parts.toArray(View[]::new));
    }
}
