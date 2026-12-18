package dev.watashi.tui4j.style;

import dev.watashi.tui4j.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Linear color gradients.
 */
public final class Gradient {

    private Gradient() {
    }

    /**
     * Interpolates {@code steps} colors from {@code a} to {@code b} inclusive.
     * Non-RGB inputs are converted through {@link Palette}.
     *
     * @param a     start color
     * @param b     end color
     * @param steps number of colors; zero or negative yields an empty list
     * @return interpolated colors
     */
    public static List<Color> between(final Color a, final Color b, final int steps) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        if (steps <= 0) {
            return List.of();
        }
        final int[] from = Palette.rgbOf(a);
        final int[] to = Palette.rgbOf(b);
        if (steps == 1) {
            return List.of(Color.rgb(from[0], from[1], from[2]));
        }
        final List<Color> result = new ArrayList<>(steps);
        for (int i = 0; i < steps; i++) {
            final double t = (double) i / (steps - 1);
            result.add(Color.rgb(
                    (int) Math.round(from[0] + (to[0] - from[0]) * t),
                    (int) Math.round(from[1] + (to[1] - from[1]) * t),
                    (int) Math.round(from[2] + (to[2] - from[2]) * t)));
        }
        return List.copyOf(result);
    }

    /**
     * Renders text with a horizontal color gradient applied per column.
     *
     * @param text text to color
     * @param a    color at the left edge
     * @param b    color at the right edge
     * @return a view with per-cell foreground colors
     */
    public static View apply(final String text, final Color a, final Color b) {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        if (text.isEmpty()) {
            return View.EMPTY;
        }
        final String[] lines = text.split("\n", -1);
        int width = 0;
        for (final String line : lines) {
            width = Math.max(width, Width.of(line));
        }
        final int height = lines.length;
        final List<Color> ramp = between(a, b, Math.max(1, width));
        final int finalWidth = width;
        return View.canvas(width, height, canvas -> {
            for (int row = 0; row < height; row++) {
                final String line = lines[row].endsWith("\r")
                        ? lines[row].substring(0, lines[row].length() - 1) : lines[row];
                int col = 0;
                for (int i = 0; i < line.length(); ) {
                    final int cp = line.codePointAt(i);
                    i += Character.charCount(cp);
                    final int w = Width.of(cp);
                    if (w == 0) {
                        continue;
                    }
                    if (col + w > finalWidth) {
                        break;
                    }
                    final Color color = ramp.get(Math.min(ramp.size() - 1, col));
                    canvas.set(col, row, cp, Style.of().fg(color));
                    col += w;
                }
            }
        });
    }
}
