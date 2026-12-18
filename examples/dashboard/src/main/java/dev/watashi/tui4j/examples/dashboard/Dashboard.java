package dev.watashi.tui4j.examples.dashboard;

import dev.watashi.tui4j.App;
import dev.watashi.tui4j.Program;
import dev.watashi.tui4j.Step;
import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.msg.TickMsg;
import dev.watashi.tui4j.style.Border;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.theme.Theme;
import dev.watashi.tui4j.view.View;
import dev.watashi.tui4j.widget.Help;
import dev.watashi.tui4j.widget.Modal;
import dev.watashi.tui4j.widget.ProgressBar;
import dev.watashi.tui4j.widget.Spinner;
import dev.watashi.tui4j.widget.Table;
import dev.watashi.tui4j.widget.Tabs;
import dev.watashi.tui4j.widget.Viewport;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A live dashboard composing tabs, a table, progress bars, a spinner, a
 * scrollable viewport, help and a modal overlay. All metrics are synthetic and
 * animated from a single tick command.
 */
public final class Dashboard implements App<Dashboard.Model> {

    private static final String TICK_TAG = "dashboard";
    private static final Duration FRAME = Duration.ofMillis(120);
    private static final int CONTENT_WIDTH = 62;
    private static final int LOG_HEIGHT = 10;

    /**
     * Dashboard model.
     *
     * @param tabs    tab bar state
     * @param spinner live indicator spinner
     * @param frame   tick counter driving the synthetic metrics
     * @param cpu     synthetic CPU load, 0..1
     * @param mem     synthetic memory usage, 0..1
     * @param disk    synthetic disk usage, 0..1
     * @param log     scrollable application log
     * @param modal   whether the about dialog is open
     */
    public record Model(Tabs.State tabs, Spinner.State spinner, int frame, double cpu, double mem, double disk,
                        Viewport.State log, boolean modal) {
    }

    @Override
    public Step<Model> init() {
        final Theme theme = Theme.dark();
        final Model model = new Model(
                Tabs.State.of("Overview", "Services", "Logs", "Help"),
                Spinner.State.of(Spinner.DOTS).withTag(Spinner.DEFAULT_TAG)
                        .withStyle(Style.of().bold().fg(theme.brand())),
                0,
                0.42,
                0.55,
                0.66,
                new Viewport.State(generateLog(), CONTENT_WIDTH, LOG_HEIGHT, 0, true),
                false);
        return Step.with(model, nextTick());
    }

    @Override
    public Step<Model> update(final Model model, final Msg msg) {
        if (msg instanceof TickMsg tick && tick.is(TICK_TAG)) {
            final int frame = model.frame() + 1;
            final Model next = new Model(
                    model.tabs(),
                    model.spinner().advance(),
                    frame,
                    metric(frame, 0.45, 0.30, 0.11),
                    metric(frame, 0.55, 0.22, 0.13),
                    metric(frame, 0.62, 0.10, 0.05),
                    model.log(),
                    model.modal());
            return Step.with(next, nextTick());
        }
        if (!(msg instanceof KeyMsg key)) {
            return Step.of(model);
        }
        if (key.is("q", "ctrl+c")) {
            return Step.with(model, Cmd.quit());
        }
        if (key.is("m")) {
            return Step.of(withModal(model, !model.modal()));
        }
        if (key.is("esc") && model.modal()) {
            return Step.of(withModal(model, false));
        }
        if (model.modal()) {
            return Step.of(model);
        }
        if (key.is("1", "2", "3", "4")) {
            final int index = key.key().charAt(0) - '1';
            return Step.of(withTabs(model, model.tabs().withActive(index)));
        }
        if (key.is("left", "h", "right", "l")) {
            return Step.of(withTabs(model, Tabs.update(model.tabs(), msg)));
        }
        if (model.tabs().activeIndex() == 2) {
            final Viewport.State log = Viewport.update(model.log(), msg);
            if (log != model.log()) {
                return Step.of(new Model(model.tabs(), model.spinner(), model.frame(), model.cpu(), model.mem(),
                        model.disk(), log, false));
            }
        }
        return Step.of(model);
    }

    private static Cmd nextTick() {
        return Cmd.tick(FRAME, TICK_TAG);
    }

    private static double metric(final int frame, final double base, final double amplitude, final double speed) {
        final double value = base + amplitude * Math.sin(frame * speed);
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static Model withModal(final Model model, final boolean modal) {
        return new Model(model.tabs(), model.spinner(), model.frame(), model.cpu(), model.mem(), model.disk(),
                model.log(), modal);
    }

    private static Model withTabs(final Model model, final Tabs.State tabs) {
        return new Model(tabs, model.spinner(), model.frame(), model.cpu(), model.mem(), model.disk(),
                model.log(), model.modal());
    }

    @Override
    public View view(final Model model) {
        final Theme theme = Theme.dark();
        final View content = switch (model.tabs().activeIndex()) {
            case 0 -> overview(model, theme);
            case 1 -> services(theme);
            case 2 -> logs(model);
            default -> help();
        };
        final View header = View.row(
                View.text(" tui4j dashboard ").style(Style.of().bold().fg(theme.brand())),
                View.text(" synthetic live data ").style(Style.of().faint()));
        final View panel = View.column(
                        header,
                        View.text(""),
                        Tabs.view(model.tabs()),
                        View.text(""),
                        content.style(Style.of().width(CONTENT_WIDTH)))
                .style(Style.of().border(Border.ROUNDED, theme.border()).padding(1, 2));
        final View main = View.column(panel, View.text(""), Help.view(helpState()));
        if (model.modal()) {
            return Modal.view(modalState(), main);
        }
        return main;
    }

    private static View overview(final Model model, final Theme theme) {
        final Table.State table = Table.State.of(
                        Table.Column.of("Metric", 12),
                        Table.Column.of("Current", 10),
                        Table.Column.of("Status", 12))
                .addRows(
                        new String[]{"CPU", percent(model.cpu()), load(model.cpu())},
                        new String[]{"Memory", percent(model.mem()), load(model.mem())},
                        new String[]{"Disk", percent(model.disk()), load(model.disk())})
                .withZebra(true)
                .withHeaderStyle(Style.of().bold().fg(theme.muted()));
        final View bars = View.column(
                barRow("CPU", model.cpu(), theme.brand(), theme.accent()),
                barRow("Memory", model.mem(), theme.success(), theme.brand()),
                barRow("Disk", model.disk(), theme.warn(), theme.danger()));
        final View live = View.row(
                View.text("live ").style(Style.of().faint()),
                Spinner.view(model.spinner()),
                View.text(" frame " + model.frame() + " ").style(Style.of().faint()));
        return View.column(Table.view(table), View.text(""), bars, View.text(""), live);
    }

    private static View barRow(final String label, final double value, final dev.watashi.tui4j.style.Color start,
                               final dev.watashi.tui4j.style.Color end) {
        final ProgressBar.State bar = ProgressBar.State.of(value).withWidth(36).withColors(start, end);
        return View.row(
                View.text(label + " ".repeat(Math.max(0, 8 - label.length()))).style(Style.of().bold()),
                View.text(" "),
                ProgressBar.view(bar));
    }

    private static View services(final Theme theme) {
        final Table.State table = Table.State.of(
                        Table.Column.of("Service", 16),
                        Table.Column.of("Region", 10),
                        Table.Column.of("Status", 10),
                        Table.Column.of("Latency", 9))
                .addRows(
                        new String[]{"gateway", "us-east-1", "healthy", "12 ms"},
                        new String[]{"auth", "us-east-1", "healthy", "31 ms"},
                        new String[]{"billing", "eu-west-1", "degraded", "480 ms"},
                        new String[]{"workers", "eu-west-1", "healthy", "8 ms"},
                        new String[]{"search", "ap-south-1", "healthy", "54 ms"},
                        new String[]{"cache", "us-east-1", "healthy", "2 ms"})
                .withZebra(true)
                .withHeaderStyle(Style.of().bold().fg(theme.muted()));
        return View.column(
                View.text("Services").style(Style.of().bold().fg(theme.text())),
                View.text(""),
                Table.view(table));
    }

    private static View logs(final Model model) {
        return View.column(
                View.text("Application log").style(Style.of().bold().fg(Theme.dark().text())),
                View.text(""),
                Viewport.view(model.log()));
    }

    private static View help() {
        final Theme theme = Theme.dark();
        return View.column(
                View.text("Keyboard").style(Style.of().bold().fg(theme.text())),
                View.text(""),
                Help.full(helpState()));
    }

    private static Help.State helpState() {
        return Help.State.of(
                new Help.Binding("\u2190/\u2192", "switch tab"),
                new Help.Binding("1-4", "jump to tab"),
                new Help.Binding("\u2191/\u2193", "scroll log"),
                new Help.Binding("m", "about"),
                new Help.Binding("q", "quit"));
    }

    private static Modal.State modalState() {
        final Style faint = Style.of().faint();
        return Modal.State.of("About tui4j", View.column(
                View.text("A Bubble Tea-style TUI library for Java."),
                View.text(""),
                View.text("Everything is derived from an immutable model.").style(faint),
                View.text("Re-renders only changed rows.").style(faint),
                View.text(""),
                View.text("Press m or Esc to close.").style(faint)), 56);
    }

    private static String percent(final double value) {
        return String.format(Locale.ROOT, "%d%%", Math.round(value * 100.0));
    }

    private static String load(final double value) {
        if (value < 0.60) {
            return "normal";
        }
        return value < 0.85 ? "elevated" : "high";
    }

    private static List<String> generateLog() {
        final String[] levels = {"INFO ", "INFO ", "INFO ", "WARN ", "DEBUG"};
        final List<String> lines = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            final String message = switch (i % 6) {
                case 0 -> "gateway accepted connection from 10.0.0." + (10 + i);
                case 1 -> "cache hit ratio " + (92 + i % 7) + "%";
                case 2 -> "worker " + (i % 4) + " finished job #" + (1200 + i);
                case 3 -> "billing retry scheduled for invoice #" + (400 + i);
                case 4 -> "search indexed " + (35 + i) + " documents";
                default -> "health check ok in " + (3 + i % 9) + " ms";
            };
            lines.add(String.format(Locale.ROOT, "[09:%02d:%02d] %s %s", 14 + i / 60, i % 60,
                    levels[i % levels.length], message));
        }
        return List.copyOf(lines);
    }

    public static void main(final String[] args) {
        Program.<Model>builder(new Dashboard()).title("tui4j dashboard").build().run();
    }
}
