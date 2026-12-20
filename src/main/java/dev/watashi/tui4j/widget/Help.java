package dev.watashi.tui4j.widget;

import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.style.Width;
import dev.watashi.tui4j.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Key-binding help widget. Renders either a compact single line or a full
 * multi-line overlay.
 */
public final class Help {

    /**
     * One key binding shown in help output.
     *
     * @param keys        display text for the keys, e.g. {@code "↑/k"}
     * @param description action description, e.g. {@code "up"}
     */
    public record Binding(String keys, String description) {
        /**
         * Validates and normalizes the components.
         *
         * @param keys display text for the keys, e.g. {@code "↑/k"}
         * @param description action description, e.g. {@code "up"}
         */
        public Binding {
            Objects.requireNonNull(keys, "keys");
            Objects.requireNonNull(description, "description");
        }
    }

    /**
     * Help state.
     *
     * @param bindings bindings in display order
     * @param width    maximum width in cells; zero or negative means unlimited
     */
    public record State(List<Binding> bindings, int width) {

        /**
         * Validates and normalizes the components.
         *
         * @param bindings bindings in display order
         * @param width maximum width in cells; zero or negative means unlimited
         */
        public State {
            Objects.requireNonNull(bindings, "bindings");
            bindings = List.copyOf(bindings);
        }

        /**
         * Creates unlimited-width state from bindings.
         *
         * @param bindings bindings
         * @return help state
         */
        public static State of(final Binding... bindings) {
            return new State(List.of(bindings), 0);
        }

        /**
         * Creates state with a maximum width.
         *
         * @param width    maximum width, or 0 for unlimited
         * @param bindings bindings
         * @return help state
         */
        public static State of(final int width, final Binding... bindings) {
            return new State(List.of(bindings), width);
        }

        /**
         * Returns a copy with a maximum width.
         *
         * @param newWidth maximum width, or 0 for unlimited
         * @return new state
         */
        public State withWidth(final int newWidth) {
            return new State(bindings, newWidth);
        }
    }

    /** Separator between compact bindings. */
    public static final String COMPACT_SEPARATOR = " \u00b7 ";

    private Help() {
    }

    /**
     * Renders the compact one-line form, truncated to the state's width.
     *
     * @param state help state
     * @return view
     */
    public static View view(final State state) {
        Objects.requireNonNull(state, "state");
        final StringBuilder text = new StringBuilder();
        for (final Binding binding : state.bindings()) {
            if (!text.isEmpty()) {
                text.append(COMPACT_SEPARATOR);
            }
            text.append(binding.keys()).append(' ').append(binding.description());
        }
        String line = text.toString();
        if (state.width() > 0) {
            line = Width.truncate(line, state.width());
        }
        return View.text(line).style(Style.of().faint());
    }

    /**
     * Renders the full multi-line form with aligned descriptions.
     *
     * @param state help state
     * @return view
     */
    public static View full(final State state) {
        Objects.requireNonNull(state, "state");
        if (state.bindings().isEmpty()) {
            return View.EMPTY;
        }
        int keyWidth = 0;
        for (final Binding binding : state.bindings()) {
            keyWidth = Math.max(keyWidth, Width.of(binding.keys()));
        }
        final List<View> rows = new ArrayList<>(state.bindings().size());
        for (final Binding binding : state.bindings()) {
            final String paddedKeys = binding.keys() + " ".repeat(keyWidth - Width.of(binding.keys()));
            final int remaining = state.width() > 0 ? state.width() - keyWidth - 2 : Integer.MAX_VALUE;
            final String description = remaining > 0
                    ? Width.truncate(binding.description(), remaining)
                    : "";
            rows.add(View.row(
                    View.text(paddedKeys).style(Style.of().bold()),
                    View.text("  " + description)));
        }
        return View.column(rows.toArray(View[]::new));
    }
}
