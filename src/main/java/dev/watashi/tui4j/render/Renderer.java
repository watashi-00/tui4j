package dev.watashi.tui4j.render;

import dev.watashi.tui4j.style.ColorProfile;
import dev.watashi.tui4j.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Converts a {@link View} into ANSI output for a terminal size using line-level
 * diffing.
 *
 * <p>The first frame and any frame whose terminal size changed are emitted in
 * full after clearing the screen. Later frames rewrite only rows whose encoded
 * content changed, positioning the cursor at the start of each changed row and
 * clearing its tail with {@code ESC[K}.
 */
public final class Renderer {

    private static final String CLEAR_SCREEN = "\u001b[2J\u001b[H";
    private static final String RESET_AND_CLEAR_TAIL = "\u001b[0m\u001b[K";

    private final ColorProfile profile;
    private List<String> lastRows = List.of();
    private int lastWidth = -1;
    private int lastHeight = -1;

    /**
     * Creates a renderer for a color profile.
     *
     * @param profile target color profile
     */
    public Renderer(final ColorProfile profile) {
        this.profile = Objects.requireNonNull(profile, "profile");
    }

    /**
     * Returns the color profile this renderer encodes for.
     *
     * @return the target color profile
     */
    public ColorProfile profile() {
        return profile;
    }

    /**
     * Forgets the previous frame so the next {@link #render} call is full.
     */
    public void reset() {
        lastRows = List.of();
        lastWidth = -1;
        lastHeight = -1;
    }

    /**
     * Renders a view into the given terminal box.
     *
     * @param view   view to render
     * @param width  terminal columns
     * @param height terminal rows
     * @return ANSI output to write, or {@code ""} when nothing changed
     */
    public String render(final View view, final int width, final int height) {
        Objects.requireNonNull(view, "view");
        if (width <= 0 || height <= 0) {
            return "";
        }
        final Surface surface = new Surface(width, height);
        surface.blit(view, 0, 0);
        final List<String> rows = new ArrayList<>(height);
        for (int y = 0; y < height; y++) {
            rows.add(AnsiEncoder.encodeRow(trimTrailingBlanks(surface.row(y)), profile));
        }

        final boolean full = width != lastWidth || height != lastHeight;
        final StringBuilder out = new StringBuilder();
        if (full) {
            out.append(CLEAR_SCREEN);
            for (int y = 0; y < height; y++) {
                appendPosition(out, y);
                out.append(rows.get(y)).append(RESET_AND_CLEAR_TAIL);
            }
        } else {
            for (int y = 0; y < height; y++) {
                final String row = rows.get(y);
                if (!row.equals(lastRows.get(y))) {
                    appendPosition(out, y);
                    out.append(row).append(RESET_AND_CLEAR_TAIL);
                }
            }
        }
        lastRows = List.copyOf(rows);
        lastWidth = width;
        lastHeight = height;
        return out.toString();
    }

    private static void appendPosition(final StringBuilder out, final int zeroBasedRow) {
        out.append("\u001b[").append(zeroBasedRow + 1).append(";1H");
    }

    private static List<Cell> trimTrailingBlanks(final List<Cell> row) {
        int end = row.size();
        while (end > 0 && row.get(end - 1).isInvisibleBlank()) {
            end--;
        }
        if (end == row.size()) {
            return row;
        }
        return row.subList(0, end);
    }
}
