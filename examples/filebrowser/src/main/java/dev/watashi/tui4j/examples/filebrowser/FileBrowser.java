package dev.watashi.tui4j.examples.filebrowser;

import dev.watashi.tui4j.App;
import dev.watashi.tui4j.Program;
import dev.watashi.tui4j.Step;
import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.style.Border;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.style.Width;
import dev.watashi.tui4j.theme.Theme;
import dev.watashi.tui4j.view.View;
import dev.watashi.tui4j.widget.Help;
import dev.watashi.tui4j.widget.List;
import dev.watashi.tui4j.widget.Viewport;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;

/**
 * Two-pane file browser: a directory listing on the left and a scrollable
 * preview of the selected text file on the right. Directory and file reads run
 * as commands on worker threads and report back with custom messages.
 */
public final class FileBrowser implements App<FileBrowser.Model> {

    private static final int LIST_WIDTH = 30;
    private static final int PANE_HEIGHT = 14;
    private static final int PREVIEW_WIDTH = 44;
    private static final int PREVIEW_HEIGHT = PANE_HEIGHT + 1;
    private static final int MAX_PREVIEW_LINES = 400;
    private static final java.util.List<String> LOADING = java.util.List.of("Loading\u2026");

    /**
     * One directory entry.
     *
     * @param path      absolute path
     * @param name      display name
     * @param directory whether this entry is a directory
     */
    public record Entry(Path path, String name, boolean directory) {
        @Override
        public String toString() {
            return directory ? name + "/" : name;
        }
    }

    /**
     * A directory listing finished loading.
     *
     * @param dir     directory that was read
     * @param entries entries in display order
     */
    public record DirectoryLoaded(Path dir, java.util.List<Entry> entries) implements Msg {
    }

    /**
     * A directory listing could not be read.
     *
     * @param dir     requested directory
     * @param message error description
     */
    public record DirectoryFailed(Path dir, String message) implements Msg {
    }

    /**
     * A file preview finished loading.
     *
     * @param path  file that was read
     * @param lines first lines of the file
     */
    public record PreviewLoaded(Path path, java.util.List<String> lines) implements Msg {
    }

    /**
     * A file preview could not be read.
     *
     * @param path    file that failed
     * @param message error description
     */
    public record PreviewFailed(Path path, String message) implements Msg {
    }

    /**
     * Browser model.
     *
     * @param dir         directory currently listed
     * @param list        listing state
     * @param previewPath file the preview belongs to, or {@code null}
     * @param preview     preview viewport state
     * @param status      transient status or error text
     */
    public record Model(Path dir, List.State<Entry> list, Path previewPath, Viewport.State preview, String status) {
    }

    @Override
    public Step<Model> init() {
        final Path start = Path.of("").toAbsolutePath().normalize();
        final Model model = new Model(
                start,
                List.State.<Entry>of().withTitle("Files").withWidth(LIST_WIDTH).withHeight(PANE_HEIGHT),
                null,
                placeholder("Select a file to preview."),
                "Loading\u2026");
        return Step.with(model, loadDirectory(start));
    }

    @Override
    public Step<Model> update(final Model model, final Msg msg) {
        if (msg instanceof DirectoryLoaded loaded) {
            final List.State<Entry> list = new List.State<>(loaded.entries(), 0, 0, "", "Files",
                    PANE_HEIGHT, LIST_WIDTH);
            final Model next = new Model(loaded.dir(), list, null,
                    placeholder("Select a file to preview."), "");
            return select(next, list);
        }
        if (msg instanceof PreviewLoaded loaded) {
            if (!loaded.path().equals(model.previewPath())) {
                return Step.of(model);
            }
            final java.util.List<String> lines = loaded.lines().isEmpty()
                    ? java.util.List.of("(empty file)") : loaded.lines();
            final Viewport.State preview = new Viewport.State(lines, PREVIEW_WIDTH, PREVIEW_HEIGHT, 0, true);
            return Step.of(new Model(model.dir(), model.list(), loaded.path(), preview, ""));
        }
        if (msg instanceof DirectoryFailed failed) {
            return Step.of(new Model(model.dir(), model.list(), model.previewPath(), model.preview(),
                    "Error: " + failed.message()));
        }
        if (msg instanceof PreviewFailed failed) {
            if (!failed.path().equals(model.previewPath())) {
                return Step.of(model);
            }
            final Viewport.State preview = placeholder("(cannot preview: " + failed.message() + ")");
            return Step.of(new Model(model.dir(), model.list(), model.previewPath(), preview,
                    "Error: " + failed.message()));
        }
        if (msg instanceof KeyMsg key) {
            if (key.is("q", "ctrl+c")) {
                return Step.with(model, Cmd.quit());
            }
            final Entry selected = model.list().selected();
            if (key.is("enter", "l", "right")) {
                if (selected != null && selected.directory()) {
                    return openDirectory(model, selected.path());
                }
                if (key.is("enter") && selected != null) {
                    final Model loading = new Model(model.dir(), model.list(), selected.path(),
                            placeholder("Loading\u2026"), model.status());
                    return Step.with(loading, loadPreview(selected.path()));
                }
                return Step.of(model);
            }
            if (key.is("h", "left", "backspace")) {
                final Path parent = model.dir().getParent();
                return parent == null ? Step.of(model) : openDirectory(model, parent);
            }
            if (key.is("r")) {
                return openDirectory(model, model.dir());
            }
        }
        final List.Result<Entry> result = List.update(model.list(), msg);
        return select(model, result.state());
    }

    private static Step<Model> openDirectory(final Model model, final Path dir) {
        final Model loading = new Model(model.dir(), model.list(), model.previewPath(), model.preview(),
                "Loading " + dir + "\u2026");
        return Step.with(loading, loadDirectory(dir));
    }

    private static Step<Model> select(final Model model, final List.State<Entry> list) {
        final Entry selected = list.selected();
        if (selected == null || selected.directory() || selected.path().equals(model.previewPath())) {
            return Step.of(new Model(model.dir(), list, model.previewPath(), model.preview(), model.status()));
        }
        final Model loading = new Model(model.dir(), list, selected.path(),
                placeholder("Loading\u2026"), model.status());
        return Step.with(loading, loadPreview(selected.path()));
    }

    private static Viewport.State placeholder(final String text) {
        return Viewport.State.of(text).withWidth(PREVIEW_WIDTH).withHeight(PREVIEW_HEIGHT).withScrollbar(false);
    }

    private static Cmd loadDirectory(final Path dir) {
        return Cmd.attempt(() -> {
            try (var stream = Files.list(dir)) {
                final java.util.List<Entry> entries = new ArrayList<>();
                final Path parent = dir.getParent();
                if (parent != null) {
                    entries.add(new Entry(parent, "..", true));
                }
                stream.sorted(Comparator.comparing((Path p) -> !Files.isDirectory(p))
                                .thenComparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                        .forEach(p -> entries.add(new Entry(p, p.getFileName().toString(), Files.isDirectory(p))));
                return new DirectoryLoaded(dir, java.util.List.copyOf(entries));
            } catch (IOException | RuntimeException e) {
                return new DirectoryFailed(dir, describe(e));
            }
        });
    }

    private static Cmd loadPreview(final Path path) {
        return Cmd.attempt(() -> {
            try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                final java.util.List<String> lines = new ArrayList<>();
                String line;
                while (lines.size() < MAX_PREVIEW_LINES && (line = reader.readLine()) != null) {
                    lines.add(line.replace("\t", "    "));
                }
                return new PreviewLoaded(path, java.util.List.copyOf(lines));
            } catch (IOException | RuntimeException e) {
                return new PreviewFailed(path, describe(e));
            }
        });
    }

    private static String describe(final Exception e) {
        final String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }

    @Override
    public View view(final Model model) {
        final Theme theme = Theme.dark();
        final Style box = Style.of().border(Border.ROUNDED, theme.border()).padding(0, 1);

        final View listPanel = List.view(model.list())
                .style(Style.of().width(LIST_WIDTH).height(PANE_HEIGHT + 1))
                .style(box);

        final Entry selected = model.list().selected();
        final View previewPanel;
        if (selected != null && selected.directory()) {
            previewPanel = Viewport.view(placeholder("Directory"))
                    .style(box);
        } else {
            previewPanel = Viewport.view(model.preview()).style(box);
        }

        final String info;
        if (!model.status().isEmpty()) {
            info = Width.truncate(model.status(), LIST_WIDTH + PREVIEW_WIDTH + 8);
        } else if (selected == null) {
            info = "";
        } else {
            info = Width.truncate(selected.path().toString(), LIST_WIDTH + PREVIEW_WIDTH + 8);
        }

        final View header = View.text(" " + Width.truncate(model.dir().toString(), 78))
                .style(Style.of().bold().fg(theme.brand()));
        final View footer = View.text(info).style(Style.of().faint());
        final Help.State help = Help.State.of(
                new Help.Binding("\u2191/\u2193", "move"),
                new Help.Binding("enter/\u2192", "open"),
                new Help.Binding("\u2190", "parent"),
                new Help.Binding("r", "reload"),
                new Help.Binding("q", "quit"));

        return View.column(
                header,
                View.text(""),
                View.row(listPanel, previewPanel),
                View.text(""),
                footer,
                Help.view(help));
    }

    public static void main(final String[] args) {
        Program.<Model>builder(new FileBrowser()).title("tui4j file browser").build().run();
    }
}
