package dev.watashi.tui4j.style;

import java.util.ArrayList;
import java.util.List;

/**
 * Terminal display width of Unicode text, plus width-aware truncation and
 * wrapping helpers.
 *
 * <p>Widths are approximated per code point: East Asian wide and emoji receive
 * width 2, combining marks and format characters width 0, everything else
 * width 1. Grapheme clusters are not shaped; ZWJ sequences count as the width
 * of their base plus zero for the joiners and variation selectors.
 */
public final class Width {

    private Width() {
    }

    /**
     * Returns the display width of one code point: 0, 1 or 2.
     *
     * @param codePoint Unicode code point
     * @return display width in terminal cells
     */
    public static int of(final int codePoint) {
        if (codePoint < 0x20 || (codePoint >= 0x7F && codePoint < 0xA0)) {
            return 0;
        }
        if (codePoint == 0xAD || codePoint == 0x200B || codePoint == 0x200C || codePoint == 0x200D
                || codePoint == 0x2060 || codePoint == 0xFEFF) {
            return 0;
        }
        if (codePoint >= 0xFE00 && codePoint <= 0xFE0F) {
            return 0;
        }
        final int type = Character.getType(codePoint);
        if (type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK
                || type == Character.FORMAT) {
            return 0;
        }
        return isWide(codePoint) ? 2 : 1;
    }

    /**
     * Returns the display width of a string, summing code point widths.
     *
     * @param text text to measure
     * @return display width in terminal cells
     */
    public static int of(final String text) {
        int total = 0;
        for (int i = 0; i < text.length(); ) {
            final int cp = text.codePointAt(i);
            total += of(cp);
            i += Character.charCount(cp);
        }
        return total;
    }

    /**
     * Truncates text to at most {@code width} cells, appending {@code …} when
     * anything was removed. Zero-width code points attached to kept code points
     * are preserved.
     *
     * @param text  text to truncate
     * @param width maximum display width
     * @return truncated text
     */
    public static String truncate(final String text, final int width) {
        if (width <= 0) {
            return "";
        }
        if (of(text) <= width) {
            return text;
        }
        if (width == 1) {
            return "\u2026";
        }
        final int limit = width - 1;
        final StringBuilder out = new StringBuilder();
        int used = 0;
        for (int i = 0; i < text.length(); ) {
            final int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            final int w = of(cp);
            if (w == 0) {
                out.appendCodePoint(cp);
                continue;
            }
            if (used + w > limit) {
                break;
            }
            used += w;
            out.appendCodePoint(cp);
        }
        return out.append('\u2026').toString();
    }

    /**
     * Wraps text to lines of at most {@code width} cells. Explicit newlines are
     * preserved (including a trailing empty line). Words longer than the width
     * are hard-broken; runs of spaces are collapsed to single separators.
     *
     * @param text  text to wrap
     * @param width maximum line width in cells, at least 1
     * @return wrapped lines
     */
    public static List<String> wrap(final String text, final int width) {
        final int limit = Math.max(1, width);
        final List<String> result = new ArrayList<>();
        final String[] paragraphs = text.split("\n", -1);
        for (final String paragraph : paragraphs) {
            wrapParagraph(paragraph, limit, result);
        }
        return result;
    }

    private static void wrapParagraph(final String paragraph, final int limit, final List<String> out) {
        final List<String> words = new ArrayList<>();
        int start = -1;
        for (int i = 0; i < paragraph.length(); i++) {
            if (paragraph.charAt(i) == ' ') {
                if (start >= 0) {
                    words.add(paragraph.substring(start, i));
                    start = -1;
                }
            } else if (start < 0) {
                start = i;
            }
        }
        if (start >= 0) {
            words.add(paragraph.substring(start));
        }
        if (words.isEmpty()) {
            out.add("");
            return;
        }
        final StringBuilder line = new StringBuilder();
        int lineWidth = 0;
        for (final String word : words) {
            final int wordWidth = of(word);
            if (lineWidth > 0 && lineWidth + 1 + wordWidth <= limit) {
                line.append(' ').append(word);
                lineWidth += 1 + wordWidth;
                continue;
            }
            if (lineWidth > 0) {
                out.add(line.toString());
                line.setLength(0);
                lineWidth = 0;
            }
            if (wordWidth <= limit) {
                line.append(word);
                lineWidth = wordWidth;
                continue;
            }
            for (int i = 0; i < word.length(); ) {
                final int cp = word.codePointAt(i);
                i += Character.charCount(cp);
                final int w = of(cp);
                if (w == 0) {
                    if (line.length() > 0) {
                        line.appendCodePoint(cp);
                    }
                    continue;
                }
                if (lineWidth + w > limit && lineWidth > 0) {
                    out.add(line.toString());
                    line.setLength(0);
                    lineWidth = 0;
                }
                line.appendCodePoint(cp);
                lineWidth += w;
            }
        }
        if (lineWidth > 0 || line.length() > 0) {
            out.add(line.toString());
        }
    }

    private static boolean isWide(final int cp) {
        if (cp < 0x1100) {
            return false;
        }
        for (final int[] range : WIDE_RANGES) {
            if (cp >= range[0] && cp <= range[1]) {
                return true;
            }
        }
        return false;
    }

    private static final int[][] WIDE_RANGES = {
            {0x1100, 0x115F},
            {0x231A, 0x231B},
            {0x23E9, 0x23EC},
            {0x23F0, 0x23F0},
            {0x23F3, 0x23F3},
            {0x25FD, 0x25FE},
            {0x2614, 0x2615},
            {0x2648, 0x2653},
            {0x267F, 0x267F},
            {0x2693, 0x2693},
            {0x26A1, 0x26A1},
            {0x26AA, 0x26AB},
            {0x26BD, 0x26BE},
            {0x26C4, 0x26C5},
            {0x26CE, 0x26CE},
            {0x26D4, 0x26D4},
            {0x26EA, 0x26EA},
            {0x26F2, 0x26F3},
            {0x26F5, 0x26F5},
            {0x26FA, 0x26FA},
            {0x26FD, 0x26FD},
            {0x2705, 0x2705},
            {0x270A, 0x270B},
            {0x2728, 0x2728},
            {0x274C, 0x274C},
            {0x274E, 0x274E},
            {0x2753, 0x2755},
            {0x2757, 0x2757},
            {0x2795, 0x2797},
            {0x27B0, 0x27B0},
            {0x27BF, 0x27BF},
            {0x2B1B, 0x2B1C},
            {0x2B50, 0x2B50},
            {0x2B55, 0x2B55},
            {0x2E80, 0x303E},
            {0x3041, 0x33FF},
            {0x3400, 0x4DBF},
            {0x4E00, 0x9FFF},
            {0xA000, 0xA4CF},
            {0xA960, 0xA97F},
            {0xAC00, 0xD7A3},
            {0xF900, 0xFAFF},
            {0xFE10, 0xFE19},
            {0xFE30, 0xFE6F},
            {0xFF00, 0xFF60},
            {0xFFE0, 0xFFE6},
            {0x1B000, 0x1B2FF},
            {0x1F000, 0x1FAFF},
            {0x20000, 0x3FFFD}
    };
}
