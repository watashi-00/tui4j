package dev.watashi.tui4j.style;

import java.util.Objects;

/**
 * Immutable text and box-model style for a {@code View}.
 *
 * <p>Every mutator returns a new instance. Colors and attributes are inherited
 * by the styled view's content unless overridden; layout properties apply in
 * outer-to-inner order: margin, border, padding, content box.
 */
public final class Style {

    private static final Style DEFAULT = new Style();

    private final Color fg;
    private final Color bg;
    private final Color borderColor;
    private final boolean bold;
    private final boolean faint;
    private final boolean italic;
    private final boolean underline;
    private final boolean reverse;
    private final boolean strikethrough;
    private final int padTop;
    private final int padRight;
    private final int padBottom;
    private final int padLeft;
    private final int marginTop;
    private final int marginRight;
    private final int marginBottom;
    private final int marginLeft;
    private final Border border;
    private final Integer width;
    private final Integer height;
    private final Integer maxWidth;
    private final Integer maxHeight;
    private final Align alignH;
    private final Align alignV;
    private final Transform transform;
    private final String borderTitle;

    private Style() {
        this.fg = Color.defaultColor();
        this.bg = Color.defaultColor();
        this.borderColor = Color.defaultColor();
        this.bold = false;
        this.faint = false;
        this.italic = false;
        this.underline = false;
        this.reverse = false;
        this.strikethrough = false;
        this.padTop = 0;
        this.padRight = 0;
        this.padBottom = 0;
        this.padLeft = 0;
        this.marginTop = 0;
        this.marginRight = 0;
        this.marginBottom = 0;
        this.marginLeft = 0;
        this.border = null;
        this.width = null;
        this.height = null;
        this.maxWidth = null;
        this.maxHeight = null;
        this.alignH = Align.LEFT;
        this.alignV = Align.TOP;
        this.transform = null;
        this.borderTitle = null;
    }

    private Style(final Style s) {
        this.fg = s.fg;
        this.bg = s.bg;
        this.borderColor = s.borderColor;
        this.bold = s.bold;
        this.faint = s.faint;
        this.italic = s.italic;
        this.underline = s.underline;
        this.reverse = s.reverse;
        this.strikethrough = s.strikethrough;
        this.padTop = s.padTop;
        this.padRight = s.padRight;
        this.padBottom = s.padBottom;
        this.padLeft = s.padLeft;
        this.marginTop = s.marginTop;
        this.marginRight = s.marginRight;
        this.marginBottom = s.marginBottom;
        this.marginLeft = s.marginLeft;
        this.border = s.border;
        this.width = s.width;
        this.height = s.height;
        this.maxWidth = s.maxWidth;
        this.maxHeight = s.maxHeight;
        this.alignH = s.alignH;
        this.alignV = s.alignV;
        this.transform = s.transform;
        this.borderTitle = s.borderTitle;
    }

    /**
     * Returns the default style: no colors, attributes or box decorations.
     *
     * @return default style
     */
    public static Style of() {
        return DEFAULT;
    }

    /**
     * Alias for {@link #of()}: a style with no SGR attributes or colors.
     *
     * @return default style
     */
    public static Style plain() {
        return DEFAULT;
    }

    /**
     * Creates a style with explicit ink properties and no layout decorations.
     *
     * @param fg            foreground color
     * @param bg            background color
     * @param bold          bold attribute
     * @param faint         faint attribute
     * @param italic        italic attribute
     * @param underline     underline attribute
     * @param reverse       reverse attribute
     * @param strikethrough strikethrough attribute
     * @return the style
     */
    public static Style ink(final Color fg, final Color bg, final boolean bold, final boolean faint,
                            final boolean italic, final boolean underline, final boolean reverse,
                            final boolean strikethrough) {
        return new Style(fg == null ? Color.defaultColor() : fg, bg == null ? Color.defaultColor() : bg,
                Color.defaultColor(), bold, faint, italic, underline, reverse, strikethrough,
                0, 0, 0, 0, 0, 0, 0, 0, null, null, null, null, null, Align.LEFT, Align.TOP, null, null);
    }

    /**
     * Returns foreground color, never {@code null}.
     *
     * @return foreground color, never {@code null}
     */
    public Color fg() {
        return fg;
    }

    /**
     * Returns background color, never {@code null}.
     *
     * @return background color, never {@code null}
     */
    public Color bg() {
        return bg;
    }

    /**
     * Returns border color, never {@code null}.
     *
     * @return border color, never {@code null}
     */
    public Color borderColor() {
        return borderColor;
    }

    /**
     * Returns whether bold is set.
     *
     * @return whether bold is set
     */
    public boolean isBold() {
        return bold;
    }

    /**
     * Returns whether faint/dim is set.
     *
     * @return whether faint/dim is set
     */
    public boolean isFaint() {
        return faint;
    }

    /**
     * Returns whether italic is set.
     *
     * @return whether italic is set
     */
    public boolean isItalic() {
        return italic;
    }

    /**
     * Returns whether underline is set.
     *
     * @return whether underline is set
     */
    public boolean isUnderline() {
        return underline;
    }

    /**
     * Returns whether reverse video is set.
     *
     * @return whether reverse video is set
     */
    public boolean isReverse() {
        return reverse;
    }

    /**
     * Returns whether strikethrough is set.
     *
     * @return whether strikethrough is set
     */
    public boolean isStrikethrough() {
        return strikethrough;
    }

    /**
     * Returns top padding lines.
     *
     * @return top padding lines
     */
    public int padTop() {
        return padTop;
    }

    /**
     * Returns right padding columns.
     *
     * @return right padding columns
     */
    public int padRight() {
        return padRight;
    }

    /**
     * Returns bottom padding lines.
     *
     * @return bottom padding lines
     */
    public int padBottom() {
        return padBottom;
    }

    /**
     * Returns left padding columns.
     *
     * @return left padding columns
     */
    public int padLeft() {
        return padLeft;
    }

    /**
     * Returns top margin lines.
     *
     * @return top margin lines
     */
    public int marginTop() {
        return marginTop;
    }

    /**
     * Returns right margin columns.
     *
     * @return right margin columns
     */
    public int marginRight() {
        return marginRight;
    }

    /**
     * Returns bottom margin lines.
     *
     * @return bottom margin lines
     */
    public int marginBottom() {
        return marginBottom;
    }

    /**
     * Returns left margin columns.
     *
     * @return left margin columns
     */
    public int marginLeft() {
        return marginLeft;
    }

    /**
     * Returns border, or {@code null} when none is drawn.
     *
     * @return border, or {@code null} when none is drawn
     */
    public Border border() {
        return border;
    }

    /**
     * Returns fixed content width, or {@code null} when unset.
     *
     * @return fixed content width, or {@code null} when unset
     */
    public Integer width() {
        return width;
    }

    /**
     * Returns fixed content height, or {@code null} when unset.
     *
     * @return fixed content height, or {@code null} when unset
     */
    public Integer height() {
        return height;
    }

    /**
     * Returns maximum content width, or {@code null} when unset.
     *
     * @return maximum content width, or {@code null} when unset
     */
    public Integer maxWidth() {
        return maxWidth;
    }

    /**
     * Returns maximum content height, or {@code null} when unset.
     *
     * @return maximum content height, or {@code null} when unset
     */
    public Integer maxHeight() {
        return maxHeight;
    }

    /**
     * Returns horizontal content alignment.
     *
     * @return horizontal content alignment
     */
    public Align alignH() {
        return alignH;
    }

    /**
     * Returns vertical content alignment.
     *
     * @return vertical content alignment
     */
    public Align alignV() {
        return alignV;
    }

    /**
     * Returns text transform, or {@code null} when none.
     *
     * @return text transform, or {@code null} when none
     */
    public Transform transform() {
        return transform;
    }

    /**
     * Sets the foreground color.
     *
     * @param color color, or {@code null} to unset
     * @return a new style
     */
    public Style fg(final Color color) {
        return copy(new Style(this), color == null ? Color.defaultColor() : color, bg, borderColor, bold, faint,
                italic, underline, reverse, strikethrough, padTop, padRight, padBottom, padLeft,
                marginTop, marginRight, marginBottom, marginLeft,
                border, width, height, maxWidth, maxHeight, alignH, alignV, transform, borderTitle);
    }

    /**
     * Sets the background color.
     *
     * @param color color, or {@code null} to unset
     * @return a new style
     */
    public Style bg(final Color color) {
        return copy(new Style(this), fg, color == null ? Color.defaultColor() : color, borderColor, bold, faint,
                italic, underline, reverse, strikethrough, padTop, padRight, padBottom, padLeft,
                marginTop, marginRight, marginBottom, marginLeft,
                border, width, height, maxWidth, maxHeight, alignH, alignV, transform, borderTitle);
    }

    /**
     * Returns a style with bold enabled.
     *
     * @return a style with bold enabled
     */
    public Style bold() {
        return mutateAttrs(true, faint, italic, underline, reverse, strikethrough);
    }

    /**
     * Returns a style with faint enabled.
     *
     * @return a style with faint enabled
     */
    public Style faint() {
        return mutateAttrs(bold, true, italic, underline, reverse, strikethrough);
    }

    /**
     * Returns a style with italic enabled.
     *
     * @return a style with italic enabled
     */
    public Style italic() {
        return mutateAttrs(bold, faint, true, underline, reverse, strikethrough);
    }

    /**
     * Returns a style with underline enabled.
     *
     * @return a style with underline enabled
     */
    public Style underline() {
        return mutateAttrs(bold, faint, italic, true, reverse, strikethrough);
    }

    /**
     * Returns a style with reverse video enabled.
     *
     * @return a style with reverse video enabled
     */
    public Style reverse() {
        return mutateAttrs(bold, faint, italic, underline, true, strikethrough);
    }

    /**
     * Returns a style with strikethrough enabled.
     *
     * @return a style with strikethrough enabled
     */
    public Style strikethrough() {
        return mutateAttrs(bold, faint, italic, underline, reverse, true);
    }

    /**
     * Sets padding on all four sides.
     *
     * @param all cells on each side, non-negative
     * @return a new style
     */
    public Style padding(final int all) {
        return padding(all, all, all, all);
    }

    /**
     * Sets vertical and horizontal padding.
     *
     * @param vertical   top and bottom lines
     * @param horizontal left and right columns
     * @return a new style
     */
    public Style padding(final int vertical, final int horizontal) {
        return padding(vertical, horizontal, vertical, horizontal);
    }

    /**
     * Sets padding on each side.
     *
     * @param top    top lines
     * @param right  right columns
     * @param bottom bottom lines
     * @param left   left columns
     * @return a new style
     */
    public Style padding(final int top, final int right, final int bottom, final int left) {
        requireNonNegative("padding", top, right, bottom, left);
        return copy(new Style(this), fg, bg, borderColor, bold, faint, italic, underline, reverse,
                strikethrough, top, right, bottom, left,
                marginTop, marginRight, marginBottom, marginLeft,
                border, width, height, maxWidth, maxHeight, alignH, alignV, transform, borderTitle);
    }

    /**
     * Sets margin on all four sides.
     *
     * @param all cells on each side, non-negative
     * @return a new style
     */
    public Style margin(final int all) {
        return margin(all, all, all, all);
    }

    /**
     * Sets vertical and horizontal margin.
     *
     * @param vertical   top and bottom lines
     * @param horizontal left and right columns
     * @return a new style
     */
    public Style margin(final int vertical, final int horizontal) {
        return margin(vertical, horizontal, vertical, horizontal);
    }

    /**
     * Sets margin on each side.
     *
     * @param top    top lines
     * @param right  right columns
     * @param bottom bottom lines
     * @param left   left columns
     * @return a new style
     */
    public Style margin(final int top, final int right, final int bottom, final int left) {
        requireNonNegative("margin", top, right, bottom, left);
        return copy(new Style(this), fg, bg, borderColor, bold, faint, italic, underline, reverse,
                strikethrough, padTop, padRight, padBottom, padLeft,
                top, right, bottom, left,
                border, width, height, maxWidth, maxHeight, alignH, alignV, transform, borderTitle);
    }

    /**
     * Sets or clears the border. {@link Border#NONE} clears it.
     *
     * @param newBorder border, or {@code null}/{@code Border.NONE} for none
     * @return a new style
     */
    public Style border(final Border newBorder) {
        return border(newBorder, null);
    }

    /**
     * Sets or clears the border and its color.
     *
     * @param newBorder border, or {@code null}/{@code Border.NONE} for none
     * @param color     border foreground color, or {@code null} to inherit
     * @return a new style
     */
    public Style border(final Border newBorder, final Color color) {
        final Border effective = newBorder == Border.NONE ? null : newBorder;
        return copy(new Style(this), fg, bg, color == null ? Color.defaultColor() : color, bold, faint, italic,
                underline, reverse, strikethrough, padTop, padRight, padBottom, padLeft,
                marginTop, marginRight, marginBottom, marginLeft,
                effective, width, height, maxWidth, maxHeight, alignH, alignV, transform, borderTitle);
    }

    /**
     * Returns the title drawn on the top border edge, or {@code null}.
     *
     * @return border title or {@code null}
     */
    public String borderTitle() {
        return borderTitle;
    }

    /**
     * Sets a title drawn on the top border edge as {@code ┤ title ├},
     * truncated to fit. Only rendered when a border is set; {@code null}
     * or blank clears it.
     *
     * @param title title text, or {@code null} to clear
     * @return a new style
     */
    public Style borderTitle(final String title) {
        final String effective = title == null || title.isBlank() ? null : title;
        return copy(new Style(this), fg, bg, borderColor, bold, faint, italic, underline, reverse,
                strikethrough, padTop, padRight, padBottom, padLeft,
                marginTop, marginRight, marginBottom, marginLeft,
                border, width, height, maxWidth, maxHeight, alignH, alignV, transform, effective);
    }

    /**
     * Sets the fixed inner content width, or unsets it with {@code -1}.
     *
     * @param newWidth content width, or -1 to unset
     * @return a new style
     */
    public Style width(final int newWidth) {
        if (newWidth < -1) {
            throw new IllegalArgumentException("width must be >= -1, got: " + newWidth);
        }
        return copy(new Style(this), fg, bg, borderColor, bold, faint, italic, underline, reverse,
                strikethrough, padTop, padRight, padBottom, padLeft,
                marginTop, marginRight, marginBottom, marginLeft,
                border, newWidth < 0 ? null : newWidth, height, maxWidth, maxHeight, alignH, alignV, transform, borderTitle);
    }

    /**
     * Sets the fixed inner content height, or unsets it with {@code -1}.
     *
     * @param newHeight content height, or -1 to unset
     * @return a new style
     */
    public Style height(final int newHeight) {
        if (newHeight < -1) {
            throw new IllegalArgumentException("height must be >= -1, got: " + newHeight);
        }
        return copy(new Style(this), fg, bg, borderColor, bold, faint, italic, underline, reverse,
                strikethrough, padTop, padRight, padBottom, padLeft,
                marginTop, marginRight, marginBottom, marginLeft,
                border, width, newHeight < 0 ? null : newHeight, maxWidth, maxHeight, alignH, alignV, transform, borderTitle);
    }

    /**
     * Sets the maximum content width, or unsets it with {@code -1}.
     *
     * @param newMaxWidth maximum width, or -1 to unset
     * @return a new style
     */
    public Style maxWidth(final int newMaxWidth) {
        if (newMaxWidth < -1) {
            throw new IllegalArgumentException("maxWidth must be >= -1, got: " + newMaxWidth);
        }
        return copy(new Style(this), fg, bg, borderColor, bold, faint, italic, underline, reverse,
                strikethrough, padTop, padRight, padBottom, padLeft,
                marginTop, marginRight, marginBottom, marginLeft,
                border, width, height, newMaxWidth < 0 ? null : newMaxWidth, maxHeight, alignH, alignV, transform, borderTitle);
    }

    /**
     * Sets the maximum content height, or unsets it with {@code -1}.
     *
     * @param newMaxHeight maximum height, or -1 to unset
     * @return a new style
     */
    public Style maxHeight(final int newMaxHeight) {
        if (newMaxHeight < -1) {
            throw new IllegalArgumentException("maxHeight must be >= -1, got: " + newMaxHeight);
        }
        return copy(new Style(this), fg, bg, borderColor, bold, faint, italic, underline, reverse,
                strikethrough, padTop, padRight, padBottom, padLeft,
                marginTop, marginRight, marginBottom, marginLeft,
                border, width, height, maxWidth, newMaxHeight < 0 ? null : newMaxHeight, alignH, alignV, transform, borderTitle);
    }

    /**
     * Sets alignment: horizontal values set horizontal alignment, vertical
     * values set vertical alignment.
     *
     * @param align alignment
     * @return a new style
     */
    public Style align(final Align align) {
        Objects.requireNonNull(align, "align");
        if (align.isHorizontal()) {
            return alignH(align);
        }
        return alignV(align);
    }

    /**
     * Sets horizontal content alignment.
     *
     * @param align horizontal alignment
     * @return a new style
     */
    public Style alignH(final Align align) {
        Objects.requireNonNull(align, "align");
        return copy(new Style(this), fg, bg, borderColor, bold, faint, italic, underline, reverse,
                strikethrough, padTop, padRight, padBottom, padLeft,
                marginTop, marginRight, marginBottom, marginLeft,
                border, width, height, maxWidth, maxHeight, align.asHorizontal(), alignV, transform, borderTitle);
    }

    /**
     * Sets vertical content alignment.
     *
     * @param align vertical alignment
     * @return a new style
     */
    public Style alignV(final Align align) {
        Objects.requireNonNull(align, "align");
        return copy(new Style(this), fg, bg, borderColor, bold, faint, italic, underline, reverse,
                strikethrough, padTop, padRight, padBottom, padLeft,
                marginTop, marginRight, marginBottom, marginLeft,
                border, width, height, maxWidth, maxHeight, alignH, align.asVertical(), transform, borderTitle);
    }

    /**
     * Sets the text transform, or clears it with {@code null}.
     *
     * @param newTransform transform, or {@code null}
     * @return a new style
     */
    public Style transform(final Transform newTransform) {
        return copy(new Style(this), fg, bg, borderColor, bold, faint, italic, underline, reverse,
                strikethrough, padTop, padRight, padBottom, padLeft,
                marginTop, marginRight, marginBottom, marginLeft,
                border, width, height, maxWidth, maxHeight, alignH, alignV, newTransform, borderTitle);
    }

    /**
     * Returns whether this style has any visual effect (colors or attributes).
     *
     * @return true if anything would be emitted as SGR
     */
    public boolean isStyled() {
        return bold || faint || italic || underline || reverse || strikethrough
                || !(fg instanceof Color.Default) || !(bg instanceof Color.Default);
    }

    /**
     * Compares only visual properties (colors and attributes), ignoring layout.
     *
     * @param other style to compare
     * @return true if both produce the same SGR attributes
     */
    public boolean sameInk(final Style other) {
        return other != null && bold == other.bold && faint == other.faint && italic == other.italic
                && underline == other.underline && reverse == other.reverse
                && strikethrough == other.strikethrough && fg.equals(other.fg) && bg.equals(other.bg);
    }

    private Style mutateAttrs(final boolean newBold, final boolean newFaint, final boolean newItalic,
                              final boolean newUnderline, final boolean newReverse, final boolean newStrike) {
        return copy(new Style(this), fg, bg, borderColor, newBold, newFaint, newItalic, newUnderline,
                newReverse, newStrike, padTop, padRight, padBottom, padLeft,
                marginTop, marginRight, marginBottom, marginLeft,
                border, width, height, maxWidth, maxHeight, alignH, alignV, transform, borderTitle);
    }

    private static void requireNonNegative(final String name, final int a, final int b, final int c, final int d) {
        if (a < 0 || b < 0 || c < 0 || d < 0) {
            throw new IllegalArgumentException(name + " must be non-negative");
        }
    }

    @SuppressWarnings("checkstyle:ParameterNumber")
    private static Style copy(final Style base, final Color fg, final Color bg, final Color borderColor,
                              final boolean bold, final boolean faint, final boolean italic, final boolean underline,
                              final boolean reverse, final boolean strikethrough,
                              final int padTop, final int padRight, final int padBottom, final int padLeft,
                              final int marginTop, final int marginRight, final int marginBottom, final int marginLeft,
                              final Border border, final Integer width, final Integer height,
                              final Integer maxWidth, final Integer maxHeight,
                              final Align alignH, final Align alignV, final Transform transform,
                              final String borderTitle) {
        return new Style(fg, bg, borderColor, bold, faint, italic, underline, reverse, strikethrough,
                padTop, padRight, padBottom, padLeft, marginTop, marginRight, marginBottom, marginLeft,
                border, width, height, maxWidth, maxHeight, alignH, alignV, transform, borderTitle);
    }

    private Style(final Color fg, final Color bg, final Color borderColor, final boolean bold, final boolean faint,
                  final boolean italic, final boolean underline, final boolean reverse, final boolean strikethrough,
                  final int padTop, final int padRight, final int padBottom, final int padLeft,
                  final int marginTop, final int marginRight, final int marginBottom, final int marginLeft,
                  final Border border, final Integer width, final Integer height,
                  final Integer maxWidth, final Integer maxHeight,
                  final Align alignH, final Align alignV, final Transform transform,
                  final String borderTitle) {
        this.fg = fg;
        this.bg = bg;
        this.borderColor = borderColor;
        this.bold = bold;
        this.faint = faint;
        this.italic = italic;
        this.underline = underline;
        this.reverse = reverse;
        this.strikethrough = strikethrough;
        this.padTop = padTop;
        this.padRight = padRight;
        this.padBottom = padBottom;
        this.padLeft = padLeft;
        this.marginTop = marginTop;
        this.marginRight = marginRight;
        this.marginBottom = marginBottom;
        this.marginLeft = marginLeft;
        this.border = border;
        this.width = width;
        this.height = height;
        this.maxWidth = maxWidth;
        this.maxHeight = maxHeight;
        this.alignH = alignH;
        this.alignV = alignV;
        this.transform = transform;
        this.borderTitle = borderTitle;
    }
}
