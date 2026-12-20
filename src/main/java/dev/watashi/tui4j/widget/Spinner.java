package dev.watashi.tui4j.widget;

import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.msg.TickMsg;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.view.View;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * Animated spinner widget: immutable state plus pure update/view functions.
 *
 * <p>The application schedules {@link State#tick()} (typically from
 * {@code init}) and reschedules the returned command whenever a matching
 * {@link TickMsg} arrives.
 */
public final class Spinner {

    /** Ten-frame braille dot spinner (default). */
    public static final List<String> DOTS = List.of(
            "\u280b", "\u2819", "\u2839", "\u2838", "\u283c",
            "\u2834", "\u2826", "\u2827", "\u2807", "\u280f");

    /** Classic ASCII line spinner. */
    public static final List<String> LINE = List.of("|", "/", "-", "\\");

    /** Rising and falling block pulse. */
    public static final List<String> PULSE = List.of("\u2581", "\u2583", "\u2585", "\u2587",
            "\u2585", "\u2583");

    /** Rotating moon phases. */
    public static final List<String> MOON = List.of("\u25d0", "\u25d3", "\u25d1", "\u25d2");

    /** Default interval between frames. */
    public static final Duration DEFAULT_INTERVAL = Duration.ofMillis(100);

    /** Default tick tag. */
    public static final String DEFAULT_TAG = "spinner";

    /**
     * Spinner state.
     *
     * @param frames   non-empty list of frame strings
     * @param index    current frame index
     * @param style    style applied to the frame
     * @param interval delay between ticks
     * @param tag      tick tag
     */
    public record State(List<String> frames, int index, Style style, Duration interval, String tag) {

        /**
         * Validates and normalizes the components.
         *
         * @param frames non-empty list of frame strings
         * @param index current frame index
         * @param style style applied to the frame
         * @param interval delay between ticks
         * @param tag tick tag
         */
        public State {
            Objects.requireNonNull(frames, "frames");
            if (frames.isEmpty()) {
                throw new IllegalArgumentException("frames must not be empty");
            }
            frames = List.copyOf(frames);
            style = style == null ? Style.of() : style;
            Objects.requireNonNull(interval, "interval");
            if (interval.isNegative()) {
                throw new IllegalArgumentException("interval must not be negative");
            }
            Objects.requireNonNull(tag, "tag");
            index = Math.floorMod(index, frames.size());
        }

        /**
         * Creates state using {@link #DOTS} and the default interval.
         *
         * @return spinner state
         */
        public static State of() {
            return of(DOTS);
        }

        /**
         * Creates state with custom frames and the default interval.
         *
         * @param frames non-empty frame list
         * @return spinner state
         */
        public static State of(final List<String> frames) {
            return new State(frames, 0, Style.of(), DEFAULT_INTERVAL, DEFAULT_TAG);
        }

        /**
         * Creates state with custom frames and interval.
         *
         * @param frames   non-empty frame list
         * @param interval delay between ticks
         * @return spinner state
         */
        public static State of(final List<String> frames, final Duration interval) {
            return new State(frames, 0, Style.of(), interval, DEFAULT_TAG);
        }

        /**
         * Returns a copy with a different frame style.
         *
         * @param newStyle style
         * @return new state
         */
        public State withStyle(final Style newStyle) {
            return new State(frames, index, newStyle, interval, tag);
        }

        /**
         * Returns a copy with a different interval.
         *
         * @param newInterval tick interval
         * @return new state
         */
        public State withInterval(final Duration newInterval) {
            return new State(frames, index, style, newInterval, tag);
        }

        /**
         * Returns a copy with a different tick tag.
         *
         * @param newTag tick tag
         * @return new state
         */
        public State withTag(final String newTag) {
            return new State(frames, index, style, interval, newTag);
        }

        /**
         * Returns the current frame text.
         *
         * @return frame text
         */
        public String frame() {
            return frames.get(index);
        }

        /**
         * Returns the state advanced by one frame.
         *
         * @return next state
         */
        public State advance() {
            return new State(frames, (index + 1) % frames.size(), style, interval, tag);
        }

        /**
         * Returns the command that schedules the next tick.
         *
         * @return tick command for this state's interval and tag
         */
        public Cmd tick() {
            return Cmd.tick(interval, tag);
        }
    }

    /**
     * Result of a spinner update.
     *
     * @param state updated state
     * @param cmd   command to run, or {@link Cmd#none()}
     */
    public record Update(State state, Cmd cmd) {
    }

    private Spinner() {
    }

    /**
     * Handles a message: a matching {@link TickMsg} advances the frame and
     * schedules the next tick; other messages leave the state unchanged.
     *
     * @param state current state
     * @param msg   incoming message
     * @return updated state and command
     */
    public static Update update(final State state, final Msg msg) {
        Objects.requireNonNull(state, "state");
        if (msg instanceof TickMsg tick && tick.is(state.tag())) {
            final State next = state.advance();
            return new Update(next, next.tick());
        }
        return new Update(state, Cmd.none());
    }

    /**
     * Renders the current frame with the state's style.
     *
     * @param state current state
     * @return view
     */
    public static View view(final State state) {
        Objects.requireNonNull(state, "state");
        return View.text(state.frame()).style(state.style());
    }
}
