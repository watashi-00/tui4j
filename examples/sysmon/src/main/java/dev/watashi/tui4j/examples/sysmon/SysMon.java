package dev.watashi.tui4j.examples.sysmon;

import com.sun.management.OperatingSystemMXBean;
import dev.watashi.tui4j.App;
import dev.watashi.tui4j.Program;
import dev.watashi.tui4j.Step;
import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.msg.TickMsg;
import dev.watashi.tui4j.msg.WindowSizeMsg;
import dev.watashi.tui4j.style.Border;
import dev.watashi.tui4j.style.Color;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.view.View;
import dev.watashi.tui4j.widget.Help;
import dev.watashi.tui4j.widget.ProgressBar;
import dev.watashi.tui4j.widget.Table;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * A system monitor reading real OS and JVM metrics: CPU, memory and disk
 * bars, a CPU history sparkline drawn on a canvas, and a selectable table of
 * processes ranked by total CPU time.
 */
public final class SysMon implements App<SysMon.Model> {

    private static final String TICK_TAG = "sysmon";
    private static final Duration FRAME = Duration.ofMillis(500);
    private static final int HISTORY = 56;
    private static final Color ACCENT = Color.hex("#a855f7");
    private static final Color TEXT = Color.hex("#e6e6e6");
    private static final Color MUTED = Color.hex("#8b8b8b");
    private static final Color BORDER = Color.hex("#3a3a3a");
    private static final Color GREEN = Color.hex("#3fb950");
    private static final Color YELLOW = Color.hex("#d29922");
    private static final Color RED = Color.hex("#f85149");

    /**
     * Monitor model.
     *
     * @param width    terminal width
     * @param height   terminal height
     * @param cpu      system CPU load, 0..1, negative when unknown
     * @param memUsed  physical memory used, bytes
     * @param memTotal physical memory total, bytes
     * @param diskUsed root filesystem used, bytes
     * @param diskTotal root filesystem total, bytes
     * @param history  recent CPU samples, oldest first
     * @param processes process rows, ranked by CPU time
     * @param selected selected process row
     */
    public record Model(int width, int height, double cpu, long memUsed, long memTotal,
                        long diskUsed, long diskTotal, List<Double> history,
                        List<String[]> processes, int selected) {
    }

    @Override
    public Step<Model> init() {
        return Step.with(sample(new Model(120, 40, -1, 0, 1, 0, 1, List.of(), List.of(), 0)),
                Cmd.tick(FRAME, TICK_TAG));
    }

    @Override
    public Step<Model> update(final Model model, final Msg msg) {
        if (msg instanceof WindowSizeMsg size) {
            return Step.of(new Model(size.width(), size.height(), model.cpu(), model.memUsed(),
                    model.memTotal(), model.diskUsed(), model.diskTotal(), model.history(),
                    model.processes(), model.selected()));
        }
        if (msg instanceof TickMsg tick && tick.is(TICK_TAG)) {
            return Step.with(sample(model), Cmd.tick(FRAME, TICK_TAG));
        }
        if (msg instanceof KeyMsg key) {
            if (key.is("q", "ctrl+c")) {
                return Step.with(model, Cmd.quit());
            }
            if (key.is("up", "k") && !model.processes().isEmpty()) {
                return Step.of(withSelected(model,
                        (model.selected() - 1 + model.processes().size()) % model.processes().size()));
            }
            if (key.is("down", "j") && !model.processes().isEmpty()) {
                return Step.of(withSelected(model, (model.selected() + 1) % model.processes().size()));
            }
        }
        return Step.of(model);
    }

    private static Model withSelected(final Model m, final int selected) {
        return new Model(m.width(), m.height(), m.cpu(), m.memUsed(), m.memTotal(), m.diskUsed(),
                m.diskTotal(), m.history(), m.processes(), selected);
    }

    private static Model sample(final Model m) {
        final OperatingSystemMXBean os =
                (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        final double cpu = os.getCpuLoad();
        final long memTotal = os.getTotalMemorySize();
        final long memUsed = memTotal - os.getFreeMemorySize();
        final File root = new File("/");
        final long diskTotal = root.getTotalSpace();
        final long diskUsed = diskTotal - root.getFreeSpace();
        final List<Double> history = new ArrayList<>(m.history());
        history.add(cpu < 0 ? 0 : cpu);
        while (history.size() > HISTORY) {
            history.remove(0);
        }
        final List<String[]> processes = ProcessHandle.allProcesses()
                .filter(p -> p.info().totalCpuDuration().isPresent())
                .sorted(Comparator.comparing(
                        (ProcessHandle p) -> p.info().totalCpuDuration().orElse(Duration.ZERO)).reversed())
                .limit(14)
                .map(p -> new String[]{
                        Long.toString(p.pid()),
                        command(p),
                        formatDuration(p.info().totalCpuDuration().orElse(Duration.ZERO)),
                        p.info().user().orElse("-")})
                .toList();
        final int selected = processes.isEmpty() ? 0 : Math.min(m.selected(), processes.size() - 1);
        return new Model(m.width(), m.height(), cpu, memUsed, memTotal, diskUsed, diskTotal,
                List.copyOf(history), processes, selected);
    }

    private static String command(final ProcessHandle p) {
        final String cmd = p.info().command()
                .orElseGet(() -> p.info().arguments().map(a -> a.length > 0 ? a[0] : "-").orElse("-"));
        final int slash = cmd.lastIndexOf('/');
        return slash >= 0 ? cmd.substring(slash + 1) : cmd;
    }

    private static String formatDuration(final Duration d) {
        final long s = d.toSeconds();
        return String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60);
    }

    @Override
    public View view(final Model model) {
        final int w = Math.max(60, model.width());
        final int leftW = Math.min(62, w * 52 / 100);
        final int rightW = w - leftW - 1;
        final View header = View.row(
                View.text(" sysmon ").style(Style.of().bold().fg(ACCENT)),
                View.text(" real OS and JVM metrics, refreshed every 500 ms")
                        .style(Style.of().fg(MUTED)));
        final View resources = View.column(
                        bar("CPU ", Math.max(0, model.cpu()),
                                model.cpu() < 0 ? "n/a" : percent(model.cpu())),
                        bar("RAM ", ratio(model.memUsed(), model.memTotal()),
                                gib(model.memUsed()) + " / " + gib(model.memTotal())),
                        bar("Disk", ratio(model.diskUsed(), model.diskTotal()),
                                gib(model.diskUsed()) + " / " + gib(model.diskTotal())),
                        View.text(""),
                        View.text("CPU history").style(Style.of().fg(MUTED)),
                        sparkline(model.history(), leftW - 6))
                .style(panel("Resources", leftW));
        final View jvm = View.column(
                        line("Heap used", mib(Runtime.getRuntime().totalMemory()
                                - Runtime.getRuntime().freeMemory())),
                        line("Heap max", mib(Runtime.getRuntime().maxMemory())),
                        line("Threads", Integer.toString(Thread.activeCount())),
                        line("Processors", Integer.toString(Runtime.getRuntime().availableProcessors())),
                        line("Processes", Integer.toString(model.processes().size()) + " ranked"),
                        View.text(""),
                        View.text("Selected process").style(Style.of().fg(MUTED)),
                        View.text(model.processes().isEmpty() ? "-"
                                        : model.processes().get(model.selected())[1]
                                        + " (pid " + model.processes().get(model.selected())[0] + ")")
                                .style(Style.of().bold().fg(ACCENT)))
                .style(panel("JVM", rightW));
        final Table.State table = Table.State.of(
                        Table.Column.of("PID", 10),
                        Table.Column.of("Command", Math.max(20, w - 52)),
                        Table.Column.of("CPU time", 12),
                        Table.Column.of("User", 14))
                .addRows(model.processes().toArray(new String[0][]))
                .withHeaderStyle(Style.of().bold().fg(MUTED))
                .withSelectedIndex(model.selected())
                .withSelectedStyle(Style.of().bg(ACCENT).fg(Color.hex("#ffffff")))
                .withMaxRows(14)
                .withCellStyles(model.processes().stream()
                        .map(r -> java.util.Collections.nCopies(4, Style.of().fg(TEXT)))
                        .toList());
        final View processes = View.column(Table.view(table)).style(panel("Processes by CPU time", w));
        return View.column(header, View.text(""),
                View.row(resources, View.text(" "), jvm),
                processes,
                Help.view(Help.State.of(
                        new Help.Binding("up/down", "select process"),
                        new Help.Binding("q", "quit"))));
    }

    private static Style panel(final String title, final int width) {
        return Style.of().border(Border.NORMAL, BORDER).borderTitle(title)
                .padding(0, 1).width(width - 4);
    }

    private static View line(final String label, final String value) {
        return View.row(
                View.text(String.format(Locale.ROOT, "%-12s", label)).style(Style.of().fg(MUTED)),
                View.text(value).style(Style.of().fg(TEXT)));
    }

    private static View bar(final String label, final double value, final String detail) {
        final Color color = value < 0.6 ? GREEN : value < 0.85 ? YELLOW : RED;
        return View.row(
                View.text(label + " ").style(Style.of().bold().fg(TEXT)),
                ProgressBar.view(ProgressBar.State.of(value).withWidth(28)
                        .withColors(color, color).withTrackColor(Color.hex("#2a2a2a"))
                        .withShowPercent(false)),
                View.text(" " + detail).style(Style.of().fg(MUTED)));
    }

    private static View sparkline(final List<Double> history, final int width) {
        final String blocks = " .:-=+*#%@";
        return View.canvas(Math.max(10, width), 4, canvas -> {
            final int n = Math.min(history.size(), width);
            for (int i = 0; i < n; i++) {
                final double v = history.get(history.size() - n + i);
                final int level = (int) Math.round(v * (blocks.length() - 1) * 4);
                for (int row = 0; row < 4; row++) {
                    final int cell = Math.max(0, Math.min(9, level - (3 - row) * 10));
                    if (cell > 0) {
                        canvas.set(i, row, blocks.charAt(cell), Style.of().fg(ACCENT));
                    }
                }
            }
        });
    }

    private static double ratio(final long used, final long total) {
        return total <= 0 ? 0 : (double) used / total;
    }

    private static String percent(final double v) {
        return String.format(Locale.ROOT, "%.0f%%", v * 100);
    }

    private static String gib(final long bytes) {
        return String.format(Locale.ROOT, "%.1f GiB", bytes / 1073741824.0);
    }

    private static String mib(final long bytes) {
        return String.format(Locale.ROOT, "%.0f MiB", bytes / 1048576.0);
    }

    public static void main(final String[] args) {
        Program.<Model>builder(new SysMon()).title("sysmon").build().run();
    }
}
