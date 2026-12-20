package dev.watashi.tui4j.style;

/**
 * Reference RGB values for the ANSI-16 and xterm-256 palettes.
 */
public final class Palette {

    private static final int[][] ANSI16 = {
            {0, 0, 0}, {128, 0, 0}, {0, 128, 0}, {128, 128, 0},
            {0, 0, 128}, {128, 0, 128}, {0, 128, 128}, {192, 192, 192},
            {128, 128, 128}, {255, 0, 0}, {0, 255, 0}, {255, 255, 0},
            {0, 0, 255}, {255, 0, 255}, {0, 255, 255}, {255, 255, 255}
    };

    private static final int[] CUBE_LEVELS = {0, 95, 135, 175, 215, 255};

    private Palette() {
    }

    /**
     * Returns the RGB triple for any color; the default color maps to black.
     *
     * @param color color
     * @return three components 0..255
     */
    public static int[] rgbOf(final Color color) {
        if (color instanceof Color.Rgb rgb) {
            return new int[]{rgb.r(), rgb.g(), rgb.b()};
        }
        if (color instanceof Color.Ansi ansi) {
            return ANSI16[ansi.index()].clone();
        }
        if (color instanceof Color.Indexed indexed) {
            return rgbOfIndexed(indexed.index());
        }
        return new int[]{0, 0, 0};
    }

    /**
     * Returns the RGB triple of an xterm 256-color index.
     *
     * @param index 0..255
     * @return three components 0..255
     */
    public static int[] rgbOfIndexed(final int index) {
        if (index < 16) {
            return ANSI16[index].clone();
        }
        if (index < 232) {
            final int n = index - 16;
            final int r = CUBE_LEVELS[n / 36];
            final int g = CUBE_LEVELS[(n / 6) % 6];
            final int b = CUBE_LEVELS[n % 6];
            return new int[]{r, g, b};
        }
        final int level = 8 + (index - 232) * 10;
        return new int[]{level, level, level};
    }

    /**
     * Returns the RGB triple of an ANSI-16 color.
     *
     * @param index 0..15
     * @return three components 0..255
     */
    public static int[] rgbOfAnsi(final int index) {
        return ANSI16[index].clone();
    }
}
