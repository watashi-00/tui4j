package dev.watashi.tui4j.scaffold;

import dev.watashi.tui4j.App;
import dev.watashi.tui4j.Program;
import dev.watashi.tui4j.Step;
import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.msg.TickMsg;
import dev.watashi.tui4j.msg.WindowSizeMsg;
import dev.watashi.tui4j.style.Border;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.theme.Theme;
import dev.watashi.tui4j.view.View;
import dev.watashi.tui4j.widget.Help;
import dev.watashi.tui4j.widget.KeyMap;
import dev.watashi.tui4j.widget.Modal;
import dev.watashi.tui4j.widget.ProgressBar;
import dev.watashi.tui4j.widget.Spinner;
import dev.watashi.tui4j.widget.Tabs;
import dev.watashi.tui4j.widget.TextInput;
import dev.watashi.tui4j.widget.Viewport;
import dev.watashi.tui4j.widget.List;
import dev.watashi.tui4j.widget.Table;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * A full-featured tui4j scaffold: tabs, lists, tables, progress bars,
 * a log viewport, and a dedicated key-configuration panel. All widget
 * key bindings are customizable through {@link KeyConfig}.
 */
public final class Main implements App<Main.Model> {

    private static final String TICK_TAG = "scaffold-tick";
    private static final Duration TICK_INTERVAL = Duration.ofMillis(120);

    // ── Model ─────────────────────────────────────────────────────────────────

    /**
     * Application model. Every field is immutable; {@code update()} returns
     * a new model.
     *
     * @param tabs       tab navigation state
     * @param keys       all customizable key bindings
     * @param list       services list on tab 1
     * @param log        log viewport on tab 2
     * @param modal      whether the key-config modal overlay is shown
     * @param frame      animation frame counter
     * @param editTarget {@code "widget:action"} being edited, or {@code null}
     * @param editInput  text input while editing a binding
     */
    public record Model(
            Tabs.State tabs,
            KeyConfig keys,
            List.State<Service> list,
            Viewport.State log,
            boolean modal,
            int frame,
            String editTarget,
            TextInput.State editInput) {
    }

    /** A managed service with a name and status string. */
    public record Service(String name, String status) {
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    public Step<Model> init() {
        return Step.with(initialModel(), nextTick());
    }

    @Override
    public Step<Model> update(final Model model, final Msg msg) {
        if (msg instanceof WindowSizeMsg) {
            return Step.of(model);
        }

        if (msg instanceof KeyMsg k && k.is("q", "ctrl+c")) {
            return Step.with(model, Cmd.quit());
        }

        if (msg instanceof KeyMsg k && k.is("m")) {
            return Step.of(toggleModal(model));
        }

        // Tab / Esc sempre navigam tabs — vêm antes do modal check
        if (msg instanceof KeyMsg k && (k.is("tab") || k.is("esc"))) {
            final var nextTabs = Tabs.update(model.tabs(), k, model.keys().tabsKeys());
            if (nextTabs != model.tabs()) {
                return Step.of(withTabs(model, nextTabs));
            }
        }

        if (model.modal()) {
            return handleKeyConfigUpdate(model, msg);
        }

        if (msg instanceof KeyMsg k && k.key().length() == 1) {
            final char c = k.key().charAt(0);
            if (c >= '1' && c <= '4') {
                final int idx = c - '1';
                final var nextTabs = model.tabs().withActive(idx);
                return Step.of(withTabs(model, nextTabs));
            }
        }

        if (msg instanceof KeyMsg) {
            final var nextTabs = Tabs.update(model.tabs(), msg, model.keys().tabsKeys());
            if (nextTabs != model.tabs()) {
                return Step.of(withTabs(model, nextTabs));
            }
        }

        if (model.tabs().activeIndex() == 1) {
            final var result = List.update(model.list(), msg, model.keys().listKeys());
            if (!result.state().equals(model.list())) {
                return Step.of(withList(model, result.state()));
            }
        }

        if (model.tabs().activeIndex() == 2) {
            final var nextLog = Viewport.update(model.log(), msg, model.keys().viewportKeys());
            if (nextLog != model.log()) {
                return Step.of(withLog(model, nextLog));
            }
        }

        return Step.of(model);
    }

    // ── View ──────────────────────────────────────────────────────────────────

    @Override
    public View view(final Model model) {
        final Theme theme = Theme.dark();

        final View tabContent = switch (model.tabs().activeIndex()) {
            case 0 -> overviewView(model, theme);
            case 1 -> servicesView(model, theme);
            case 2 -> logsView(model, theme);
            case 3 -> keysView(model, theme);
            default -> View.EMPTY;
        };

        final View header = View.row(
                View.text(" tui4j / scaffold ").style(Style.of().bold().fg(theme.brand())),
                View.text("  frame " + model.frame() + " ").style(Style.of().faint()));

        final View panel = View.column(
                header,
                View.text(""),
                Tabs.view(model.tabs()),
                View.text(""),
                tabContent.style(Style.of().width(70)));

        final Help.State help;
        if (model.modal()) {
            help = Help.State.of(
                    new Help.Binding("enter", "rebind selected"),
                    new Help.Binding("r", "reset defaults"),
                    new Help.Binding("esc", "cancel"),
                    new Help.Binding("m", "close"));
        } else {
            help = Help.State.of(
                    new Help.Binding("1-4", "jump tab"),
                    new Help.Binding("h/l", "prev/next tab"),
                    new Help.Binding("m", "key config"),
                    new Help.Binding("q", "quit"));
        }

        final View body = View.column(
                panel,
                View.text(""),
                Help.view(help));

        final View framed = body.style(Style.of()
                .border(Border.ROUNDED, theme.border())
                .padding(1, 2));

        if (model.modal()) {
            final View modalBg = keyConfigModalView(model, theme);
            return Modal.view(Modal.State.of(" Key Configuration ", modalBg, 50), framed);
        }
        return framed;
    }

    private View overviewView(final Model model, final Theme theme) {
        final View cpuBar = ProgressBar.view(
                ProgressBar.State.of(0.55 + 0.1 * Math.sin(model.frame() * 0.3))
                        .withWidth(28).withColors(theme.brand(), theme.accent()));
        final View memBar = ProgressBar.view(
                ProgressBar.State.of(0.62 + 0.08 * Math.sin(model.frame() * 0.2))
                        .withWidth(28).withColors(theme.brand(), theme.accent()));
        final View diskBar = ProgressBar.view(
                ProgressBar.State.of(0.38 + 0.05 * Math.sin(model.frame() * 0.15))
                        .withWidth(28).withColors(theme.brand(), theme.accent()));

        return View.column(
                View.text(" System Overview ").style(Style.of().bold().fg(theme.brand())),
                View.text(""),
                View.row(View.text(" CPU  "), cpuBar),
                View.row(View.text(" Mem  "), memBar),
                View.row(View.text(" Disk "), diskBar),
                View.text(""),
                View.text("  live \u2022 frame " + model.frame() + " \u2022 synthetic data")
                        .style(Style.of().faint()));
    }

    private View servicesView(final Model model, final Theme theme) {
        final java.util.List<Table.Column> columns = java.util.List.of(
                Table.Column.of("Service", 24),
                Table.Column.of("Status", 12));

        final java.util.List<java.util.List<String>> rows = new java.util.ArrayList<>();
        for (final Service svc : model.list().visible()) {
            rows.add(java.util.List.of(svc.name(), svc.status()));
        }

        final Table.State table = new Table.State(columns, rows, true, Style.of().bold());

        return View.column(
                View.text(" Services ").style(Style.of().bold().fg(theme.brand())),
                View.text(""),
                Table.view(table),
                View.text(""),
                View.text("  showing " + model.list().visible().size()
                        + " of " + model.list().items().size() + " services")
                        .style(Style.of().faint()));
    }

    private View logsView(final Model model, final Theme theme) {
        return View.column(
                View.text(" Application Log ").style(Style.of().bold().fg(theme.brand())),
                View.text(""),
                Viewport.view(model.log().withScrollbar(true)));
    }

    private View keysView(final Model model, final Theme theme) {
        final java.util.List<Table.Column> columns = java.util.List.of(
                Table.Column.of("Widget", 13),
                Table.Column.of("Action", 14),
                Table.Column.of("Keys", 30));

        final java.util.List<java.util.List<String>> rows = new java.util.ArrayList<>();
        for (final Map.Entry<String, Map<String, String>> widget : model.keys().allBindings().entrySet()) {
            for (final Map.Entry<String, String> action : widget.getValue().entrySet()) {
                rows.add(java.util.List.of(widget.getKey(), action.getKey(), action.getValue()));
            }
        }

        final Table.State table = new Table.State(columns, rows, true, Style.of().bold().fg(theme.brand()));

        final View hint = View.text("  [m] open key config  [r] reset defaults").style(Style.of().faint());

        return View.column(
                View.text(" Key Bindings ").style(Style.of().bold().fg(theme.brand())),
                View.text(""),
                Table.view(table),
                View.text(""),
                hint);
    }

    private View keyConfigModalView(final Model model, final Theme theme) {
        if (model.editTarget() != null) {
            return View.column(
                    View.text(" Rebinding: " + model.editTarget()).style(Style.of().bold()),
                    View.text(""),
                    View.text(" Press the key you want to assign to this action."),
                    View.text(" Press Esc to cancel."));
        }
        return View.column(
                View.text(" Key Configuration ").style(Style.of().bold()),
                View.text(""),
                View.text(" Widgets: list, viewport, tabs"),
                View.text(" Actions: up, down, page-up, page-down, home, end, prev, next"),
                View.text(""),
                View.text(" Controls:"),
                View.text("   [enter]  select a binding to rebind"),
                View.text("   [r]       reset all to defaults"),
                View.text("   [m]/[esc] close this modal"));
    }

    // ── Key configuration ─────────────────────────────────────────────────────

    private Step<Model> handleKeyConfigUpdate(final Model model, final Msg msg) {
        if (!(msg instanceof KeyMsg key)) {
            return Step.of(model);
        }

        if (key.is("r")) {
            return Step.of(withKeys(model, KeyConfig.defaults()));
        }

        if (key.is("esc", "ctrl+c")) {
            if (model.editTarget() != null) {
                return Step.of(withEditTarget(model, null));
            }
            return Step.of(toggleModal(model));
        }

        if (key.is("enter") && model.editTarget() == null) {
            return Step.of(withEditTarget(model, "list:up"));
        }

        if (model.editTarget() != null && !key.key().isEmpty()) {
            final var nextKeys = model.keys().rebind(model.editTarget(), key.key());
            return Step.of(withKeys(model, nextKeys));
        }

        return Step.of(model);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Model toggleModal(final Model model) {
        return new Model(model.tabs(), model.keys(), model.list(), model.log(),
                !model.modal(), model.frame(), null,
                TextInput.State.of("", 40));
    }

    private Model withTabs(final Model model, final Tabs.State tabs) {
        return new Model(tabs, model.keys(), model.list(), model.log(),
                model.modal(), model.frame(), model.editTarget(), model.editInput());
    }

    private Model withList(final Model model, final List.State<Service> list) {
        return new Model(model.tabs(), model.keys(), list, model.log(),
                model.modal(), model.frame(), model.editTarget(), model.editInput());
    }

    private Model withLog(final Model model, final Viewport.State log) {
        return new Model(model.tabs(), model.keys(), model.list(), log,
                model.modal(), model.frame(), model.editTarget(), model.editInput());
    }

    private Model withKeys(final Model model, final KeyConfig keys) {
        return new Model(model.tabs(), keys, model.list(), model.log(),
                model.modal(), model.frame(), null, model.editInput());
    }

    private Model withEditTarget(final Model model, final String target) {
        return new Model(model.tabs(), model.keys(), model.list(), model.log(),
                model.modal(), model.frame(), target,
                TextInput.State.of(target == null ? "" : "press a key...", 40));
    }

    private Cmd nextTick() {
        return Cmd.tick(TICK_INTERVAL, TICK_TAG);
    }

    private Model initialModel() {
        final java.util.List<Service> services = java.util.List.of(
                new Service("api-gateway", "running"),
                new Service("auth-service", "running"),
                new Service("user-db", "running"),
                new Service("cache-redis", "degraded"),
                new Service("queue-worker", "stopped"),
                new Service("storage-s3", "running"),
                new Service("search-idx", "running"),
                new Service("notify-svc", "running"));

        final List.State<Service> list = List.State.of(services).withHeight(8).withWidth(38);

        final java.util.List<String> logLines = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            logLines.add(String.format("[%02d:%02d:%02d] INFO  request #%04d processed OK",
                    10 + i / 60, i % 60, (i * 7) % 60, 1000 + i));
        }
        final Viewport.State log = Viewport.State.of(logLines)
                .withWidth(68).withHeight(10).withScrollbar(true);

        final Tabs.State tabs = Tabs.State.of("Overview", "Services", "Logs", "Keys");

        return new Model(tabs, KeyConfig.defaults(), list, log,
                false, 0, null, TextInput.State.of("", 40));
    }

    // ── Entry point ───────────────────────────────────────────────────────────

    public static void main(final String[] args) {
        Program.<Model>builder(new Main())
                .title("tui4j scaffold")
                .build()
                .run();
    }
}