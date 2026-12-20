package dev.watashi.tui4j.widget;

import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.msg.PasteMsg;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.style.Width;
import dev.watashi.tui4j.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Single-line text input widget with Unicode-aware cursor movement, masking,
 * placeholder text and horizontal scrolling.
 *
 * <p>State is immutable; {@link #update(State, Msg)} returns a new state.
 */
public final class TextInput {

    /** Default visible width in cells. */
    public static final int DEFAULT_WIDTH = 20;

    /**
     * Text input state. {@code cursor} is a code point index in 0..length;
     * {@code scroll} is the first visible display column.
     *
     * @param value       current text, never {@code null}
     * @param cursor      cursor position as a code point index
     * @param placeholder text shown while the value is empty
     * @param width       visible width in cells
     * @param focused     whether the input accepts keys and shows the cursor
     * @param mask        replacement string (e.g. {@code "*"}) or {@code null}
     * @param scroll      first visible display column
     */
    public record State(String value, int cursor, String placeholder, int width, boolean focused,
                        String mask, int scroll) {

        /**
         * Validates and normalizes the components.
         *
         * @param value current text, never {@code null}
         * @param cursor cursor position as a code point index
         * @param placeholder text shown while the value is empty
         * @param width visible width in cells
         * @param focused whether the input accepts keys and shows the cursor
         * @param mask replacement string (e.g. {@code "*"}) or {@code null}
         * @param scroll first visible display column
         */
        public State {
            value = value == null ? "" : value;
            placeholder = placeholder == null ? "" : placeholder;
            width = Math.max(1, width);
            if (mask != null && mask.isEmpty()) {
                mask = null;
            }
            final int length = value.codePointCount(0, value.length());
            cursor = Math.max(0, Math.min(length, cursor));
            scroll = Math.max(0, scroll);
        }

        /**
         * Creates a focused empty input.
         *
         * @param placeholder placeholder text
         * @param width       visible width in cells
         * @return input state
         */
        public static State of(final String placeholder, final int width) {
            return new State("", 0, placeholder, width, true, null, 0);
        }

        /**
         * Creates a focused empty input with the default width.
         *
         * @return input state
         */
        public static State of() {
            return of("", DEFAULT_WIDTH);
        }

        /**
         * Returns a copy with a new value and the cursor moved to the end.
         *
         * @param newValue text value
         * @return new state
         */
        public State withValue(final String newValue) {
            final String v = newValue == null ? "" : newValue;
            final State base = new State(v, v.codePointCount(0, v.length()), placeholder, width, focused, mask, 0);
            return recomputeScroll(base);
        }

        /**
         * Returns a copy with a different placeholder.
         *
         * @param newPlaceholder placeholder text
         * @return new state
         */
        public State withPlaceholder(final String newPlaceholder) {
            return new State(value, cursor, newPlaceholder, width, focused, mask, scroll);
        }

        /**
         * Returns a copy with a different visible width.
         *
         * @param newWidth width in cells, at least 1
         * @return new state
         */
        public State withWidth(final int newWidth) {
            return new State(value, cursor, placeholder, newWidth, focused, mask, scroll);
        }

        /**
         * Returns a copy with a different focus flag.
         *
         * @param newFocused focus flag
         * @return new state
         */
        public State withFocused(final boolean newFocused) {
            return new State(value, cursor, placeholder, width, newFocused, mask, scroll);
        }

        /**
         * Returns a copy with a different mask character, or {@code null} to
         * show the value in clear text.
         *
         * @param newMask mask string or {@code null}
         * @return new state
         */
        public State withMask(final String newMask) {
            return recomputeScroll(new State(value, cursor, placeholder, width, focused, newMask, scroll));
        }

        /**
         * Returns a copy with the cursor at a code point index.
         *
         * @param newCursor code point index
         * @return new state
         */
        public State withCursor(final int newCursor) {
            return recomputeScroll(new State(value, newCursor, placeholder, width, focused, mask, scroll));
        }

        /**
         * Returns the visible text: the masked value when a mask is set.
         *
         * @return displayed text
         */
        public String displayText() {
            if (mask == null) {
                return value;
            }
            final int length = value.codePointCount(0, value.length());
            final int maskCodePoint = mask.codePointAt(0);
            final int maskWidth = Width.of(maskCodePoint);
            if (maskWidth == 2) {
                return String.valueOf(Character.toChars(maskCodePoint)).repeat(length);
            }
            final StringBuilder out = new StringBuilder(length);
            for (int i = 0; i < length; i++) {
                out.appendCodePoint(maskCodePoint);
            }
            return out.toString();
        }
    }

    private TextInput() {
    }

    /**
     * Handles key and paste messages. Unfocused inputs and unhandled messages
     * are returned unchanged.
     *
     * @param state current state
     * @param msg   message
     * @return new state
     */
    public static State update(final State state, final Msg msg) {
        Objects.requireNonNull(state, "state");
        if (msg instanceof PasteMsg paste) {
            return state.focused() ? insertText(state, sanitize(paste.text())) : state;
        }
        if (!(msg instanceof KeyMsg key)) {
            return state;
        }
        if (!state.focused()) {
            return state;
        }
        if (key.is("backspace")) {
            if (state.cursor() == 0) {
                return state;
            }
            return deleteRange(state, state.cursor() - 1, state.cursor());
        }
        if (key.is("delete")) {
            if (state.cursor() >= codePointLength(state.value())) {
                return state;
            }
            return deleteRange(state, state.cursor(), state.cursor() + 1);
        }
        if (key.is("left")) {
            return state.cursor() == 0 ? state : state.withCursor(state.cursor() - 1);
        }
        if (key.is("right")) {
            return state.cursor() >= codePointLength(state.value())
                    ? state : state.withCursor(state.cursor() + 1);
        }
        if (key.is("home", "ctrl+a")) {
            return state.cursor() == 0 ? state : state.withCursor(0);
        }
        if (key.is("end", "ctrl+e")) {
            final int end = codePointLength(state.value());
            return state.cursor() == end ? state : state.withCursor(end);
        }
        if (key.is("ctrl+u")) {
            return state.cursor() == 0 ? state : deleteRange(state, 0, state.cursor());
        }
        if (key.is("ctrl+k")) {
            final int end = codePointLength(state.value());
            return state.cursor() == end ? state : deleteRange(state, state.cursor(), end);
        }
        if (key.is("ctrl+w")) {
            return deleteWordBeforeCursor(state);
        }
        if (!key.alt() && key.isRune()) {
            return insertText(state, sanitize(key.text()));
        }
        return state;
    }

    /**
     * Renders the input as a fixed-width single-line view, overlaying the
     * cursor as reverse video when focused.
     *
     * @param state current state
     * @return view
     */
    public static View view(final State state) {
        Objects.requireNonNull(state, "state");
        final int width = state.width();
        final boolean empty = state.value().isEmpty();
        final String shown = empty ? state.placeholder() : state.displayText();
        final boolean placeholderShown = empty;

        final List<Glyph> glyphs = new ArrayList<>();
        int cpIndex = 0;
        for (int i = 0; i < shown.length(); ) {
            final int cp = shown.codePointAt(i);
            i += Character.charCount(cp);
            final int w = Width.of(cp);
            if (w == 0) {
                continue;
            }
            Style style = placeholderShown ? Style.of().faint() : Style.of();
            final boolean isCursor = state.focused() && cpIndex == state.cursor();
            if (isCursor) {
                style = style.reverse();
            }
            glyphs.add(new Glyph(cp, w, style));
            cpIndex++;
        }
        final int contentCodePoints = empty ? 0 : codePointLength(shown);
        if (state.focused()) {
            final boolean emptyPlaceholder = empty && shown.isEmpty();
            final boolean atEnd = !empty && state.cursor() >= contentCodePoints;
            if (emptyPlaceholder || atEnd) {
                glyphs.add(new Glyph(' ', 1, Style.of().reverse()));
            }
        }

        final int scroll = state.scroll();
        return View.canvas(width, 1, canvas -> {
            int col = 0;
            for (final Glyph glyph : glyphs) {
                final int start = col;
                col += glyph.width();
                if (start < scroll) {
                    continue;
                }
                final int x = start - scroll;
                if (x + glyph.width() > width) {
                    break;
                }
                canvas.set(x, 0, glyph.codePoint(), glyph.style());
            }
        });
    }

    private record Glyph(int codePoint, int width, Style style) {
    }

    private static int codePointLength(final String value) {
        return value.codePointCount(0, value.length());
    }

    private static int utf16Offset(final String value, final int codePointIndex) {
        return value.offsetByCodePoints(0, codePointIndex);
    }

    private static String sanitize(final String text) {
        final StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); ) {
            final int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp < 0x20 || cp == 0x7F) {
                continue;
            }
            out.appendCodePoint(cp);
        }
        return out.toString();
    }

    private static State insertText(final State state, final String text) {
        if (text.isEmpty()) {
            return state;
        }
        final String value = state.value();
        final int offset = utf16Offset(value, state.cursor());
        final String next = value.substring(0, offset) + text + value.substring(offset);
        final int cursor = state.cursor() + codePointLength(text);
        return recomputeScroll(new State(next, cursor, state.placeholder(), state.width(), state.focused(),
                state.mask(), state.scroll()));
    }

    private static State deleteRange(final State state, final int from, final int to) {
        final String value = state.value();
        final int start = utf16Offset(value, from);
        final int end = utf16Offset(value, to);
        final String next = value.substring(0, start) + value.substring(end);
        return recomputeScroll(new State(next, from, state.placeholder(), state.width(), state.focused(),
                state.mask(), state.scroll()));
    }

    private static State deleteWordBeforeCursor(final State state) {
        final String value = state.value();
        int i = state.cursor();
        while (i > 0 && Character.isWhitespace(value.codePointBefore(utf16Offset(value, i)))) {
            i--;
        }
        while (i > 0 && !Character.isWhitespace(value.codePointBefore(utf16Offset(value, i)))) {
            i--;
        }
        return i == state.cursor() ? state : deleteRange(state, i, state.cursor());
    }

    private static State recomputeScroll(final State state) {
        final String shown = state.value().isEmpty() ? "" : state.displayText();
        final int cursorCol = Width.of(showPrefix(shown, state.cursor()));
        final int contentWidth = Width.of(shown);
        int scroll = state.scroll();
        final int cursorW = cursorCellWidth(shown, state.cursor(), contentWidth, cursorCol);
        if (cursorCol < scroll) {
            scroll = cursorCol;
        }
        if (cursorCol + cursorW > scroll + state.width()) {
            scroll = cursorCol + cursorW - state.width();
        }
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentWidth - state.width() + 1)));
        if (scroll == state.scroll()) {
            return state;
        }
        return new State(state.value(), state.cursor(), state.placeholder(), state.width(), state.focused(),
                state.mask(), scroll);
    }

    private static int cursorCellWidth(final String shown, final int cursor, final int contentWidth,
                                       final int cursorCol) {
        if (cursor >= contentWidth) {
            return 1;
        }
        final int length = codePointLength(shown);
        if (cursor >= length) {
            return 1;
        }
        final int offset = utf16Offset(shown, cursor);
        return Math.max(1, Width.of(shown.codePointAt(offset)));
    }

    private static String showPrefix(final String shown, final int codePointCount) {
        final int length = codePointLength(shown);
        final int count = Math.min(codePointCount, length);
        return shown.substring(0, utf16Offset(shown, count));
    }
}
