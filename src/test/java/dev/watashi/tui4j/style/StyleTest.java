package dev.watashi.tui4j.style;

import dev.watashi.tui4j.render.AnsiEncoder;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StyleTest {

    @Test
    void colorFactoriesParseAndClamp() {
        assertEquals(new Color.Rgb(255, 170, 0), Color.hex("#ffaa00"));
        assertEquals(new Color.Rgb(255, 170, 0), Color.hex("FFAA00"));
        assertEquals(new Color.Rgb(255, 0, 128), Color.rgb(300, -5, 128));
        assertEquals(new Color.Indexed(255), Color.indexed(999));
        assertEquals(new Color.Indexed(0), Color.indexed(-3));
        assertEquals(new Color.Ansi(15), Color.ansi(15));
        assertThrows(IllegalArgumentException.class, () -> Color.ansi(16));
        assertThrows(IllegalArgumentException.class, () -> Color.hex("#12345"));
        assertEquals("#ffaa00", ((Color.Rgb) Color.hex("#ffaa00")).toHex());
    }

    @Test
    void stylesAreImmutableFluentlyBuiltValues() {
        final Style base = Style.of();
        final Style styled = base.bold().fg(Color.hex("#ff0000")).padding(1, 2);
        assertFalse(base.isBold());
        assertTrue(base.fg() instanceof Color.Default);
        assertEquals(0, base.padTop());
        assertTrue(styled.isBold());
        assertEquals(Color.hex("#ff0000"), styled.fg());
        assertEquals(1, styled.padTop());
        assertEquals(2, styled.padLeft());
        assertEquals(new Color.Default(), Style.of().fg(Color.hex("#000000")).fg(null).fg());
    }

    @Test
    void negativeSpacingIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> Style.of().padding(-1));
        assertThrows(IllegalArgumentException.class, () -> Style.of().margin(0, -1));
        assertThrows(IllegalArgumentException.class, () -> Style.of().width(-2));
    }

    @Test
    void borderConstantsExposeGlyphs() {
        assertEquals('\u250c', Border.NORMAL.topLeft());
        assertEquals('\u256d', Border.ROUNDED.topLeft());
        assertEquals('\u2554', Border.DOUBLE.topLeft());
        assertEquals('\u250f', Border.THICK.topLeft());
        assertEquals('\u2588', Border.BLOCK.topLeft());
        assertEquals(' ', Border.HIDDEN.top());
        assertEquals('\u2502', Border.NORMAL.left());
        assertEquals('\u2518', Border.NORMAL.bottomRight());
    }

    @Test
    void sgrEncodesAttributesAndColorsInEveryProfile() {
        final Style style = Style.of().bold().italic().underline().reverse().strikethrough()
                .fg(Color.rgb(255, 0, 0)).bg(Color.rgb(0, 0, 255));
        assertEquals("1;3;4;7;9;38;2;255;0;0;48;2;0;0;255", AnsiEncoder.sgr(style, ColorProfile.TRUECOLOR));
        assertEquals("1;3;4;7;9;38;5;196;48;5;21", AnsiEncoder.sgr(style, ColorProfile.ANSI256));
        assertEquals("1;3;4;7;9;91;104", AnsiEncoder.sgr(style, ColorProfile.ANSI16));
        assertEquals("1;3;4;7;9", AnsiEncoder.sgr(style, ColorProfile.NO_COLOR));
        assertEquals("", AnsiEncoder.sgr(Style.of(), ColorProfile.TRUECOLOR));
    }

    @Test
    void paletteDowngradeFindsNearestColors() {
        assertEquals(16, AnsiEncoder.nearest256(0, 0, 0));
        assertEquals(231, AnsiEncoder.nearest256(255, 255, 255));
        assertEquals(196, AnsiEncoder.nearest256(255, 0, 0));
        assertEquals(21, AnsiEncoder.nearest256(0, 0, 255));
        assertEquals(9, AnsiEncoder.nearest16(255, 0, 0));
        assertEquals(12, AnsiEncoder.nearest16(0, 0, 255));
        assertEquals(0, AnsiEncoder.nearest16(1, 1, 1));
        assertEquals(15, AnsiEncoder.nearest16(250, 250, 250));
        assertEquals("38;5;196", AnsiEncoder.colorSgr(Color.rgb(250, 10, 10), true, ColorProfile.ANSI256));
        assertEquals("38;5;200", AnsiEncoder.colorSgr(Color.indexed(200), true, ColorProfile.ANSI256));
        assertEquals("38;5;200", AnsiEncoder.colorSgr(Color.indexed(200), true, ColorProfile.TRUECOLOR));
        assertEquals("91", AnsiEncoder.colorSgr(Color.indexed(196), true, ColorProfile.ANSI16));
        assertEquals("105", AnsiEncoder.colorSgr(Color.indexed(200), false, ColorProfile.ANSI16));
        assertEquals("", AnsiEncoder.colorSgr(Color.defaultColor(), true, ColorProfile.TRUECOLOR));
    }

    @Test
    void gradientInterpolatesEndpointsAndMidpoints() {
        final List<Color> ramp = Gradient.between(Color.rgb(255, 0, 0), Color.rgb(0, 0, 255), 3);
        assertEquals(List.of(Color.rgb(255, 0, 0), Color.rgb(128, 0, 128), Color.rgb(0, 0, 255)), ramp);
        assertEquals(List.of(), Gradient.between(Color.rgb(0, 0, 0), Color.rgb(1, 1, 1), 0));
        assertEquals(List.of(Color.rgb(10, 20, 30)),
                Gradient.between(Color.rgb(10, 20, 30), Color.rgb(200, 200, 200), 1));
    }

    @Test
    void gradientApplyAssignsPerCellColors() {
        final var view = Gradient.apply("abc", Color.rgb(255, 0, 0), Color.rgb(0, 0, 255));
        assertEquals(3, view.width());
        assertEquals(1, view.height());
        assertEquals(Color.rgb(255, 0, 0), view.cellAt(0, 0).style().fg());
        assertEquals(Color.rgb(0, 0, 255), view.cellAt(2, 0).style().fg());
        assertEquals("abc", view.plain());
    }
}
