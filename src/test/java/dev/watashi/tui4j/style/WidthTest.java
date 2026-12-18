package dev.watashi.tui4j.style;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WidthTest {

    @Test
    void measuresAsciiControlAndCombiningCharacters() {
        assertEquals(3, Width.of("abc"));
        assertEquals(1, Width.of("a\u0301"));
        assertEquals(0, Width.of("\u0301"));
        assertEquals(0, Width.of("\u0000"));
        assertEquals(0, Width.of("\u001b"));
        assertEquals(0, Width.of("\u007f"));
        assertEquals(0, Width.of("\u200d"));
        assertEquals(0, Width.of("\ufe0f"));
        assertEquals(0, Width.of("\u00ad"));
    }

    @Test
    void measuresWideCjkEmojiAndSurrogatePairs() {
        assertEquals(2, Width.of("\u4e2d"));
        assertEquals(2, Width.of("\uff21"));
        assertEquals(2, Width.of("\ud55c"));
        assertEquals(2, Width.of("\ud83d\ude00"));
        assertEquals(4, Width.of("\ud83d\ude00\ud83d\ude00"));
        assertEquals(4, Width.of("a\u4e2db"));
    }

    @Test
    void truncateKeepsShortTextAndAddsEllipsisWhenCut() {
        assertEquals("hello", Width.truncate("hello", 10));
        assertEquals("hello", Width.truncate("hello", 5));
        assertEquals("he\u2026", Width.truncate("hello", 3));
        assertEquals("\u2026", Width.truncate("hello", 1));
        assertEquals("", Width.truncate("hello", 0));
        assertEquals("", Width.truncate("hello", -2));
    }

    @Test
    void truncateRespectsWideCharacters() {
        assertEquals("\u4e2d\u4e2d\u2026", Width.truncate("\u4e2d\u4e2d\u4e2d", 5));
        assertEquals("\u4e2d\u2026", Width.truncate("\u4e2d\u4e2d\u4e2d", 4));
        assertEquals("\u2026", Width.truncate("\u4e2d\u4e2d", 1));
        assertTrue(Width.of(Width.truncate("\u4e2d\u6587\u6d4b\u8bd5", 6)) <= 6);
    }

    @Test
    void wrapIsWordAwareAndHardBreaksLongWords() {
        assertEquals(List.of("the quick", "brown fox"), Width.wrap("the quick brown fox", 10));
        assertEquals(List.of("abcd", "efgh", "ij"), Width.wrap("abcdefghij", 4));
        assertEquals(List.of("one", "two"), Width.wrap("one two", 3));
    }

    @Test
    void wrapPreservesExplicitNewlinesAndEmptyLines() {
        assertEquals(List.of("a", "", "b"), Width.wrap("a\n\nb", 5));
        assertEquals(List.of("a", ""), Width.wrap("a\n", 5));
        assertEquals(List.of("a", "b"), Width.wrap("a\nb", 1));
    }

    @Test
    void wrapRespectsDisplayWidth() {
        assertEquals(List.of("\u4e2d\u4e2d", "\u4e2d\u4e2d", "\u4e2d"), Width.wrap("\u4e2d\u4e2d\u4e2d\u4e2d\u4e2d", 4));
    }
}
