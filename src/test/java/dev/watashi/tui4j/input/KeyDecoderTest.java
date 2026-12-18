package dev.watashi.tui4j.input;

import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.msg.MouseMsg;
import dev.watashi.tui4j.msg.PasteMsg;
import dev.watashi.tui4j.runtime.ManualScheduler;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeyDecoderTest {

    private static List<Msg> decode(final String input) {
        return decode(input.getBytes(StandardCharsets.UTF_8));
    }

    private static List<Msg> decode(final byte[]... chunks) {
        final KeyDecoder decoder = new KeyDecoder();
        final List<Msg> out = new ArrayList<>();
        for (final byte[] chunk : chunks) {
            decoder.feed(chunk, 0, chunk.length, out::add);
        }
        return out;
    }

    private static KeyMsg singleKey(final String input) {
        final List<Msg> out = decode(input);
        assertEquals(1, out.size(), "expected exactly one message for " + input);
        return assertInstanceOf(KeyMsg.class, out.getFirst());
    }

    private static byte[] bytes(final int... values) {
        final byte[] result = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = (byte) values[i];
        }
        return result;
    }

    @Test
    void printableAsciiBecomesRuneKeys() {
        assertEquals(new KeyMsg("a", "a", false), singleKey("a"));
        assertEquals(new KeyMsg(" ", " ", false), singleKey(" "));
        assertEquals(new KeyMsg("~", "~", false), singleKey("~"));
        final List<Msg> all = decode("aZ09 !~");
        assertEquals(7, all.size());
        assertEquals(new KeyMsg("Z", "Z", false), all.get(1));
    }

    @Test
    void controlBytesMapToCanonicalNames() {
        assertEquals("enter", singleKey("\r").key());
        assertEquals("ctrl+j", singleKey("\n").key());
        assertEquals("tab", singleKey("\t").key());
        assertEquals("backspace", singleKey("\b").key());
        assertEquals("backspace", singleKey("\u007f").key());
        assertEquals("ctrl+@", singleKey("\u0000").key());
        assertEquals("ctrl+a", singleKey("\u0001").key());
        assertEquals("ctrl+c", singleKey("\u0003").key());
        assertEquals("ctrl+z", singleKey("\u001a").key());
        final KeyMsg ctrlC = singleKey("\u0003");
        assertFalse(ctrlC.isRune());
        assertFalse(ctrlC.alt());
        assertTrue(ctrlC.is("q", "ctrl+c"));
        assertFalse(ctrlC.is("q", "esc"));
    }

    @Test
    void unsupportedControlBytesAreSwallowed() {
        assertTrue(decode(bytes(0x1C, 0x1D, 0x1E, 0x1F)).isEmpty());
    }

    @Test
    void csiNavigationAndEditingKeys() {
        assertEquals("up", singleKey("\u001b[A").key());
        assertEquals("down", singleKey("\u001b[B").key());
        assertEquals("right", singleKey("\u001b[C").key());
        assertEquals("left", singleKey("\u001b[D").key());
        assertEquals("home", singleKey("\u001b[H").key());
        assertEquals("end", singleKey("\u001b[F").key());
        assertEquals("home", singleKey("\u001b[1~").key());
        assertEquals("home", singleKey("\u001b[7~").key());
        assertEquals("end", singleKey("\u001b[4~").key());
        assertEquals("end", singleKey("\u001b[8~").key());
        assertEquals("insert", singleKey("\u001b[2~").key());
        assertEquals("delete", singleKey("\u001b[3~").key());
        assertEquals("pgup", singleKey("\u001b[5~").key());
        assertEquals("pgdown", singleKey("\u001b[6~").key());
        assertEquals("shift+tab", singleKey("\u001b[Z").key());
    }

    @Test
    void functionKeysFromCsiAndSs3() {
        assertEquals("f1", singleKey("\u001bOP").key());
        assertEquals("f2", singleKey("\u001bOQ").key());
        assertEquals("f3", singleKey("\u001bOR").key());
        assertEquals("f4", singleKey("\u001bOS").key());
        assertEquals("f1", singleKey("\u001b[P").key());
        assertEquals("f1", singleKey("\u001b[11~").key());
        assertEquals("f2", singleKey("\u001b[12~").key());
        assertEquals("f3", singleKey("\u001b[13~").key());
        assertEquals("f4", singleKey("\u001b[14~").key());
        assertEquals("f5", singleKey("\u001b[15~").key());
        assertEquals("f6", singleKey("\u001b[17~").key());
        assertEquals("f7", singleKey("\u001b[18~").key());
        assertEquals("f8", singleKey("\u001b[19~").key());
        assertEquals("f9", singleKey("\u001b[20~").key());
        assertEquals("f10", singleKey("\u001b[21~").key());
        assertEquals("f11", singleKey("\u001b[23~").key());
        assertEquals("f12", singleKey("\u001b[24~").key());
        assertEquals("up", singleKey("\u001bOA").key());
        assertEquals("home", singleKey("\u001bOH").key());
        assertEquals("end", singleKey("\u001bOF").key());
    }

    @Test
    void modifiersUseCanonicalOrder() {
        assertEquals(new KeyMsg("shift+up", "", false), singleKey("\u001b[1;2A"));
        assertEquals(new KeyMsg("alt+up", "", true), singleKey("\u001b[1;3A"));
        assertEquals(new KeyMsg("alt+shift+up", "", true), singleKey("\u001b[1;4A"));
        assertEquals(new KeyMsg("ctrl+up", "", false), singleKey("\u001b[1;5A"));
        assertEquals(new KeyMsg("ctrl+shift+down", "", false), singleKey("\u001b[1;6B"));
        assertEquals(new KeyMsg("ctrl+alt+right", "", true), singleKey("\u001b[1;7C"));
        assertEquals(new KeyMsg("ctrl+alt+shift+left", "", true), singleKey("\u001b[1;8D"));
        assertEquals(new KeyMsg("ctrl+delete", "", false), singleKey("\u001b[3;5~"));
        assertEquals(new KeyMsg("shift+pgup", "", false), singleKey("\u001b[5;2~"));
        assertEquals(new KeyMsg("ctrl+f5", "", false), singleKey("\u001b[15;5~"));
        assertEquals(new KeyMsg("alt+shift+f1", "", true), singleKey("\u001b[1;4P"));
        assertEquals(new KeyMsg("ctrl+home", "", false), singleKey("\u001b[1;5H"));
        assertEquals(new KeyMsg("shift+end", "", false), singleKey("\u001b[1;2F"));
    }

    @Test
    void altPrefixProducesAltKeys() {
        assertEquals(new KeyMsg("alt+a", "a", true), singleKey("\u001ba"));
        assertEquals(new KeyMsg("alt+enter", "", true), singleKey("\u001b\r"));
        assertEquals(new KeyMsg("alt+backspace", "", true), singleKey("\u001b\u007f"));
        assertEquals(new KeyMsg("alt+\u00e9", "\u00e9", true), singleKey("\u001b\u00e9"));
        assertTrue(singleKey("\u001ba").is("alt+a"));
    }

    @Test
    void escapeAloneResolvesAfterDelayUsingScheduler() {
        final ManualScheduler scheduler = new ManualScheduler();
        final KeyDecoder decoder = new KeyDecoder(Duration.ofMillis(25), scheduler);
        final List<Msg> out = new ArrayList<>();

        decoder.feed(bytes(0x1B), 0, 1, out::add);
        assertTrue(decoder.escapePending());
        assertTrue(out.isEmpty());

        assertEquals(0, scheduler.advance(Duration.ofMillis(24)));
        assertTrue(out.isEmpty());
        assertTrue(decoder.escapePending());

        assertEquals(1, scheduler.advance(Duration.ofMillis(1)));
        assertFalse(decoder.escapePending());
        assertEquals(List.of(new KeyMsg("esc", "", false)), out);
    }

    @Test
    void escapeFollowedByCharBeforeTimeoutCancelsTimer() {
        final ManualScheduler scheduler = new ManualScheduler();
        final KeyDecoder decoder = new KeyDecoder(Duration.ofMillis(25), scheduler);
        final List<Msg> out = new ArrayList<>();

        decoder.feed(bytes(0x1B), 0, 1, out::add);
        scheduler.advance(Duration.ofMillis(10));
        decoder.feed(new byte[]{'a'}, 0, 1, out::add);
        scheduler.advance(Duration.ofMillis(100));

        assertEquals(List.of(new KeyMsg("alt+a", "a", true)), out);
        assertFalse(decoder.escapePending());
    }

    @Test
    void doubleEscapeOverwritesStaleTimer() {
        final ManualScheduler scheduler = new ManualScheduler();
        final KeyDecoder decoder = new KeyDecoder(Duration.ofMillis(25), scheduler);
        final List<Msg> out = new ArrayList<>();

        decoder.feed(bytes(0x1B), 0, 1, out::add);
        scheduler.advance(Duration.ofMillis(10));
        decoder.feed(bytes(0x1B), 0, 1, out::add);
        assertEquals(List.of(new KeyMsg("esc", "", false)), out);
        assertTrue(decoder.escapePending());

        // 20 ms after the second ESC: the stale timer from the first must not fire.
        scheduler.advance(Duration.ofMillis(20));
        assertTrue(out.size() == 1);
        assertTrue(decoder.escapePending());

        scheduler.advance(Duration.ofMillis(5));
        assertEquals(2, out.size());
        assertEquals(new KeyMsg("esc", "", false), out.get(1));
        assertFalse(decoder.escapePending());
    }

    @Test
    void escapeResolvedBeforeLaterCharacter() {
        final ManualScheduler scheduler = new ManualScheduler();
        final KeyDecoder decoder = new KeyDecoder(Duration.ofMillis(25), scheduler);
        final List<Msg> out = new ArrayList<>();

        decoder.feed(bytes(0x1B), 0, 1, out::add);
        scheduler.advance(Duration.ofMillis(25));
        decoder.feed(new byte[]{'a'}, 0, 1, out::add);

        assertEquals(List.of(new KeyMsg("esc", "", false), new KeyMsg("a", "a", false)), out);
    }

    @Test
    void escapeSequencesSplitAcrossChunksAreDecoded() {
        assertEquals("up", singleKey("\u001b[A").key());
        final List<Msg> split = decode(bytes(0x1B), bytes('['), bytes('A'));
        assertEquals(List.of(new KeyMsg("up", "", false)), split);
        final List<Msg> splitCsi = decode(bytes(0x1B, '['), bytes('1', ';', '5'), bytes('C'));
        assertEquals(List.of(new KeyMsg("ctrl+right", "", false)), splitCsi);
    }

    @Test
    void flushResolvesPendingEscapeWithoutScheduler() {
        final KeyDecoder decoder = new KeyDecoder();
        final List<Msg> out = new ArrayList<>();
        decoder.feed(bytes(0x1B), 0, 1, out::add);
        assertTrue(decoder.escapePending());
        assertTrue(out.isEmpty());

        decoder.flush(out::add);
        decoder.flush(out::add);
        assertEquals(List.of(new KeyMsg("esc", "", false)), out);
        assertFalse(decoder.escapePending());
    }

    @Test
    void utf8TextIsDecodedIntoRunes() {
        final List<Msg> out = decode("h\u00e9\u65e5\u672c\ud83d\ude00");
        assertEquals(5, out.size());
        assertEquals(new KeyMsg("\u00e9", "\u00e9", false), out.get(1));
        assertEquals(new KeyMsg("\u65e5", "\u65e5", false), out.get(2));
        assertEquals(new KeyMsg("\ud83d\ude00", "\ud83d\ude00", false), out.get(4));
        assertTrue(((KeyMsg) out.get(4)).isRune());
    }

    @Test
    void utf8SplitAcrossChunksIsBuffered() {
        final byte[] encoded = "\u00e9".getBytes(StandardCharsets.UTF_8);
        final List<Msg> out = decode(new byte[]{encoded[0]}, new byte[]{encoded[1]});
        assertEquals(List.of(new KeyMsg("\u00e9", "\u00e9", false)), out);

        final byte[] emoji = "\ud83d\ude00".getBytes(StandardCharsets.UTF_8);
        final List<Msg> split = decode(new byte[]{emoji[0], emoji[1]}, new byte[]{emoji[2]}, new byte[]{emoji[3]});
        assertEquals(List.of(new KeyMsg("\ud83d\ude00", "\ud83d\ude00", false)), split);
    }

    @Test
    void invalidUtf8BecomesReplacementCharacter() {
        final List<Msg> loneContinuation = decode(bytes(0x80));
        assertEquals(List.of(new KeyMsg("\uFFFD", "\uFFFD", false)), loneContinuation);

        final List<Msg> incompleteThenAscii = decode(bytes(0xC3), new byte[]{'a'});
        assertEquals(List.of(
                new KeyMsg("\uFFFD", "\uFFFD", false),
                new KeyMsg("a", "a", false)), incompleteThenAscii);

        final List<Msg> overlong = decode(bytes(0xE0, 0x80, 0xAF));
        assertEquals(List.of(new KeyMsg("\uFFFD", "\uFFFD", false)), overlong);

        final List<Msg> surrogate = decode(bytes(0xED, 0xA0, 0x80));
        assertEquals(List.of(new KeyMsg("\uFFFD", "\uFFFD", false)), surrogate);

        final List<Msg> invalidLeadThenValid = decode(bytes(0xFF), new byte[]{'z'});
        assertEquals(List.of(
                new KeyMsg("\uFFFD", "\uFFFD", false),
                new KeyMsg("z", "z", false)), invalidLeadThenValid);
    }

    @Test
    void bracketedPasteBecomesPasteMessage() {
        final List<Msg> out = decode("\u001b[200~hello\r\nworld\rx\u001b[201~");
        assertEquals(List.of(new PasteMsg("hello\nworld\nx")), out);
    }

    @Test
    void pasteDoesNotParseKeysInside() {
        final List<Msg> out = decode("\u001b[200~a\u001b[Ab\u001b]0;t\u0007\u001b[201~");
        assertEquals(List.of(new PasteMsg("a\u001b[Ab\u001b]0;t\u0007")), out);
    }

    @Test
    void pasteHandlesNearlyMatchingTerminator() {
        final List<Msg> out = decode("\u001b[200~x\u001b[201y\u001b[201~");
        assertEquals(List.of(new PasteMsg("x\u001b[201y")), out);
    }

    @Test
    void pasteSplitAcrossChunksAndFollowedByKeys() {
        final KeyDecoder decoder = new KeyDecoder();
        final List<Msg> out = new ArrayList<>();
        final String pasted = "\u001b[200~line1\nline2\u001b[201~z";
        final byte[] all = pasted.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < all.length; i++) {
            decoder.feed(all, i, 1, out::add);
        }
        assertEquals(List.of(new PasteMsg("line1\nline2"), new KeyMsg("z", "z", false)), out);
        assertFalse(decoder.inPaste());
    }

    @Test
    void mouseIsIgnoredByDefaultAndDecodedWhenEnabled() {
        final String press = "\u001b[<0;10;5M";
        assertTrue(decode(press).isEmpty());

        final KeyDecoder decoder = new KeyDecoder(KeyDecoder.DEFAULT_ESC_DELAY, null, true);
        final List<Msg> out = new ArrayList<>();
        decoder.feed(press.getBytes(StandardCharsets.UTF_8), 0, press.length(), out::add);
        assertEquals(List.of(new MouseMsg(0, 4, 9, true, false, false)), out);

        decoder.feed("\u001b[<0;10;5m".getBytes(StandardCharsets.UTF_8), 0, 10, out::add);
        assertEquals(new MouseMsg(0, 4, 9, false, true, false), out.get(1));

        final String wheel = "\u001b[<64;3;2M";
        decoder.feed(wheel.getBytes(StandardCharsets.UTF_8), 0, wheel.length(), out::add);
        assertEquals(new MouseMsg(0, 1, 2, true, false, true), out.get(2));
    }

    @Test
    void unknownAndOscSequencesAreSwallowed() {
        assertEquals(List.of(new KeyMsg("a", "a", false)), decode("\u001b[99~a"));
        assertEquals(List.of(new KeyMsg("a", "a", false)), decode("\u001b[?25ha"));
        assertEquals(List.of(new KeyMsg("a", "a", false)), decode("\u001b[1;2;3;4;5Aa"));
        assertEquals(List.of(new KeyMsg("a", "a", false)), decode("\u001b[999999999999999999999~a"));
        assertEquals(List.of(new KeyMsg("a", "a", false)), decode("\u001b]0;window title\u0007a"));
        assertEquals(List.of(new KeyMsg("a", "a", false)), decode("\u001b]0;title\u001b\\a"));
    }

    @Test
    void malformedCsiAbortedByEscapeIsSwallowedAndNewEscapeStarts() {
        final ManualScheduler scheduler = new ManualScheduler();
        final KeyDecoder decoder = new KeyDecoder(Duration.ofMillis(25), scheduler);
        final List<Msg> out = new ArrayList<>();
        decoder.feed("\u001b[12".getBytes(StandardCharsets.UTF_8), 0, 4, out::add);
        decoder.feed(bytes(0x1B), 0, 1, out::add);
        assertTrue(decoder.escapePending());
        scheduler.advance(Duration.ofMillis(25));
        assertEquals(List.of(new KeyMsg("esc", "", false)), out);
    }

    @Test
    void feedHonoursOffsetAndLength() {
        final KeyDecoder decoder = new KeyDecoder();
        final List<Msg> out = new ArrayList<>();
        final byte[] buffer = "xxayy".getBytes(StandardCharsets.UTF_8);
        decoder.feed(buffer, 2, 1, out::add);
        assertEquals(List.of(new KeyMsg("a", "a", false)), out);
    }

    @Test
    void resetClearsPendingStateAndCancelsTimer() {
        final ManualScheduler scheduler = new ManualScheduler();
        final KeyDecoder decoder = new KeyDecoder(Duration.ofMillis(25), scheduler);
        final List<Msg> out = new ArrayList<>();
        decoder.feed(bytes(0x1B), 0, 1, out::add);
        decoder.reset();
        scheduler.advance(Duration.ofMillis(100));
        assertTrue(out.isEmpty());
        assertFalse(decoder.escapePending());
        assertFalse(decoder.inPaste());
    }
}
