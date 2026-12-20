package dev.watashi.tui4j.widget;

import dev.watashi.tui4j.style.Color;
import dev.watashi.tui4j.style.Gradient;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.view.View;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Progress bar widget with an optional teal-to-indigo gradient fill.
 */
public final class ProgressBar {

    /** Default bar width in cells. */
    public static final int DEFAULT_WIDTH = 24;

    /** Default gradient start color (teal). */
    public static final Color DEFAULT_START = Color.hex("#5eead4");

    /** Default gradient end color (indigo). */
    public static final Color DEFAULT_END = Color.hex("#818cf8");

    /** Empty track color. */
    public static final Color TRACK = Color.hex("#475569");

    private static final char FILLED = '\u2588';
    private static final char EMPTY = '\u2591';

    /**
     * Progress bar state. {@code percent} is a fraction in 0.0..1.0.
     *
     * @param percent     completion fraction, clamped to 0..1
     * @param width       bar width in cells
     * @param startColor  gradient color at the left
     * @param endColor    gradient color at the right
     * @param showPercent whether to append a percentage label
     * @param trackColor  color of the unfilled track
     */
    public record State(double percent, int width, Color startColor, Color endColor, boolean showPercent,
                        Color trackColor) {

        /**
         * Validates and normalizes the components.
         *
         * @param percent completion fraction, clamped to 0..1
         * @param width bar width in cells
         * @param startColor gradient color at the left
         * @param endColor gradient color at the right
         * @param showPercent whether to append a percentage label
         * @param trackColor color of the unfilled track
         */
        public State {
            if (Double.isNaN(percent)) {
                percent = 0.0;
            }
            percent = Math.max(0.0, Math.min(1.0, percent));
            width = Math.max(1, width);
            startColor = startColor == null ? DEFAULT_START : startColor;
            endColor = endColor == null ? DEFAULT_END : endColor;
            trackColor = trackColor == null ? TRACK : trackColor;
        }

        /**
         * Creates state with the default track color.
         *
         * @param percent     completion fraction 0..1
         * @param width       bar width in cells
         * @param startColor  gradient color at the left
         * @param endColor    gradient color at the right
         * @param showPercent whether to append a percentage label
         */
        public State(final double percent, final int width, final Color startColor,
                     final Color endColor, final boolean showPercent) {
            this(percent, width, startColor, endColor, showPercent, TRACK);
        }

        /**
         * Creates state with the default width, colors and label enabled.
         *
         * @param percent completion fraction 0..1
         * @return progress bar state
         */
        public static State of(final double percent) {
            return new State(percent, DEFAULT_WIDTH, DEFAULT_START, DEFAULT_END, true, TRACK);
        }

        /**
         * Returns a copy with a different fraction.
         *
         * @param newPercent completion fraction, clamped to 0..1
         * @return new state
         */
        public State withPercent(final double newPercent) {
            return new State(newPercent, width, startColor, endColor, showPercent, trackColor);
        }

        /**
         * Returns a copy with a different bar width.
         *
         * @param newWidth width in cells, at least 1
         * @return new state
         */
        public State withWidth(final int newWidth) {
            return new State(percent, newWidth, startColor, endColor, showPercent, trackColor);
        }

        /**
         * Returns a copy with different gradient colors.
         *
         * @param start gradient start
         * @param end   gradient end
         * @return new state
         */
        public State withColors(final Color start, final Color end) {
            return new State(percent, width, start, end, showPercent, trackColor);
        }

        /**
         * Returns a copy with the percentage label toggled.
         *
         * @param show whether to show the label
         * @return new state
         */
        public State withShowPercent(final boolean show) {
            return new State(percent, width, startColor, endColor, show, trackColor);
        }

        /**
         * Returns a copy with a different unfilled-track color. Use the
         * same start/end color for a solid (non-gradient) bar.
         *
         * @param newTrackColor track color
         * @return new state
         */
        public State withTrackColor(final Color newTrackColor) {
            return new State(percent, width, startColor, endColor, showPercent, newTrackColor);
        }
    }

    private ProgressBar() {
    }

    /**
     * Renders the bar, optionally followed by a {@code NN%} label.
     *
     * @param state current state
     * @return view
     */
    public static View view(final State state) {
        Objects.requireNonNull(state, "state");
        final int width = state.width();
        final int filled = (int) Math.round(state.percent() * width);
        final List<Color> ramp = Gradient.between(state.startColor(), state.endColor(), width);
        final View bar = View.canvas(width, 1, canvas -> {
            for (int x = 0; x < width; x++) {
                if (x < filled) {
                    canvas.set(x, 0, FILLED, Style.of().fg(ramp.get(x)));
                } else {
                    canvas.set(x, 0, EMPTY, Style.of().fg(state.trackColor()));
                }
            }
        });
        if (!state.showPercent()) {
            return bar;
        }
        final String label = String.format(Locale.ROOT, " %3d%%", Math.round(state.percent() * 100.0));
        return View.row(bar, View.text(label));
    }
}
