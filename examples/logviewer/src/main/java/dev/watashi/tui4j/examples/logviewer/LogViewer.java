package dev.watashi.tui4j.examples.logviewer;

import dev.watashi.tui4j.App;
import dev.watashi.tui4j.Program;
import dev.watashi.tui4j.Step;
import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.msg.WindowSizeMsg;
import dev.watashi.tui4j.style.Border;
import dev.watashi.tui4j.style.Color;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.view.View;
import dev.watashi.tui4j.widget.Help;
import dev.watashi.tui4j.widget.Modal;
import dev.watashi.tui4j.widget.Tabs;
import dev.watashi.tui4j.widget.TextInput;
import dev.watashi.tui4j.widget.Viewport;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A log viewer with level tabs, live search filtering, a scrollable viewport
 * and a detail modal. The log stream is synthetic and deterministic so the
 * example runs anywhere; filtering and navigation are the real thing.
 */
public final class LogViewer implements App<LogViewer.Model> {

    private static final Color ACCENT = Color.hex("#a855f7");
    private static final Color TEXT = Color.hex("#e6e6e6");
    private static final Color MUTED = Color.hex("#8b8b8b");
    private static final Color BORDER = Color.hex("#3a3a3a");
    private static final String[] LEVELS = {"ALL", "INFO", "WARN", "ERROR", "DEBUG"};

    /**
     * One log entry.
     *
     * @param time    timestamp text
     * @param level   severity level
     * @param source  emitting component
     * @param message message text
     */
    public record Entry(String time, String level, String source, String message) {
        String line() {
            return time + " " + String.format(Locale.ROOT, "%-5s", level) + " "
                    + String.format(Locale.ROOT, "%-14s", source) + " " + message;
        }
    }

    /**
     * Viewer model.
     *
     * @param width     terminal width
     * @param height    terminal height
     * @param entries   all entries
     * @param tabs      level filter tabs
     * @param search    search input state
     * @param searching whether the search input has focus
     * @param viewport  scroll state over the filtered lines
     * @param selected  selected filtered index
     * @param detail    whether the detail modal is open
     */
    public record Model(int width, int height, List<Entry> entries, Tabs.State tabs,
                        TextInput.State search, boolean searching, Viewport.State viewport,
                        int selected, boolean detail) {

        List<Entry> filtered() {
            final String level = LEVELS[tabs.activeIndex()];
            final String query = search.value().toLowerCase(Locale.ROOT);
            return entries.stream()
                    .filter(e -> level.equals("ALL") || e.level().equals(level))
                    .filter(e -> query.isEmpty() || e.line().toLowerCase(Locale.ROOT).contains(query))
                    .toList();
        }
    }

    @Override
    public Step<Model> init() {
        final List<Entry> entries = generate();
        final Model model = new Model(120, 40, entries,
                Tabs.State.of(LEVELS),
                TextInput.State.of("type to filter...", 36),
                false,
                viewport(entries, 116, 28),
                0, false);
        return Step.of(model);
    }

    private static Viewport.State viewport(final List<Entry> entries, final int w, final int h) {
        return new Viewport.State(entries.stream().map(Entry::line).toList(), w, h, 0, true);
    }

    @Override
    public Step<Model> update(final Model model, final Msg msg) {
        if (msg instanceof WindowSizeMsg size) {
            return Step.of(rebuild(model, size.width(), size.height(), model.tabs(),
                    model.search(), model.searching(), model.selected(), model.detail()));
        }
        if (!(msg instanceof KeyMsg key)) {
            return Step.of(model);
        }
        if (model.detail()) {
            if (key.is("esc", "enter", "q")) {
                return Step.of(rebuild(model, model.width(), model.height(), model.tabs(),
                        model.search(), model.searching(), model.selected(), false));
            }
            return Step.of(model);
        }
        if (model.searching()) {
            if (key.is("esc", "enter")) {
                return Step.of(rebuild(model, model.width(), model.height(), model.tabs(),
                        model.search().withFocused(false), false, 0, false));
            }
            final TextInput.State search = TextInput.update(model.search(), msg);
            return Step.of(rebuild(model, model.width(), model.height(), model.tabs(),
                    search, true, 0, false));
        }
        if (key.is("q", "ctrl+c")) {
            return Step.with(model, Cmd.quit());
        }
        if (key.is("/")) {
            return Step.of(rebuild(model, model.width(), model.height(), model.tabs(),
                    model.search().withFocused(true), true, model.selected(), false));
        }
        if (key.is("tab", "right", "l")) {
            final int next = (model.tabs().activeIndex() + 1) % LEVELS.length;
            return Step.of(rebuild(model, model.width(), model.height(),
                    model.tabs().withActive(next), model.search(), false, 0, false));
        }
        if (key.is("shift+tab", "left", "h")) {
            final int next = (model.tabs().activeIndex() - 1 + LEVELS.length) % LEVELS.length;
            return Step.of(rebuild(model, model.width(), model.height(),
                    model.tabs().withActive(next), model.search(), false, 0, false));
        }
        final int count = model.filtered().size();
        if (key.is("down", "j") && count > 0) {
            return Step.of(rebuild(model, model.width(), model.height(), model.tabs(),
                    model.search(), false, Math.min(count - 1, model.selected() + 1), false));
        }
        if (key.is("up", "k") && count > 0) {
            return Step.of(rebuild(model, model.width(), model.height(), model.tabs(),
                    model.search(), false, Math.max(0, model.selected() - 1), false));
        }
        if (key.is("enter") && count > 0) {
            return Step.of(rebuild(model, model.width(), model.height(), model.tabs(),
                    model.search(), false, model.selected(), true));
        }
        return Step.of(model);
    }

    private static Model rebuild(final Model m, final int w, final int h, final Tabs.State tabs,
                                 final TextInput.State search, final boolean searching,
                                 final int selected, final boolean detail) {
        final Model next = new Model(w, h, m.entries(), tabs, search, searching,
                m.viewport(), selected, detail);
        final List<Entry> filtered = next.filtered();
        final int sel = filtered.isEmpty() ? 0 : Math.min(selected, filtered.size() - 1);
        final int viewH = Math.max(5, h - 12);
        final int offset = Math.max(0, Math.min(sel - viewH / 2,
                Math.max(0, filtered.size() - viewH)));
        return new Model(w, h, m.entries(), tabs, search, searching,
                new Viewport.State(filtered.stream().map(Entry::line).toList(),
                        Math.max(40, w - 4), viewH, offset, true),
                sel, detail);
    }

    @Override
    public View view(final Model model) {
        final List<Entry> filtered = model.filtered();
        final View header = View.row(
                View.text(" logviewer ").style(Style.of().bold().fg(ACCENT)),
                View.text(" " + filtered.size() + " of " + model.entries().size() + " entries")
                        .style(Style.of().fg(MUTED)));
        final View searchRow = View.row(
                View.text("search ").style(Style.of().fg(model.searching() ? ACCENT : MUTED)),
                TextInput.view(model.search()),
                View.text(model.searching() ? "  esc/enter to stop" : "  press / to search")
                        .style(Style.of().fg(MUTED)));
        final List<View> lines = new ArrayList<>();
        final int viewH = Math.max(5, model.height() - 12);
        final int start = model.viewport().yOffset();
        for (int i = start; i < Math.min(filtered.size(), start + viewH); i++) {
            final Entry e = filtered.get(i);
            final boolean selected = i == model.selected();
            final Style base = selected
                    ? Style.of().bg(ACCENT).fg(Color.hex("#ffffff"))
                    : Style.of().fg(TEXT);
            lines.add(View.row(
                    View.text(e.time() + " ").style(selected ? base : Style.of().fg(MUTED)),
                    View.text(String.format(Locale.ROOT, "%-5s ", e.level()))
                            .style(selected ? base : Style.of().bold().fg(levelColor(e.level()))),
                    View.text(String.format(Locale.ROOT, "%-14s ", e.source()))
                            .style(selected ? base : Style.of().fg(MUTED)),
                    View.text(e.message()).style(base)));
        }
        if (lines.isEmpty()) {
            lines.add(View.text("no entries match the current filter")
                    .style(Style.of().fg(MUTED)));
        }
        final View body = View.column(lines.toArray(new View[0]))
                .style(Style.of().border(Border.NORMAL, model.searching() ? BORDER : ACCENT)
                        .borderTitle("Logs").padding(0, 1)
                        .width(Math.max(40, model.width() - 4)));
        final View main = View.column(header, View.text(""), Tabs.view(model.tabs()),
                View.text(""), searchRow, body,
                Help.view(Help.State.of(
                        new Help.Binding("tab", "level"),
                        new Help.Binding("/", "search"),
                        new Help.Binding("up/down", "select"),
                        new Help.Binding("enter", "detail"),
                        new Help.Binding("q", "quit"))));
        if (model.detail() && !filtered.isEmpty()) {
            final Entry e = filtered.get(model.selected());
            return Modal.view(Modal.State.of("Log entry", View.column(
                    View.text(e.time() + "  " + e.level() + "  " + e.source())
                            .style(Style.of().bold().fg(levelColor(e.level()))),
                    View.text(""),
                    View.text(e.message()).style(Style.of().fg(TEXT)),
                    View.text(""),
                    View.text("esc to close").style(Style.of().fg(MUTED))), 64), main);
        }
        return main;
    }

    private static Color levelColor(final String level) {
        return switch (level) {
            case "ERROR" -> Color.hex("#f85149");
            case "WARN" -> Color.hex("#d29922");
            case "DEBUG" -> Color.hex("#8b8b8b");
            default -> Color.hex("#3fb950");
        };
    }

    private static List<Entry> generate() {
        final String[] sources = {"gateway", "auth", "billing", "workers", "search", "cache"};
        final String[] messages = {
                "accepted connection from 10.0.0.%d",
                "request completed in %d ms",
                "cache hit ratio %d%%",
                "retry scheduled for job #%d",
                "indexed %d documents",
                "health check ok in %d ms",
                "connection refused by upstream :%d",
                "slow query took %d ms"};
        final String[] levels = {"INFO", "INFO", "DEBUG", "WARN", "INFO", "INFO", "ERROR", "WARN"};
        final List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            final int kind = i % messages.length;
            entries.add(new Entry(
                    String.format(Locale.ROOT, "14:%02d:%02d", i / 60, i % 60),
                    levels[kind],
                    sources[i % sources.length],
                    String.format(Locale.ROOT, messages[kind], kind == 2 ? 70 + (i * 7) % 30 : 10 + (i * 37) % 900)));
        }
        return List.copyOf(entries);
    }

    public static void main(final String[] args) {
        Program.<Model>builder(new LogViewer()).title("logviewer").build().run();
    }
}
