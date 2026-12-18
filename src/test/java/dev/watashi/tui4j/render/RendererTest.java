package dev.watashi.tui4j.render;

import dev.watashi.tui4j.style.Color;
import dev.watashi.tui4j.style.ColorProfile;
import dev.watashi.tui4j.style.Palette;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.view.View;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RendererTest {

    private static String position(int row) {
        return "\u001b[" + row + ";1H";
    }

    private static String blankRow(int row) {
        return position(row) + "\u001b[0m\u001b[K";
    }

    @Test
    void firstFrameClearsScreenAndDrawsEveryRow() {
        final Renderer renderer = new Renderer(ColorProfile.TRUECOLOR);
        final String frame = renderer.render(View.text("hi"), 10, 3);
        assertEquals("\u001b[2J\u001b[H"
                + position(1) + "hi\u001b[0m\u001b[K"
                + blankRow(2) + blankRow(3), frame);
    }

    @Test
    void identicalFrameWritesNothing() {
        final Renderer renderer = new Renderer(ColorProfile.TRUECOLOR);
        assertFalse(renderer.render(View.text("hi\nthere"), 20, 4).isEmpty());
        assertEquals("", renderer.render(View.text("hi\nthere"), 20, 4));
    }

    @Test
    void onlyChangedRowsAreRewritten() {
        final Renderer renderer = new Renderer(ColorProfile.TRUECOLOR);
        renderer.render(View.text("hi\nho\nkeep"), 20, 4);
        final String diff = renderer.render(View.text("hi\nha\nkeep"), 20, 4);
        assertEquals(position(2) + "ha\u001b[0m\u001b[K", diff);
        final String clearRow = renderer.render(View.text("hi\n\nkeep"), 20, 4);
        assertEquals(blankRow(2), clearRow);
    }

    @Test
    void resizeTriggersFullClearAndRedraw() {
        final Renderer renderer = new Renderer(ColorProfile.TRUECOLOR);
        renderer.render(View.text("hi"), 10, 2);
        final String resized = renderer.render(View.text("hi"), 5, 3);
        assertTrue(resized.startsWith("\u001b[2J\u001b[H"));
        assertTrue(resized.contains(position(1) + "hi\u001b[0m\u001b[K"));
        assertTrue(resized.contains(blankRow(3)));
        final String reset = renderer.render(View.text("hi"), 5, 3);
        assertEquals("", reset);
    }

    @Test
    void clipsContentToTerminalBounds() {
        final Renderer renderer = new Renderer(ColorProfile.TRUECOLOR);
        final String frame = renderer.render(View.text("abcdef\nxyz"), 3, 1);
        assertEquals("\u001b[2J\u001b[H" + position(1) + "abc\u001b[0m\u001b[K", frame);
    }

    @Test
    void encodesStylesWithProfileDowngrade() {
        final View red = View.text("x").style(Style.of().bold().fg(Color.rgb(255, 0, 0)));

        final Renderer truecolor = new Renderer(ColorProfile.TRUECOLOR);
        assertTrue(truecolor.render(red, 5, 1).contains("\u001b[1;38;2;255;0;0mx\u001b[0m\u001b[K"));

        final Renderer ansi256 = new Renderer(ColorProfile.ANSI256);
        assertTrue(ansi256.render(red, 5, 1).contains("\u001b[1;38;5;196mx\u001b[0m\u001b[K"));

        final Renderer ansi16 = new Renderer(ColorProfile.ANSI16);
        assertTrue(ansi16.render(red, 5, 1).contains("\u001b[1;91mx\u001b[0m\u001b[K"));

        final Renderer noColor = new Renderer(ColorProfile.NO_COLOR);
        final String plain = noColor.render(red, 5, 1);
        assertTrue(plain.contains("\u001b[1mx\u001b[0m\u001b[K"));
        assertFalse(plain.contains("38"));
    }

    @Test
    void styleTransitionsResetBetweenCells() {
        final View view = View.row(
                View.text("a").style(Style.of().fg(Color.ansi(1))),
                View.text("b").style(Style.of().bold()));
        final Renderer renderer = new Renderer(ColorProfile.ANSI16);
        final String frame = renderer.render(view, 4, 1);
        assertEquals("\u001b[2J\u001b[H" + position(1)
                + "\u001b[31ma\u001b[0m\u001b[1mb\u001b[0m\u001b[K", frame);
    }

    @Test
    void styledBackgroundPreservesTrailingSpaces() {
        final View view = View.text("a ").style(Style.of().bg(Color.ansi(4)));
        final Renderer renderer = new Renderer(ColorProfile.ANSI16);
        final String frame = renderer.render(view, 6, 1);
        assertTrue(frame.contains("a \u001b[0m\u001b[K"), "frame: " + frame);
        assertFalse(frame.contains("a \u001b[0m   "), "default blanks are trimmed, not styled ones");
    }

    @Test
    void wideCharactersAreEmittedOnceAndDroppedAtRightEdge() {
        final Renderer renderer = new Renderer(ColorProfile.TRUECOLOR);
        final String full = renderer.render(View.text("\u4e2d"), 4, 1);
        assertEquals("\u001b[2J\u001b[H" + position(1) + "\u4e2d\u001b[0m\u001b[K", full);

        final Renderer edge = new Renderer(ColorProfile.TRUECOLOR);
        final String clipped = edge.render(View.text("a\u4e2d"), 2, 1);
        assertEquals("\u001b[2J\u001b[H" + position(1) + "a\u001b[0m\u001b[K", clipped);
    }

    @Test
    void rendererHandlesZeroSizeAndReset() {
        final Renderer renderer = new Renderer(ColorProfile.ANSI16);
        assertEquals("", renderer.render(View.text("hi"), 0, 5));
        assertEquals("", renderer.render(View.text("hi"), 5, 0));
        final String first = renderer.render(View.text("hi"), 5, 1);
        renderer.reset();
        assertEquals(first, renderer.render(View.text("hi"), 5, 1));
    }

    @Test
    void paletteHelpersMatchReferenceValues() {
        assertEquals(0, Palette.rgbOfIndexed(0)[0]);
        assertEquals(0, Palette.rgbOfIndexed(16)[0]);
        assertEquals(95, Palette.rgbOfIndexed(17)[2]);
        assertEquals(255, Palette.rgbOfIndexed(231)[0]);
        assertEquals(238, Palette.rgbOfIndexed(255)[0]);
        assertEquals(128, Palette.rgbOfAnsi(1)[0]);
        assertEquals(255, Palette.rgbOfAnsi(9)[0]);
    }
}
