package dev.watashi.tui4j.render;

import dev.watashi.tui4j.style.ColorProfile;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ColorProfileResolverTest {

    private static Map<String, String> env(final String... pairs) {
        final Map<String, String> map = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }

    @Test
    void noColorDisablesColorWhenNonEmpty() {
        assertEquals(ColorProfile.NO_COLOR, ColorProfileResolver.resolve(env("NO_COLOR", "1", "COLORTERM", "truecolor")));
        assertEquals(ColorProfile.NO_COLOR, ColorProfileResolver.resolve(env("NO_COLOR", " ")));
    }

    @Test
    void emptyNoColorDoesNotDisableColor() {
        assertEquals(ColorProfile.TRUECOLOR, ColorProfileResolver.resolve(env("NO_COLOR", "", "COLORTERM", "truecolor")));
    }

    @Test
    void dumbTerminalDisablesColor() {
        assertEquals(ColorProfile.NO_COLOR, ColorProfileResolver.resolve(env("TERM", "dumb", "COLORTERM", "truecolor")));
        assertEquals(ColorProfile.NO_COLOR, ColorProfileResolver.resolve(env("TERM", "xterm-256color"), "dumb"));
    }

    @Test
    void colorTermTruecolorAnd24BitWin() {
        assertEquals(ColorProfile.TRUECOLOR, ColorProfileResolver.resolve(env("TERM", "xterm-256color", "COLORTERM", "truecolor")));
        assertEquals(ColorProfile.TRUECOLOR, ColorProfileResolver.resolve(env("COLORTERM", "24bit")));
        assertEquals(ColorProfile.TRUECOLOR, ColorProfileResolver.resolve(env("COLORTERM", "TrueColor")));
    }

    @Test
    void termWith256ColorSelectsAnsi256() {
        assertEquals(ColorProfile.ANSI256, ColorProfileResolver.resolve(env("TERM", "xterm-256color")));
        assertEquals(ColorProfile.ANSI256, ColorProfileResolver.resolve(Map.of(), "screen-256color"));
    }

    @Test
    void fallbackIsAnsi16() {
        assertEquals(ColorProfile.ANSI16, ColorProfileResolver.resolve(env("TERM", "xterm")));
        assertEquals(ColorProfile.ANSI16, ColorProfileResolver.resolve(env()));
        assertEquals(ColorProfile.ANSI16, ColorProfileResolver.resolve(env(), null));
    }

    @Test
    void terminalTypeIsUsedWhenEnvTermIsMissing() {
        assertEquals(ColorProfile.ANSI256, ColorProfileResolver.resolve(env(), "xterm-256color"));
        assertEquals(ColorProfile.ANSI256, ColorProfileResolver.resolve(env("TERM", "xterm"), "xterm-256color"));
    }
}
