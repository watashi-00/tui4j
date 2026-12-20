package dev.watashi.tui4j.widget;

import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.PasteMsg;
import dev.watashi.tui4j.msg.TickMsg;
import dev.watashi.tui4j.style.Color;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.style.Width;
import dev.watashi.tui4j.theme.Theme;
import dev.watashi.tui4j.view.View;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WidgetsTest {

    private static KeyMsg key(final String name) {
        return KeyMsg.of(name);
    }

    private static KeyMsg rune(final String text) {
        return KeyMsg.rune(text);
    }

    // ------------------------------------------------------------------
    // Theme, KeyMap
    // ------------------------------------------------------------------

    @Test
    void themeProvidesDarkAndLightPalettes() {
        final Theme dark = Theme.dark();
        assertEquals(Color.hex("#5eead4"), dark.brand());
        assertEquals(Color.hex("#818cf8"), dark.accent());
        assertSame(Theme.dark(), Theme.dark());
        assertNotEquals(Theme.dark().text(), Theme.light().text());
        assertEquals(11, Theme.class.getRecordComponents().length);
    }

    @Test
    void keyMapBindsAndMatchesAliases() {
        final KeyMap map = KeyMap.empty().bind("up", "up", "k").bind("down", "down", "j").bind("up", "up");
        assertTrue(map.matches("up", "k"));
        assertTrue(map.matches("up", key("up")));
        assertFalse(map.matches("up", "j"));
        assertFalse(map.matches("missing", "up"));
        assertEquals(java.util.List.of("up", "k"), map.keys("up"));
        assertEquals(java.util.List.of(), map.keys("missing"));
        assertFalse(KeyMap.empty().matches("up", "up"));
    }

    // ------------------------------------------------------------------
    // Spinner
    // ------------------------------------------------------------------

    @Test
    void spinnerAdvancesOnMatchingTickAndReschedules() {
        final Spinner.State state = Spinner.State.of(Spinner.LINE, Duration.ofMillis(50)).withTag("spin");
        assertEquals("|", state.frame());
        assertEquals(0, state.index());
        assertEquals("|", Spinner.view(state).plain());

        final Spinner.Update wrongTag = Spinner.update(state, new TickMsg("other"));
        assertSame(state, wrongTag.state());
        assertEquals(Cmd.none(), wrongTag.cmd());

        final Spinner.Update advanced = Spinner.update(state, new TickMsg("spin"));
        assertEquals("/", advanced.state().frame());
        assertEquals(1, advanced.state().index());
        assertNotEquals(Cmd.none(), advanced.cmd());

        final Spinner.Update ignored = Spinner.update(state, key("x"));
        assertSame(state, ignored.state());
        assertEquals(Cmd.none(), ignored.cmd());
    }

    @Test
    void spinnerWrapsFramesAndPreservesConfiguration() {
        Spinner.State state = Spinner.State.of(Spinner.LINE);
        for (int i = 0; i < 4; i++) {
            state = state.advance();
        }
        assertEquals(0, state.index());
        assertEquals(Spinner.DEFAULT_INTERVAL, state.interval());
        assertEquals(Spinner.DEFAULT_TAG, state.tag());
        final Spinner.State styled = state.withStyle(Style.of().bold().fg(Color.ansi(2)));
        assertTrue(Spinner.view(styled).cellAt(0, 0).style().isBold());
        assertEquals(10, Spinner.DOTS.size());
        assertEquals(6, Spinner.PULSE.size());
        assertEquals(4, Spinner.MOON.size());
    }

    // ------------------------------------------------------------------
    // ProgressBar
    // ------------------------------------------------------------------

    @Test
    void progressBarRendersFilledAndEmptyCellsWithLabel() {
        final ProgressBar.State state = ProgressBar.State.of(0.5).withWidth(10);
        final View view = ProgressBar.view(state);
        assertEquals(15, view.width());
        assertEquals("\u2588\u2588\u2588\u2588\u2588\u2591\u2591\u2591\u2591\u2591  50%", view.plain());
        assertEquals(ProgressBar.DEFAULT_START, view.cellAt(0, 0).style().fg());
        assertEquals(ProgressBar.TRACK, view.cellAt(9, 0).style().fg());
    }

    @Test
    void progressBarClampsPercentAndSupportsCustomization() {
        assertEquals(0.0, ProgressBar.State.of(-2.0).percent());
        assertEquals(1.0, ProgressBar.State.of(5.0).percent());
        assertEquals(0.0, ProgressBar.State.of(Double.NaN).percent());
        final ProgressBar.State hidden = ProgressBar.State.of(0.2).withWidth(10).withShowPercent(false);
        assertEquals(10, ProgressBar.view(hidden).width());
        assertEquals("\u2588\u2588\u2591\u2591\u2591\u2591\u2591\u2591\u2591\u2591", ProgressBar.view(hidden).plain());
        final ProgressBar.State colored = ProgressBar.State.of(1.0)
                .withColors(Color.rgb(255, 0, 0), Color.rgb(0, 0, 255))
                .withWidth(9);
        final View view = ProgressBar.view(colored);
        assertEquals(Color.rgb(255, 0, 0), view.cellAt(0, 0).style().fg());
        assertEquals(Color.rgb(128, 0, 128), view.cellAt(4, 0).style().fg());
        assertEquals(Color.rgb(0, 0, 255), view.cellAt(8, 0).style().fg());
    }

    // ------------------------------------------------------------------
    // Help
    // ------------------------------------------------------------------

    @Test
    void helpCompactAndFullForms() {
        final Help.Binding up = new Help.Binding("\u2191/k", "up");
        final Help.Binding quit = new Help.Binding("q", "quit");
        final Help.State state = Help.State.of(up, quit);
        final View compact = Help.view(state);
        assertEquals("\u2191/k up \u00b7 q quit", compact.plain());
        assertTrue(compact.cellAt(0, 0).style().isFaint());

        final View full = Help.full(state);
        assertEquals("\u2191/k  up\nq    quit", full.plain());
        assertTrue(full.cellAt(0, 0).style().isBold());
        assertFalse(full.cellAt(5, 0).style().isBold());
        assertFalse(full.cellAt(5, 1).style().isBold());

        final Help.State narrow = state.withWidth(7);
        assertEquals("\u2191/k up\u2026", Help.view(narrow).plain());
        assertEquals("\u2191/k  up\nq    q\u2026", Help.full(narrow).plain());
        assertSame(View.EMPTY, Help.full(Help.State.of()));
        assertEquals("", Help.view(Help.State.of()).plain());
    }

    // ------------------------------------------------------------------
    // TextInput
    // ------------------------------------------------------------------

    @Test
    void textInputTypesAndEditsAtCursor() {
        TextInput.State state = TextInput.State.of("type here", 10);
        assertEquals("", state.value());
        assertEquals(0, state.cursor());
        assertTrue(state.focused());
        final View placeholder = TextInput.view(state);
        assertEquals(10, placeholder.width());
        assertEquals("type here", placeholder.plain());
        assertTrue(placeholder.cellAt(0, 0).style().isFaint());
        assertTrue(placeholder.cellAt(0, 0).style().isReverse());

        state = TextInput.update(state, rune("a"));
        state = TextInput.update(state, rune("b"));
        state = TextInput.update(state, rune("c"));
        assertEquals("abc", state.value());
        assertEquals(3, state.cursor());
        final View typed = TextInput.view(state);
        assertEquals('a', typed.cellAt(0, 0).codePoint());
        assertFalse(typed.cellAt(0, 0).style().isReverse());
        assertTrue(typed.cellAt(3, 0).style().isReverse());

        state = TextInput.update(state, key("left"));
        assertEquals(2, state.cursor());
        assertTrue(TextInput.view(state).cellAt(2, 0).style().isReverse());
        state = TextInput.update(state, key("backspace"));
        assertEquals("ac", state.value());
        assertEquals(1, state.cursor());
        state = TextInput.update(state, key("delete"));
        assertEquals("a", state.value());
        assertEquals(1, state.cursor());
        state = TextInput.update(state, key("home"));
        assertEquals(0, state.cursor());
        state = TextInput.update(state, key("end"));
        assertEquals(1, state.cursor());
        state = TextInput.update(state, key("backspace"));
        assertEquals("", state.value());
        state = TextInput.update(state, key("delete"));
        assertEquals("", state.value());
    }

    @Test
    void textInputHandlesCtrlShortcutsAndPaste() {
        TextInput.State state = TextInput.State.of("", 20).withValue("hello world");
        state = TextInput.update(state, key("ctrl+w"));
        assertEquals("hello ", state.value());
        assertEquals(6, state.cursor());
        state = TextInput.update(state, key("ctrl+w"));
        assertEquals("", state.value());
        assertEquals(0, state.cursor());

        state = TextInput.update(state, rune("a"));
        state = TextInput.update(state, rune("b"));
        state = TextInput.update(state, rune("c"));
        state = TextInput.update(state, key("ctrl+u"));
        assertEquals("", state.value());
        assertEquals(0, state.cursor());

        state = TextInput.update(state, rune("x"));
        state = TextInput.update(state, rune("y"));
        state = TextInput.update(state, key("ctrl+a"));
        assertEquals(0, state.cursor());
        state = TextInput.update(state, key("ctrl+e"));
        assertEquals(2, state.cursor());

        state = TextInput.update(state.withValue(""), new PasteMsg("hi\nthere"));
        assertEquals("hithere", state.value());
        assertEquals(7, state.cursor());

        final TextInput.State unfocused = state.withFocused(false);
        assertSame(unfocused, TextInput.update(unfocused, rune("z")));
        assertSame(unfocused, TextInput.update(unfocused, key("left")));
        assertFalse(TextInput.view(unfocused).cellAt(0, 0).style().isReverse());
    }

    @Test
    void textInputMasksValuesAndScrollsHorizontally() {
        TextInput.State masked = TextInput.State.of("", 8).withValue("secret").withMask("*").withFocused(false);
        assertEquals("******", masked.displayText());
        assertEquals("******", TextInput.view(masked).plain().stripTrailing());
        masked = masked.withCursor(2);
        assertTrue(TextInput.view(masked.withFocused(true)).cellAt(2, 0).style().isReverse());

        TextInput.State state = TextInput.State.of("", 5).withValue("abcdefgh");
        assertEquals(4, state.scroll());
        final View scrolled = TextInput.view(state);
        assertEquals('e', scrolled.cellAt(0, 0).codePoint());
        assertEquals('f', scrolled.cellAt(1, 0).codePoint());
        assertEquals('g', scrolled.cellAt(2, 0).codePoint());
        assertEquals('h', scrolled.cellAt(3, 0).codePoint());
        assertEquals(' ', scrolled.cellAt(4, 0).codePoint());
        assertTrue(scrolled.cellAt(4, 0).style().isReverse());
        state = TextInput.update(state, key("left"));
        assertEquals(4, state.scroll());
        assertTrue(TextInput.view(state).cellAt(3, 0).style().isReverse());
        state = state.withCursor(0);
        assertEquals(0, state.scroll());
        final TextInput.State right = TextInput.update(state, key("right"));
        assertEquals(1, right.cursor());
    }

    @Test
    void textInputHandlesWideCharacters() {
        final TextInput.State state = TextInput.State.of("", 6).withValue("\u4e2da");
        final View view = TextInput.view(state);
        assertEquals(6, view.width());
        assertEquals('\u4e2d', view.cellAt(0, 0).codePoint());
        assertTrue(view.cellAt(1, 0).continuation());
        assertEquals('a', view.cellAt(2, 0).codePoint());
        assertEquals(' ', view.cellAt(3, 0).codePoint());
        assertTrue(view.cellAt(3, 0).style().isReverse());
        final TextInput.State moved = TextInput.update(state, key("left"));
        assertEquals(1, moved.cursor());
        assertTrue(TextInput.view(moved).cellAt(2, 0).style().isReverse());
    }

    // ------------------------------------------------------------------
    // List
    // ------------------------------------------------------------------

    @Test
    void listNavigatesSelectsAndFilters() {
        List.State<String> state = List.State.of("apple", "banana", "cherry");
        assertEquals(java.util.List.of("apple", "banana", "cherry"), state.visible());
        assertEquals("apple", state.selected());
        assertEquals(0, state.cursor());

        state = List.update(state, key("down")).state();
        assertEquals(1, state.cursor());
        assertEquals("banana", state.selected());
        assertEquals("banana", List.update(state, key("enter")).chosen());
        assertEquals(Optional.of("banana"), List.update(state, key("enter")).selection());
        assertNull(List.update(state, key("x")).chosen());

        state = List.update(state, rune("j")).state();
        assertEquals(2, state.cursor());
        state = List.update(state, key("down")).state();
        assertEquals(2, state.cursor());
        state = List.update(state, key("g")).state();
        assertEquals(0, state.cursor());
        state = List.update(state, key("G")).state();
        assertEquals(2, state.cursor());
        state = List.update(state, key("home")).state();
        assertEquals(0, state.cursor());
        state = List.update(state, key("end")).state();
        assertEquals(2, state.cursor());

        final List.State<String> filtered = state.withFilter("AN");
        assertEquals(java.util.List.of("banana"), filtered.visible());
        assertEquals("banana", filtered.selected());
        assertEquals(0, filtered.cursor());

        final List.State<String> empty = filtered.withFilter("zzz");
        assertEquals(java.util.List.of(), empty.visible());
        assertNull(empty.selected());
        assertEquals(empty, List.update(empty, key("down")).state());
        assertNull(List.update(empty, key("enter")).chosen());
    }

    @Test
    void listScrollsWindowToKeepCursorVisible() {
        List.State<String> state = List.State.of("A", "B", "C", "D", "E").withHeight(2);
        state = List.update(state, key("down")).state();
        assertEquals(1, state.cursor());
        assertEquals(0, state.offset());
        state = List.update(state, key("down")).state();
        assertEquals(2, state.cursor());
        assertEquals(1, state.offset());
        state = List.update(state, key("pgdown")).state();
        assertEquals(4, state.cursor());
        assertEquals(3, state.offset());
        assertEquals(2, List.update(state.withCursor(0), key("pgdn")).state().cursor(), "pgdn alias");
        assertEquals(2, List.update(state.withCursor(0), key("pagedown")).state().cursor(), "pagedown alias");
        state = List.update(state, key("pgup")).state();
        assertEquals(2, state.cursor());
        assertEquals(1, state.offset());
        assertEquals(0, List.update(state.withCursor(2), key("pageup")).state().cursor(), "pageup alias");
        state = List.update(state, key("g")).state();
        assertEquals(0, state.cursor());
        assertEquals(0, state.offset());

        final View view = List.view(state);
        assertEquals("\u25b8 A\n  B", view.plain());
        assertTrue(view.cellAt(0, 0).style().isReverse());
        assertFalse(view.cellAt(0, 1).style().isReverse());
    }

    @Test
    void listRendersTitleEmptyStateAndTruncates() {
        final List.State<String> state = List.State.of("a", "bb").withTitle("Items").withWidth(10);
        final View view = List.view(state);
        assertEquals("Items\n\u25b8 a\n  bb", view.plain());
        assertTrue(view.cellAt(0, 0).style().isBold());
        assertTrue(view.cellAt(0, 1).style().isReverse());

        final View empty = List.view(List.State.<String>of().withWidth(20));
        assertEquals("  (empty)", empty.plain());
        assertTrue(empty.cellAt(0, 0).style().isFaint());

        final View narrow = List.view(List.State.of("abcdefghij").withWidth(6));
        assertEquals("\u25b8 abc\u2026", narrow.plain());
    }

    // ------------------------------------------------------------------
    // Viewport
    // ------------------------------------------------------------------

    @Test
    void viewportScrollsAndClampsOffset() {
        Viewport.State state = Viewport.State.of("one", "two", "three").withWidth(10).withHeight(2);
        assertEquals(1, state.maxOffset());
        assertTrue(state.atTop());
        assertFalse(state.atBottom());
        assertEquals(0, state.yOffset());

        state = Viewport.update(state, key("down"));
        assertEquals(1, state.yOffset());
        assertTrue(state.atBottom());
        assertEquals(state, Viewport.update(state, key("down")));
        assertEquals(state, Viewport.update(state, key("pgdn")));
        final Viewport.State longContent = Viewport.State.of("0", "1", "2", "3", "4", "5")
                .withWidth(10).withHeight(2);
        assertEquals(2, Viewport.update(longContent, key("pgdown")).yOffset(), "canonical decoder key");
        assertEquals(2, Viewport.update(longContent, key("pgdn")).yOffset(), "pgdn alias");
        assertEquals(2, Viewport.update(longContent, key("pagedown")).yOffset(), "pagedown alias");
        assertEquals(0, Viewport.update(longContent.withOffset(2), key("pgup")).yOffset());
        assertEquals(0, Viewport.update(longContent.withOffset(2), key("pageup")).yOffset(), "pageup alias");
        state = Viewport.update(state, key("up"));
        assertEquals(0, state.yOffset());
        assertEquals(0, Viewport.update(state, key("pgup")).yOffset());
        assertEquals(1, Viewport.update(state, key("end")).yOffset());
        assertEquals(1, Viewport.update(state, key("G")).yOffset());
        assertEquals(0, Viewport.update(state, key("home")).yOffset());
        assertEquals(0, Viewport.update(state, key("g")).yOffset());
        assertEquals(state, Viewport.update(state, rune("x")));
        assertEquals(1, state.withOffset(99).yOffset());
        assertEquals(2, state.withHeight(1).withOffset(99).yOffset());
    }

    @Test
    void viewportRendersWindowTruncationAndScrollbar() {
        Viewport.State state = Viewport.State.of("one", "two", "three").withWidth(3).withHeight(2);
        assertEquals("one\ntwo", Viewport.view(state).plain());
        assertEquals(3, Viewport.view(state).width());
        assertEquals(2, Viewport.view(state).height());
        state = Viewport.update(state, key("end"));
        assertEquals("two\nth\u2026", Viewport.view(state).plain());
        final Viewport.State padded = Viewport.State.of("a").withWidth(5).withHeight(2);
        assertEquals("a\n", Viewport.view(padded).plain());

        final Viewport.State bar = Viewport.State.of("0", "1", "2", "3", "4", "5")
                .withWidth(5).withHeight(4).withScrollbar(true);
        final View barTop = Viewport.view(bar);
        assertEquals(5, barTop.width());
        assertEquals(4, barTop.height());
        assertEquals('\u2588', barTop.cellAt(4, 0).codePoint());
        assertEquals('\u2588', barTop.cellAt(4, 2).codePoint());
        assertEquals('\u2502', barTop.cellAt(4, 3).codePoint());
        final View barBottom = Viewport.view(bar.withOffset(bar.maxOffset()));
        assertEquals('\u2502', barBottom.cellAt(4, 0).codePoint());
        assertEquals('\u2588', barBottom.cellAt(4, 3).codePoint());
        final Viewport.State shortContent = Viewport.State.of("a", "b").withWidth(4).withHeight(4).withScrollbar(true);
        assertEquals(4, Viewport.view(shortContent).height());
        assertEquals('\u2588', Viewport.view(shortContent).cellAt(3, 0).codePoint());
    }

    // ------------------------------------------------------------------
    // Table
    // ------------------------------------------------------------------

    @Test
    void tableRendersHeaderAlignedColumnsAndZebra() {
        final Table.State state = Table.State.of(Table.Column.of("Name"), Table.Column.of("Age", 4))
                .addRows(new String[]{"Alice", "30"}, new String[]{"Bob", "7"});
        final View view = Table.view(state);
        assertEquals(12, view.width());
        assertEquals("Name  \u2502 Age ", view.lines().get(0).text());
        assertEquals("Alice \u2502 30  ", view.lines().get(1).text());
        assertEquals("Bob   \u2502 7   ", view.lines().get(2).text());
        assertEquals("Name  \u2502 Age \nAlice \u2502 30\nBob   \u2502 7", view.plain());
        assertTrue(view.cellAt(0, 0).style().isBold());
        assertFalse(view.cellAt(0, 1).style().isFaint());

        final Table.State zebra = state.withZebra(true).withHeaderStyle(Style.of().underline());
        final View striped = Table.view(zebra);
        assertTrue(striped.cellAt(0, 0).style().isUnderline());
        assertFalse(striped.cellAt(0, 1).style().isFaint());
        assertTrue(striped.cellAt(0, 2).style().isFaint());
    }

    @Test
    void tableTruncatesWideTextAndPadsMissingCells() {
        final Table.State state = Table.State.of(Table.Column.of("X", 3), Table.Column.of("Y", 4))
                .addRows(new String[]{"abcdef"}, new String[]{"\u4e2d\u6587\u5b57", "\u4e2d\u6587"});
        final View view = Table.view(state);
        assertEquals("X   \u2502 Y   ".length(), view.lines().get(0).text().length());
        assertEquals(3 + 3 + 4, view.width());
        assertEquals("X   \u2502 Y   ", view.lines().get(0).text());
        assertEquals("ab\u2026 \u2502     ", view.lines().get(1).text());
        assertEquals("\u4e2d\u2026 \u2502 \u4e2d\u6587", view.lines().get(2).text());

        final Table.State auto = Table.State.of(Table.Column.of("A")).addRows(new String[]{"long-value"});
        assertEquals("A         \nlong-value", Table.view(auto).plain());
        assertSame(View.EMPTY, Table.view(Table.State.of()));
    }

    @Test
    void tableSelectionCellStylesAndMaxRowsWindow() {
        final Style accentBg = Style.of().bg(Color.ansi(4)).bold();
        final Table.State state = Table.State.of(Table.Column.of("Node", 6), Table.Column.of("Status", 6))
                .addRows(new String[]{"a", "ON"}, new String[]{"b", "OFF"},
                        new String[]{"c", "ON"}, new String[]{"d", "OFF"})
                .withCellStyles(java.util.List.of(
                        java.util.List.of(Style.of(), Style.of().fg(Color.ansi(2))),
                        java.util.List.of(Style.of(), Style.of().fg(Color.ansi(1)))))
                .withSelectedIndex(2)
                .withSelectedStyle(accentBg)
                .withMaxRows(2);
        final View view = Table.view(state);
        // Window scrolls so the selected row (c) is visible: header + b + c.
        assertEquals(3, view.height());
        assertEquals("b      \u2502 OFF   ", view.lines().get(1).text());
        assertEquals("c      \u2502 ON    ", view.lines().get(2).text());
        // Selection background spans the whole row, separator included.
        assertEquals(Color.ansi(4), view.cellAt(0, 2).style().bg());
        assertEquals(Color.ansi(4), view.cellAt(7, 2).style().bg());
        assertTrue(view.cellAt(0, 2).style().isBold());
        // Unselected rows keep their per-cell foreground, no background.
        assertEquals(Color.ansi(1), view.cellAt(9, 1).style().fg());
        assertTrue(view.cellAt(9, 1).style().bg() instanceof Color.Default);

        // Selected cell keeps its own foreground over the selection background.
        final View first = Table.view(state.withSelectedIndex(0).withMaxRows(0));
        assertEquals(Color.ansi(2), first.cellAt(9, 1).style().fg());
        assertEquals(Color.ansi(4), first.cellAt(9, 1).style().bg());
        assertEquals(5, first.height());
    }

    @Test
    void progressBarTrackColorAndSolidFill() {
        final Color solid = Color.hex("#22d3ee");
        final View view = ProgressBar.view(ProgressBar.State.of(0.5).withWidth(4)
                .withColors(solid, solid).withTrackColor(Color.ansi(8)).withShowPercent(false));
        assertEquals(solid, view.cellAt(0, 0).style().fg());
        assertEquals(solid, view.cellAt(1, 0).style().fg());
        assertEquals(Color.ansi(8), view.cellAt(2, 0).style().fg());
        assertEquals(Color.ansi(8), view.cellAt(3, 0).style().fg());
    }

    // ------------------------------------------------------------------
    // Modal, Tabs
    // ------------------------------------------------------------------

    @Test
    void modalDrawsBorderedBoxWithTitleAndContent() {
        final View view = Modal.view(Modal.State.of("Title", View.text("Hello"), 20));
        assertEquals(20, view.width());
        assertEquals(7, view.height());
        assertEquals("\u256d" + "\u2500".repeat(18) + "\u256e", view.lines().get(0).text());
        assertEquals("\u2502" + " ".repeat(18) + "\u2502", view.lines().get(1).text());
        assertTrue(view.lines().get(2).text().startsWith("\u2502  Title"));
        assertTrue(view.lines().get(4).text().startsWith("\u2502  Hello"));
        assertEquals("\u2570" + "\u2500".repeat(18) + "\u256f", view.lines().get(6).text());
        assertEquals('\u2570', view.cellAt(0, 6).codePoint());
        assertTrue(view.cellAt(3, 2).style().isBold());
        assertFalse(view.cellAt(3, 4).style().isBold());
    }

    @Test
    void modalAutoWidthAndCenteredOverlay() {
        final View auto = Modal.view(Modal.State.of("", View.text("Hi"), 0));
        assertEquals(8, auto.width());
        assertEquals(5, auto.height());
        assertEquals("\u256d" + "\u2500".repeat(6) + "\u256e", auto.lines().get(0).text());
        assertEquals("\u2502  Hi  \u2502", auto.lines().get(2).text());

        final Color blue = Color.ansi(4);
        final View background = View.canvas(30, 12, c -> c.fill(0, 0, 30, 12, '.', Style.of().fg(blue)));
        final View overlay = Modal.view(Modal.State.of("", View.text("Hi"), 0), background);
        assertEquals(30, overlay.width());
        assertEquals(12, overlay.height());
        assertEquals('.', overlay.cellAt(0, 0).codePoint());
        assertEquals('.', overlay.cellAt(10, 3).codePoint());
        assertEquals('\u256d', overlay.cellAt(11, 3).codePoint());
        assertEquals('H', overlay.cellAt(14, 5).codePoint());
        assertEquals('\u256f', overlay.cellAt(18, 7).codePoint());
        assertEquals('.', overlay.cellAt(29, 11).codePoint());
    }

    @Test
    void tabsNavigateAndHighlightActiveTab() {
        Tabs.State state = Tabs.State.of("One", "Two", "Three");
        assertEquals(0, state.activeIndex());
        assertEquals("One", state.activeTitle());
        final View view = Tabs.view(state);
        assertEquals("One  Two  Three", view.plain());
        assertTrue(view.cellAt(0, 0).style().isBold());
        assertTrue(view.cellAt(0, 0).style().isUnderline());
        assertEquals(Theme.dark().brand(), view.cellAt(0, 0).style().fg());
        assertTrue(view.cellAt(5, 0).style().isFaint());

        state = Tabs.update(state, key("right"));
        assertEquals(1, state.activeIndex());
        state = Tabs.update(state, key("l"));
        assertEquals(2, state.activeIndex());
        state = Tabs.update(state, key("right"));
        assertEquals(2, state.activeIndex());
        state = Tabs.update(state, key("left"));
        assertEquals(1, state.activeIndex());
        assertTrue(Tabs.view(state).cellAt(6, 0).style().isBold());
        state = Tabs.update(state, key("h"));
        assertEquals(0, state.activeIndex());
        state = Tabs.update(state, rune("x"));
        assertEquals(0, state.activeIndex());
        assertTrue(Tabs.view(state).cellAt(0, 0).style().isBold());

        assertEquals(2, state.withActive(99).activeIndex());
        assertEquals(0, state.withActive(-5).activeIndex());
        assertSame(View.EMPTY, Tabs.view(Tabs.State.of()));
        assertNull(Tabs.State.of().activeTitle());
    }
}
