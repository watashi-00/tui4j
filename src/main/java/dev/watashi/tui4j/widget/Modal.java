package dev.watashi.tui4j.widget;

import dev.watashi.tui4j.render.Cell;
import dev.watashi.tui4j.style.Border;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.view.Canvas;
import dev.watashi.tui4j.view.View;

import java.util.List;
import java.util.Objects;

/**
 * Modal dialog widget: a bordered box with a title and arbitrary content that
 * can be centered over a background view.
 */
public final class Modal {

    /**
     * Modal state.
     *
     * @param title   dialog title (may be empty)
     * @param content dialog body
     * @param width   desired total width including border and padding, or
     *                zero/negative for natural width
     */
    public record State(String title, View content, int width) {
        /**
         * Validates and normalizes the components.
         *
         * @param title dialog title (may be empty)
         * @param content dialog body
         * @param width desired total width including border and padding, or * zero/negative for natural width
         */
        public State {
            title = title == null ? "" : title;
            content = content == null ? View.EMPTY : content;
        }

        /**
         * Creates modal state.
         *
         * @param title   dialog title
         * @param content dialog body
         * @param width   desired total width, or 0 for natural width
         * @return modal state
         */
        public static State of(final String title, final View content, final int width) {
            return new State(title, content, width);
        }
    }

    /** Horizontal padding inside the dialog. */
    public static final int PAD_X = 2;

    /** Vertical padding inside the dialog. */
    public static final int PAD_Y = 1;

    private Modal() {
    }

    /**
     * Renders the modal box.
     *
     * @param state modal state
     * @return view
     */
    public static View view(final State state) {
        Objects.requireNonNull(state, "state");
        View body = state.content();
        if (!state.title().isEmpty()) {
            body = View.column(
                    View.text(state.title()).style(Style.of().bold()),
                    View.text(" "),
                    body);
        }
        Style box = Style.of().padding(PAD_Y, PAD_X).border(Border.ROUNDED);
        if (state.width() > 0) {
            final int inner = Math.max(0, state.width() - 2 - 2 * PAD_X);
            box = box.width(inner);
        }
        return body.style(box);
    }

    /**
     * Renders the modal centered over a background view. Cells outside the
     * modal are taken from the background; the modal area is opaque.
     *
     * @param state      modal state
     * @param background background view
     * @return composited view with the background's dimensions
     */
    public static View view(final State state, final View background) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(background, "background");
        final View modal = view(state);
        final int bw = background.width();
        final int bh = background.height();
        final int ox = Math.max(0, (bw - modal.width()) / 2);
        final int oy = Math.max(0, (bh - modal.height()) / 2);
        return View.canvas(bw, bh, canvas -> {
            paint(background, canvas, 0, 0);
            paint(modal, canvas, ox, oy);
        });
    }

    private static void paint(final View source, final Canvas canvas, final int originX, final int originY) {
        for (int y = 0; y < source.height(); y++) {
            for (int x = 0; x < source.width(); x++) {
                final int dx = originX + x;
                final int dy = originY + y;
                if (dx < 0 || dy < 0 || dx >= canvas.width() || dy >= canvas.height()) {
                    continue;
                }
                final Cell cell = source.cellAt(x, y);
                if (cell.continuation()) {
                    continue;
                }
                canvas.set(dx, dy, cell.codePoint(), cell.style());
            }
        }
    }
}
