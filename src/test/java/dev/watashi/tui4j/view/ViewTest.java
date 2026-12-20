package dev.watashi.tui4j.view;

import dev.watashi.tui4j.render.Cell;
import dev.watashi.tui4j.style.Align;
import dev.watashi.tui4j.style.Border;
import dev.watashi.tui4j.style.Color;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.style.Transform;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ViewTest {

    @Test
    void textSplitsLinesAndPadsToRectangle() {
        final View view = View.text("ab\nc");
        assertEquals(2, view.width());
        assertEquals(2, view.height());
        assertEquals("ab\nc", view.plain());
        assertEquals("ab", view.lines().get(0).text());
        assertEquals("c ", view.lines().get(1).text());
        assertEquals(Cell.BLANK, view.cellAt(1, 1));
        final View trailing = View.text("a\n");
        assertEquals(2, trailing.height());
        assertEquals("a\n", trailing.plain());
        assertSame(View.EMPTY, View.text(""));
        assertEquals(0, View.EMPTY.width());
        assertEquals(0, View.EMPTY.height());
        assertEquals("x", View.text("x\r").plain());
    }

    @Test
    void wideCharactersOccupyTwoCells() {
        final View view = View.text("\u4e2da");
        assertEquals(3, view.width());
        assertEquals('\u4e2d', view.cellAt(0, 0).codePoint());
        assertFalse(view.cellAt(0, 0).continuation());
        assertTrue(view.cellAt(1, 0).continuation());
        assertEquals('a', view.cellAt(2, 0).codePoint());
        assertEquals("\u4e2da", view.plain());
    }

    @Test
    void columnStacksAndPadsToWidestChild() {
        final View view = View.column(View.text("ab"), View.text("c"), View.text("def\ngh"));
        assertEquals(3, view.width());
        assertEquals(4, view.height());
        assertEquals("ab\nc\ndef\ngh", view.plain());
        assertEquals("ab ", view.lines().get(0).text());
        assertEquals("c  ", view.lines().get(1).text());
        assertEquals("def", view.lines().get(2).text());
        assertSame(View.EMPTY, View.column());
        assertSame(View.EMPTY, View.column(View.EMPTY, View.EMPTY));
    }

    @Test
    void rowPlacesSideBySideAndPadsToTallestChild() {
        final View view = View.row(View.text("a"), View.text("bc\nde"));
        assertEquals(3, view.width());
        assertEquals(2, view.height());
        assertEquals("abc\n de", view.plain());
        assertSame(View.EMPTY, View.row());
        assertSame(View.EMPTY, View.row(View.EMPTY, View.EMPTY));
    }

    @Test
    void canvasDrawsBoxesLinesAndText() {
        final View view = View.canvas(6, 4, canvas -> {
            canvas.box(0, 0, 6, 4, Border.NORMAL, Style.of());
            canvas.text(2, 1, "hi", Style.of());
            canvas.hline(1, 2, 4, '\u2500', Style.of());
        });
        assertEquals(6, view.width());
        assertEquals(4, view.height());
        assertEquals("\u250c\u2500\u2500\u2500\u2500\u2510\n\u2502 hi \u2502\n\u2502\u2500\u2500\u2500\u2500\u2502\n\u2514\u2500\u2500\u2500\u2500\u2518",
                view.plain());
    }

    @Test
    void canvasClipsOutOfBoundsAndDropsWideAtRightEdge() {
        final View view = View.canvas(2, 1, canvas -> {
            canvas.set(-1, 0, 'x', Style.of());
            canvas.text(1, 0, "\u4e2d", Style.of());
            canvas.set(0, 5, 'y', Style.of());
        });
        assertEquals("", view.plain());
        final View filled = View.canvas(3, 2, canvas -> canvas.fill(1, 0, 2, 2, '#', Style.of().bold()));
        assertEquals(" ##\n ##", filled.plain());
        assertTrue(filled.cellAt(1, 0).style().isBold());
    }

    @Test
    void placeAlignsAndClips() {
        final View centered = View.text("x").place(5, 3, Align.CENTER, Align.MIDDLE);
        assertEquals(5, centered.width());
        assertEquals(3, centered.height());
        assertEquals('x', centered.cellAt(2, 1).codePoint());
        assertEquals("\n  x\n", centered.plain());

        final View bottomRight = View.text("ab").place(4, 2, Align.RIGHT, Align.BOTTOM);
        assertEquals("\n  ab", bottomRight.plain());

        final View clipped = View.text("abcdef\nghijkl").place(3, 1, Align.LEFT, Align.TOP);
        assertEquals(3, clipped.width());
        assertEquals(1, clipped.height());
        assertEquals("abc", clipped.plain());
        assertSame(View.EMPTY, View.EMPTY.place(0, 0, Align.LEFT, Align.TOP));
        assertThrows(IllegalArgumentException.class, () -> View.EMPTY.place(-1, 0, Align.LEFT, Align.TOP));
    }

    @Test
    void styleAppliesPaddingAndBackground() {
        final Color bg = Color.hex("#102030");
        final Style style = Style.of().padding(1, 2).bg(bg);
        final View view = View.text("x").style(style);
        assertEquals(5, view.width());
        assertEquals(3, view.height());
        assertEquals("     \n  x  \n     ", view.plain());
        assertEquals("     ", view.lines().get(0).text());
        assertEquals(bg, view.cellAt(0, 0).style().bg());
        assertEquals(bg, view.cellAt(2, 1).style().bg());
        assertEquals(bg, view.cellAt(4, 2).style().bg());
    }

    @Test
    void styleDrawsRoundedBorderAroundPaddedContent() {
        final View view = View.text("hi").style(Style.of().padding(0, 1).border(Border.ROUNDED));
        assertEquals(6, view.width());
        assertEquals(3, view.height());
        assertEquals("\u256d\u2500\u2500\u2500\u2500\u256e\n\u2502 hi \u2502\n\u2570\u2500\u2500\u2500\u2500\u256f", view.plain());
    }

    @Test
    void styleBorderColorAppliesOnlyToBorderCells() {
        final Color teal = Color.hex("#5eead4");
        final Color text = Color.hex("#ffffff");
        final View view = View.text("x").style(Style.of().fg(text).border(Border.NORMAL, teal));
        assertEquals(teal, view.cellAt(0, 0).style().fg());
        assertEquals(teal, view.cellAt(2, 1).style().fg());
        assertEquals(text, view.cellAt(1, 1).style().fg());
        final View inherited = View.text("x").style(Style.of().fg(text).border(Border.NORMAL));
        assertEquals(text, inherited.cellAt(0, 0).style().fg());
    }

    @Test
    void styleWidthHeightAndAlignment() {
        final View wide = View.text("hi").style(Style.of().width(6).align(Align.CENTER));
        assertEquals(6, wide.width());
        assertEquals(1, wide.height());
        assertEquals("  hi  ", wide.lines().get(0).text());
        assertEquals("  hi", wide.plain());

        final View right = View.text("hi").style(Style.of().width(5).align(Align.RIGHT));
        assertEquals("   hi", right.plain());

        final View tall = View.text("hi").style(Style.of().height(3).align(Align.MIDDLE));
        assertEquals(3, tall.height());
        assertEquals("\nhi\n", tall.plain());
        assertEquals("hi", tall.lines().get(1).text());

        final View bottom = View.text("x").style(Style.of().width(3).height(2).align(Align.RIGHT).alignV(Align.BOTTOM));
        assertEquals("\n  x", bottom.plain());
    }

    @Test
    void styleMaxWidthWrapsAndMaxHeightClips() {
        final View wrapped = View.text("abcdef").style(Style.of().maxWidth(3));
        assertEquals(3, wrapped.width());
        assertEquals(2, wrapped.height());
        assertEquals("abc\ndef", wrapped.plain());

        final View wrappedWords = View.text("abc def").style(Style.of().maxWidth(3));
        assertEquals("abc\n de\nf", wrappedWords.plain());

        final View clipped = View.text("a\nb\nc").style(Style.of().maxHeight(2));
        assertEquals(2, clipped.height());
        assertEquals("a\nb", clipped.plain());

        final View both = View.text("abcdef").style(Style.of().maxWidth(2).maxHeight(2));
        assertEquals("ab\ncd", both.plain());
    }

    @Test
    void styleContentInheritsInkButKeepsOverrides() {
        final Color red = Color.hex("#ff0000");
        final Color blue = Color.hex("#0000ff");
        final View view = View.column(
                View.text("a").style(Style.of().fg(blue)),
                View.text("b"))
                .style(Style.of().fg(red).bold());
        assertEquals(blue, view.cellAt(0, 0).style().fg());
        assertTrue(view.cellAt(0, 0).style().isBold());
        assertEquals(red, view.cellAt(0, 1).style().fg());
        assertTrue(view.cellAt(0, 1).style().isBold());

        final View withBg = View.text("a").style(Style.of().bg(blue).fg(red));
        assertEquals(blue, withBg.cellAt(0, 0).style().bg());
        assertEquals(red, withBg.cellAt(0, 0).style().fg());
    }

    @Test
    void transformUppercasesLowercasesAndTrims() {
        assertEquals("ABC", View.text("abc").style(Style.of().transform(Transform.UPPERCASE)).plain());
        assertEquals("abc", View.text("ABC").style(Style.of().transform(Transform.LOWERCASE)).plain());
        final View trimmed = View.text("  hi  \n    x").style(Style.of().transform(Transform.TRIM));
        assertEquals(2, trimmed.width());
        assertEquals("x ", trimmed.lines().get(1).text());
        assertEquals("hi\nx", trimmed.plain());
        assertEquals(4, View.text("\u4e2d a ").style(Style.of().transform(Transform.TRIM)).width());
    }

    @Test
    void marginAddsTransparentOuterSpace() {
        final View view = View.text("x").style(Style.of().border(Border.NORMAL).margin(1, 2));
        assertEquals(7, view.width());
        assertEquals(5, view.height());
        assertEquals(' ', view.cellAt(0, 0).codePoint());
        assertEquals(Style.of(), view.cellAt(0, 0).style());
        assertEquals('\u250c', view.cellAt(2, 1).codePoint());
        assertEquals('x', view.cellAt(3, 2).codePoint());
        assertEquals('\u2518', view.cellAt(4, 3).codePoint());
        assertEquals('\u2502', view.cellAt(2, 2).codePoint());
        assertEquals('\u2514', view.cellAt(2, 3).codePoint());
    }

    @Test
    void stylingEmptyViewStillProducesBox() {
        final View view = View.EMPTY.style(Style.of().width(3).height(1).border(Border.NORMAL));
        assertEquals(5, view.width());
        assertEquals(3, view.height());
        assertEquals("\u250c\u2500\u2500\u2500\u2510\n\u2502   \u2502\n\u2514\u2500\u2500\u2500\u2518", view.plain());
    }

    @Test
    void styledSpacesRetainTrailingBackgroundInPlainOutput() {
        final Color bg = Color.hex("#000080");
        final View view = View.text("a  ").style(Style.of().bg(bg));
        assertEquals("a  ", view.plain());
    }

    @Test
    void styleBorderTitleDrawnOnTopEdgeAndTruncated() {
        final View view = View.text("content here")
                .style(Style.of().width(14).border(Border.NORMAL).borderTitle("PANEL"));
        assertEquals("┌─┤ PANEL ├────┐", view.lines().get(0).text());
        final View narrow = View.text("x")
                .style(Style.of().width(8).border(Border.NORMAL).borderTitle("VERY LONG TITLE"));
        assertEquals(10, narrow.lines().get(0).text().length());
        assertTrue(narrow.lines().get(0).text().startsWith("┌─┤ VERY"));
        final View cleared = View.text("x")
                .style(Style.of().width(8).border(Border.NORMAL).borderTitle("T").borderTitle(null));
        assertEquals("┌────────┐", cleared.lines().get(0).text());
    }

    @Test
    void canvasDrawEmbedsViewWithStylesAndClipping() {
        final View widget = View.text("ab\ncd").style(Style.of().fg(Color.ansi(2)));
        final View view = View.canvas(5, 3, canvas -> {
            canvas.text(0, 0, ".....", Style.of());
            canvas.draw(2, 1, widget);
            canvas.draw(4, 2, widget);
            canvas.draw(-1, -1, widget);
        });
        assertEquals("d....", view.lines().get(0).text());
        assertEquals("  ab ", view.lines().get(1).text());
        assertEquals("  cda", view.lines().get(2).text());
        assertEquals(Color.ansi(2), view.cellAt(2, 1).style().fg());
        assertEquals(Color.ansi(2), view.cellAt(4, 2).style().fg());
    }
}
