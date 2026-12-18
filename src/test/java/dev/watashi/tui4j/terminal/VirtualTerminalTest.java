package dev.watashi.tui4j.terminal;

import dev.watashi.tui4j.input.KeyDecoder;
import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.style.ColorProfile;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VirtualTerminalTest {

    @Test
    void defaultsAndExplicitConstruction() {
        final VirtualTerminal vt = new VirtualTerminal();
        assertEquals(new Size(80, 24), vt.size());
        assertTrue(vt.interactive());
        assertEquals(ColorProfile.TRUECOLOR, vt.colorProfile());
        assertEquals("xterm-256color", vt.type());
        assertFalse(vt.rawMode());

        final VirtualTerminal small = new VirtualTerminal(40, 10, ColorProfile.ANSI16, false);
        assertEquals(new Size(40, 10), small.size());
        assertFalse(small.interactive());
        assertEquals(ColorProfile.ANSI16, small.colorProfile());
        assertEquals("dumb", small.type());

        assertThrows(IllegalArgumentException.class, () -> new Size(-1, 10));
    }

    @Test
    void rawModeTokenRestoresState() {
        final VirtualTerminal vt = new VirtualTerminal();
        try (TerminalMode mode = vt.enterRawMode()) {
            assertTrue(vt.rawMode());
        }
        assertFalse(vt.rawMode());
    }

    @Test
    void writesAreCapturedAndStripped() {
        final VirtualTerminal vt = new VirtualTerminal();
        vt.write("\u001b[31mred\u001b[0m");
        vt.write(" plain");
        vt.flush();
        assertEquals("\u001b[31mred\u001b[0m plain", vt.output());
        assertEquals("red plain", vt.plainOutput());
        vt.clearOutput();
        assertEquals("", vt.output());
    }

    @Test
    void stripAnsiHandlesCommonSequences() {
        assertEquals("hello", VirtualTerminal.stripAnsi("\u001b[1;38;2;1;2;3mhello\u001b[0m"));
        assertEquals("body", VirtualTerminal.stripAnsi("\u001b]0;title\u0007body"));
        assertEquals("body", VirtualTerminal.stripAnsi("\u001b]0;title\u001b\\body"));
        assertEquals("x", VirtualTerminal.stripAnsi("\u001bMx"));
        assertEquals("a", VirtualTerminal.stripAnsi("a\u001b"));
        assertEquals("plain", VirtualTerminal.stripAnsi("plain"));
        assertEquals("no color", VirtualTerminal.stripAnsi("\u001b[?25lno color"));
    }

    @Test
    void awaitOutputReturnsWhenConditionMatchesAndFalseOnTimeout() throws InterruptedException {
        final VirtualTerminal vt = new VirtualTerminal();
        vt.write("hello world");
        assertTrue(vt.awaitOutput("hello", Duration.ofMillis(50)));
        assertFalse(vt.awaitOutput("missing", Duration.ofMillis(20)));
        assertTrue(vt.awaitOutput(s -> s.startsWith("hello") && s.endsWith("world"), Duration.ofMillis(50)));
    }

    @Test
    void awaitOutputWakesUpOnLaterWrite() throws Exception {
        final VirtualTerminal vt = new VirtualTerminal();
        final Thread writer = Thread.ofVirtual().start(() -> {
            try {
                Thread.sleep(20);
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            vt.write("ready");
        });
        assertTrue(vt.awaitOutput("ready", Duration.ofSeconds(2)));
        writer.join(Duration.ofSeconds(2));
    }

    @Test
    void resizeNotifiesListenersAndRemoveStopsNotifications() {
        final VirtualTerminal vt = new VirtualTerminal(80, 24);
        final AtomicInteger calls = new AtomicInteger();
        final Runnable listener = calls::incrementAndGet;
        vt.onResize(listener);
        vt.resize(100, 30);
        assertEquals(1, calls.get());
        assertEquals(new Size(100, 30), vt.size());
        vt.removeResizeListener(listener);
        vt.resize(120, 40);
        assertEquals(1, calls.get());
        assertEquals(new Size(120, 40), vt.size());
    }

    @Test
    void inputIsBlockingAndOrderedAcrossChunks() throws IOException {
        final VirtualTerminal vt = new VirtualTerminal();
        vt.type("ab");
        vt.type("c");
        vt.sendEof();
        final InputSource in = vt.input();
        final byte[] buffer = new byte[2];
        assertEquals(2, in.read(buffer, 0, 2));
        assertArrayEquals("ab".getBytes(StandardCharsets.UTF_8), buffer);
        assertEquals(1, in.read(buffer, 0, 2));
        assertEquals('c', buffer[0]);
        assertEquals(-1, in.read(buffer, 0, 2));
        assertEquals(-1, in.read(buffer, 0, 2));
    }

    @Test
    void blockingReadUnblocksWhenTerminalCloses() throws Exception {
        final VirtualTerminal vt = new VirtualTerminal();
        final AtomicInteger result = new AtomicInteger(Integer.MIN_VALUE);
        final Thread reader = Thread.ofVirtual().start(() -> {
            try {
                result.set(vt.input().read(new byte[8], 0, 8));
            } catch (final IOException e) {
                result.set(-99);
            }
        });
        // Give the virtual thread a chance to park, then close.
        Thread.yield();
        vt.close();
        reader.join(Duration.ofSeconds(2));
        assertFalse(reader.isAlive());
        assertEquals(-1, result.get());
    }

    @Test
    void sendKeyEncodesCanonicalNamesThatRoundTripThroughDecoder() {
        final List<String> keys = List.of(
                "a", "Z", "\u00e9", "\u65e5", "\ud83d\ude00",
                "enter", "tab", "backspace", "esc", " ",
                "up", "down", "right", "left", "home", "end",
                "insert", "delete", "pgup", "pgdown",
                "f1", "f2", "f3", "f4", "f5", "f6", "f7", "f8", "f9", "f10", "f11", "f12",
                "ctrl+c", "ctrl+a", "ctrl+z", "ctrl+@",
                "alt+a", "alt+enter", "alt+backspace",
                "ctrl+alt+a",
                "shift+tab", "shift+up", "alt+left", "ctrl+shift+up",
                "ctrl+alt+shift+down", "ctrl+delete", "alt+pgdown",
                "shift+f1", "ctrl+f5", "alt+shift+f12");
        for (final String key : keys) {
            final VirtualTerminal vt = new VirtualTerminal();
            vt.sendKey(key);
            final byte[] buffer = new byte[64];
            try {
                final int count = vt.input().read(buffer, 0, buffer.length);
                assertTrue(count > 0, "no bytes for " + key);
                final KeyDecoder decoder = new KeyDecoder();
                final List<Msg> out = new ArrayList<>();
                decoder.feed(buffer, 0, count, out::add);
                decoder.flush(out::add);
                assertEquals(1, out.size(), "decoded message count for " + key + ": " + out);
                final KeyMsg msg = (KeyMsg) out.getFirst();
                assertEquals(key, msg.key(), "round trip for key " + key);
            } catch (final IOException e) {
                throw new AssertionError(e);
            }
        }
    }

    @Test
    void sendKeyHandlesModifierVariants() {
        assertKey("ctrl+space", new KeyMsg("ctrl+@", "", false));
        assertKey("alt+space", new KeyMsg("alt+ ", " ", true));
        assertKey("shift+a", new KeyMsg("A", "A", false));
        assertKey("ctrl+b", new KeyMsg("ctrl+b", "", false));
    }

    private static void assertKey(final String name, final KeyMsg expected) {
        final VirtualTerminal vt = new VirtualTerminal();
        vt.sendKey(name);
        final byte[] buffer = new byte[64];
        try {
            final int count = vt.input().read(buffer, 0, buffer.length);
            final KeyDecoder decoder = new KeyDecoder();
            final List<Msg> out = new ArrayList<>();
            decoder.feed(buffer, 0, count, out::add);
            decoder.flush(out::add);
            assertEquals(List.of(expected), out, "for sendKey(" + name + ")");
        } catch (final IOException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void unknownKeyNamesAreRejected() {
        final VirtualTerminal vt = new VirtualTerminal();
        assertThrows(IllegalArgumentException.class, () -> vt.sendKey("not-a-key"));
        assertThrows(IllegalArgumentException.class, () -> vt.sendKey("f13"));
        assertThrows(IllegalArgumentException.class, () -> vt.sendKey("ctrl+shift+tab"));
        final AtomicBoolean reached = new AtomicBoolean();
        assertThrows(IllegalArgumentException.class, () -> vt.sendKey("meta+x"));
        assertFalse(reached.get());
    }
}
