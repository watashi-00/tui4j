# tui4j

Bubble Tea-style terminal UIs for modern Java: an immutable model, a pure
update function, a declarative view, and effects as data. Java 17+, one jar,
one runtime dependency (JLine).

[![Maven Central](https://img.shields.io/maven-central/v/io.github.watashi-00/tui4j.svg)](https://central.sonatype.com/artifact/io.github.watashi-00/tui4j)
[![CI](https://github.com/watashi-00/tui4j/actions/workflows/ci.yml/badge.svg)](https://github.com/watashi-00/tui4j/actions/workflows/ci.yml)
[![Java 17+](https://img.shields.io/badge/Java-17%2B-orange.svg)](https://openjdk.org/)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

> **Status:** `0.1.0`, first release. The API may still change before `1.0`.

## Showcase

![GateBridge DevOps panel built with tui4j](docs/assets/gatebridge-dashboard.png)

The [GateBridge](https://github.com/GateBridge/GateBridge) DevOps panel runs
on tui4j in production use: focusable panels (Tab cycles Clusters, Nodes and
Logs, the focused border lights up), a `Table` with row selection and cell
styles for node telemetry, `ProgressBar` resource meters, border titles,
live log streaming injected from other threads through `program.send(msg)`,
and modal prompts for cluster and gateway management. The whole dashboard
is a pure `update`/`view` pair over an immutable model.

The migration replaced a hand-rolled TUI: 3,129 lines across 16 files in
`hexacloud/core/tui` became 2,939 lines across 15 files on tui4j, while
adding the panel layout and modal prompts above. The 614 lines of terminal
infrastructure (frame buffer, ANSI renderer, event loop and UI event types)
were deleted outright; the library owns that now.

![sysmon example](docs/assets/sysmon.png)

[`examples/sysmon`](examples/sysmon) reads real OS and JVM metrics:
`ProgressBar` resource meters, a CPU history sparkline drawn on a `Canvas`,
and a selectable `Table` of processes ranked by CPU time, refreshed from a
tick command.

![logviewer example](docs/assets/logviewer.png)

[`examples/logviewer`](examples/logviewer) combines level `Tabs`, live
search with `TextInput`, a scrollable log list with per-level colors and a
detail `Modal` on Enter.

## Documentation

Full documentation lives at https://watashi-00.github.io/tui4j/ : getting started, concepts, widgets, layout, testing, examples and migration. Sources are in `docs-src/`; rebuild the static site with `python3 tools/build-docs.py`. The API reference is on [javadoc.io](https://javadoc.io/doc/io.github.watashi-00/tui4j).

## Why tui4j

There are other Java TUI libraries, including other Bubble Tea ports. This
one is built around a few specific choices:

| | tui4j | Imperative TUI libraries (Lanterna style) |
|---|---|---|
| Architecture | MVI: immutable model, pure `update`, declarative `view`, effects as `Cmd` values | Mutable screen buffers and procedural draw calls |
| Java floor | 17+, records and sealed types in the API | Often Java 8 era APIs |
| Dependencies | Single jar, JLine only | Varies, often heavier |
| Testing | `VirtualTerminal` + `ManualScheduler` in the main jar, deterministic, no sleeps | Usually needs a real terminal or mocks |
| External events | `program.send(msg)` injects messages from any thread into `update` | Manual redraw coordination |
| Widgets | Table with selection/viewport, list, modal, tabs, text input, viewport, spinner, progress, help | Basic components, layout by hand |

If you want the Bubble Tea programming model on the JVM with a modern Java
API and tests that run headless in CI, that is the gap tui4j fills.

## Why

Writing a full-screen terminal UI in Java usually means dropping into
procedural code: mutable screen buffers, manual ANSI strings, platform-specific
raw-mode hacks. `tui4j` brings the architecture that made Bubble Tea pleasant
to use to modern Java (17+):

- **MVI** - `App<M>` with `init()`, `update(model, msg)`, `view(model)`.
- **Commands as values** - `Cmd` describes async work, timers, batches and
  quitting; `update` stays pure and never blocks.
- **Structured views** - a width-aware `View` grid with styles, borders,
  alignment and composition instead of raw escape sequences.
- **Composable widgets** - spinner, progress bar, text input, list, viewport,
  table, help, tabs and modal.
- **Cross-platform** - one jar for Windows, macOS and Linux via JLine.
- **Deterministic tests** - `VirtualTerminal` + `ManualScheduler`, no sleeps.
- **External events** - `program.send(msg)` feeds message buses and log
  streams into `update` from any thread.
- **Panel-friendly styling** - border titles (`┤ PANEL ├`), focus-aware
  borders, `Canvas.draw` to embed widgets inside hand-drawn layouts.

The only runtime dependency is JLine 4.7.1; everything else is pure JDK 17+
(records, sealed interfaces, pattern matching).

## Requirements

- Java 17 or newer.
- A VT-capable terminal (Windows Terminal, recent conhost, any modern
  Linux/macOS terminal).

## Quick start

```xml
<dependency>
    <groupId>io.github.watashi-00</groupId>
    <artifactId>tui4j</artifactId>
    <version>0.1.0</version>
</dependency>
```

A minimal application - the full version lives in
[`examples/counter`](examples/counter):

```java
import dev.watashi.tui4j.App;
import dev.watashi.tui4j.Program;
import dev.watashi.tui4j.Step;
import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.style.Border;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.theme.Theme;
import dev.watashi.tui4j.view.View;

public final class Counter implements App<Counter.Model> {

    public record Model(int count) {}

    @Override
    public Step<Model> init() {
        return Step.of(new Model(0));
    }

    @Override
    public Step<Model> update(final Model model, final Msg msg) {
        return switch (msg) {
            case KeyMsg k when k.is("q", "ctrl+c") -> Step.with(model, Cmd.quit());
            case KeyMsg k when k.is("+", "=")      -> Step.of(new Model(model.count() + 1));
            case KeyMsg k when k.is("-", "_")      -> Step.of(new Model(Math.max(0, model.count() - 1)));
            default -> Step.of(model);
        };
    }

    @Override
    public View view(final Model model) {
        final Theme theme = Theme.dark();
        return View.text("Count: " + model.count())
                .style(Style.of().bold().fg(theme.brand()).border(Border.ROUNDED, theme.border()).padding(1, 2));
    }

    public static void main(final String[] args) {
        Program.<Model>builder(new Counter()).title("counter").build().run();
    }
}
```

## API tour

### Model, update, view, messages

An application implements `App<M>`:

- `init()` returns the initial model and an optional startup `Cmd` via
  `Step.of(model)` or `Step.with(model, cmd)`.
- `update(model, msg)` is a pure function returning the next `Step<M>`. It runs
  on the single UI thread and must not block.
- `view(model)` is a pure function returning a `View`.

Every input and runtime notification is a `Msg`. Built-in records live in
`dev.watashi.tui4j.msg`:

| Message         | Meaning                                                      |
|-----------------|--------------------------------------------------------------|
| `KeyMsg`        | Key press with canonical key name (`"enter"`, `"esc"`, `"ctrl+c"`, `"alt+left"`, `"pgup"`, `"pgdown"`, ...), typed text and an `alt` flag |
| `WindowSizeMsg` | Terminal resize (also sent initially)                        |
| `TickMsg`       | One-shot timer from `Cmd.tick`; compare with `tick.is(tag)`  |
| `PasteMsg`      | Bracketed paste text with normalized newlines                |
| `CmdFailedMsg`  | A command threw; carries the exception                       |
| `QuitMsg`       | Program is quitting                                          |
| `MouseMsg`      | SGR mouse event (when `mouse(true)` is enabled)              |
| `NoopMsg`       | Internal placeholder; ignored by the runtime                 |

`Msg` is an open marker interface - declare your own messages as records:

```java
record DataLoaded(List<Row> rows) implements Msg {}
```

`KeyMsg.is("up", "k")` checks aliases, and `KeyMsg.rune` / `KeyMsg.of` make
constructing key messages in tests easy.

### Commands

Side effects are values returned from `update`. Commands run outside the UI
thread; their resulting messages are queued back to `update`.

| Factory                       | Effect                                                       |
|-------------------------------|--------------------------------------------------------------|
| `Cmd.none()`                  | Do nothing                                                   |
| `Cmd.of(Supplier<Msg>)`       | Run on a worker thread and emit the returned message        |
| `Cmd.attempt(Callable<Msg>)`  | Same, allowing checked exceptions                            |
| `Cmd.run(Runnable)`           | Fire-and-forget work                                         |
| `Cmd.batch(Cmd...)`           | Run concurrently, results arrive as they finish              |
| `Cmd.sequence(Cmd...)`        | Run one after another, each starting when the previous finishes |
| `Cmd.tick(Duration, tag)`     | Emit `TickMsg(tag)` after a delay (one-shot; reschedule from `update`) |
| `Cmd.quit()`                  | Stop the program without calling `update`                    |

A failed command never crashes the runtime: the exception is delivered as
`CmdFailedMsg` to `update`.

External events can be injected from any thread with `program.send(msg)`,
for example to surface a message bus or log stream in `update`:

```java
Program<Model> program = Program.builder(app).build();
bus.subscribe(event -> program.send(new BusEvent(event)));
program.run();
```

Messages sent before `run()` starts are queued and delivered in order.

### Views and styling

`View` is an immutable rectangular grid of styled cells. Build views with:

- `View.text(String)` - multi-line text; lines are padded into a rectangle.
- `View.column(View...)`, `View.row(View...)` - stacking and side-by-side layout.
- `View.canvas(width, height, canvas -> ...)` - low-level painting with `set`,
  `text`, `fill`, `hline`, `vline` and `box`.
- `view.place(width, height, horizontal, vertical)` - clip or align a view
  inside an explicit box.

`view.style(Style)` returns a new styled view. `Style` is an immutable fluent
value:

```java
Style.of()
        .fg(theme.text())                       // Color.hex / rgb / ansi / indexed / defaultColor
        .bg(Color.hex("#0f172a"))
        .bold().italic().underline().reverse()
        .padding(1, 2)                          // all sides, or top/right/bottom/left
        .margin(1)                              // transparent outer space
        .border(Border.ROUNDED, theme.border()) // NORMAL, ROUNDED, DOUBLE, THICK, BLOCK, HIDDEN
        .borderTitle("PANEL")                   // drawn on the top edge as ┤ PANEL ├
        .width(40).height(10)                   // exact content box
        .maxWidth(60).maxHeight(20)             // wrap / clip to fit
        .align(Align.CENTER).alignV(Align.MIDDLE)
        .transform(Transform.UPPERCASE);        // UPPERCASE, LOWERCASE, TRIM
```

Display width is computed per code point (`Width.of`, `Width.truncate`,
`Width.wrap`), with wide CJK/emoji occupying two cells and combining marks
zero. `Gradient.between(start, end, n)` interpolates colors, and
`Gradient.apply(text, start, end)` renders text with a horizontal color ramp.

### Widgets

Widgets are plain classes pairing an immutable `State` record with pure
`update`, `view` (and sometimes `full`/`overlay`) methods - there is no hidden
widget tree or retained state.

| Widget                 | Highlights                                                             |
|------------------------|------------------------------------------------------------------------|
| `Spinner`              | Braille/ASCII/pulse/moon frame sets, tick-tag integration              |
| `ProgressBar`          | Gradient or solid fill, percentage label, configurable colors/track    |
| `TextInput`            | Cursor movement, masking, placeholder, horizontal scroll, paste, ctrl shortcuts |
| `List<T>`              | Cursor, paging, filtering, title, scrolling window, Enter selection    |
| `Viewport`             | Scrollable line window with optional scrollbar                         |
| `Table`                | Column widths, truncation, zebra, row selection, cell styles, viewport |
| `Help`                 | Compact single-line footer and full multi-line view                    |
| `KeyMap`               | Named bindings with key aliases                                        |
| `Modal`                | Bordered dialog with title, centered overlay over any background view  |
| `Tabs`                 | Horizontal tab bar with keyboard navigation                            |
| `Theme`                | Semantic dark/light palette (`brand`, `accent`, `success`, `warn`, ...) |

```java
List.State<String> list = List.State.of("alpha", "beta", "gamma")
        .withTitle("Items").withHeight(5).withWidth(30);
List.Result<String> result = List.update(list, msg);
if (result.chosen() != null) { /* ... */ }
```

### Program options

```java
Program.builder(app)
        .title("my app")               // OSC 2 window title
        .altScreen(true)               // default true; false keeps scrollback
        .mouse(false)                  // SGR mouse reporting
        .fps(60)                       // 1..120 render cap
        .disableBracketedPaste(false)
        .nonInteractive(NonInteractive.PRINT)
        .build()
        .run();
```

`run()` owns the terminal, enters raw mode and the alternate screen, runs the
event loop and restores everything on exit (including exceptions). The final
model is returned.

When the terminal is not interactive (dumb terminal, piped stdio,
zero-sized), `NonInteractive.PRINT` (default) prints the final view as plain
text without ANSI escapes and returns; `NonInteractive.FAIL` throws
`TuiException` instead.

### Rendering and color

The runtime rasterizes each view into a `Surface`, encodes rows with
`AnsiEncoder`, and diffs against the previous frame: only changed rows are
rewritten, each positioned with `ESC[row;1H` and cleared with `ESC[K`. Resizes
trigger a full redraw. Color profiles are resolved from the environment
(`NO_COLOR`, `TERM`, `COLORTERM`) and downsampled automatically:

- `TRUECOLOR` - 24-bit RGB SGR sequences
- `ANSI256` - nearest xterm-256 index
- `ANSI16` - nearest of the 16 standard colors
- `NO_COLOR` - attributes only, colors dropped

## Examples

Runnable applications live under [`examples/`](examples):

| Example                               | Shows                                                        |
|---------------------------------------|--------------------------------------------------------------|
| [`counter`](examples/counter)         | Minimal `App`, keys, quit                                    |
| [`spinner`](examples/spinner)         | Spinner + progress bar driven by a rescheduled tick          |
| [`todo`](examples/todo)               | `List` + `TextInput` + `Help` keyboard flow                  |
| [`filebrowser`](examples/filebrowser) | Async directory/file loading with `Cmd`, custom messages, two-pane `Viewport` preview |
| [`dashboard`](examples/dashboard)     | Tabs, table, gradient bars, spinner, viewport, modal overlay |
| [`sysmon`](examples/sysmon)           | Real OS/JVM metrics, progress bars, canvas sparkline, process table |
| [`logviewer`](examples/logviewer)     | Level tabs, live search, colored log list, detail modal |

Build the library first, then run any example:

```bash
mvn -q install -DskipTests
mvn -q -f examples/counter/pom.xml exec:java
```

See [`examples/README.md`](examples/README.md) for the full list and controls.
Starting a new application instead? Copy [`scaffold/`](scaffold), a minimal
Maven project already wired with the dependency and a runnable `App`.

## Testing

`VirtualTerminal` (in the main jar) implements `Terminal` entirely in memory,
and `ManualScheduler` gives ticks and escape timeouts a deterministic virtual
clock. Inject both through `Program.builder`:

```java
VirtualTerminal terminal = new VirtualTerminal(80, 24);
ManualScheduler scheduler = new ManualScheduler();
Program<Counter.Model> program = Program.builder(new Counter())
        .terminal(terminal)
        .scheduler(scheduler)
        .build();

try (var threads = Executors.newSingleThreadExecutor()) {
    Future<Counter.Model> running = threads.submit(program::run);
    terminal.sendKey("+");
    terminal.sendKey("+");
    terminal.sendKey("q");
    assertEquals(2, running.get(2, TimeUnit.SECONDS).count());
}
```

Inspect rendered output with `terminal.output()` (raw ANSI) or
`terminal.plainOutput()` (escapes stripped), assert on frames with
`terminal.awaitOutput(...)`, resize with `terminal.resize(cols, rows)`, and
drive timers by advancing `scheduler.advance(Duration)`. Widgets and views can
also be tested without a terminal: `view.plain()` returns the trimmed text and
`view.cellAt(x, y)` exposes individual cells and styles.

The test suite uses JUnit 6 only - no mocking or assertion libraries.

## Build

```bash
mvn -q verify
mvn -q javadoc:javadoc
```

## Native access note (JDK 25+)

JLine loads a small native helper for raw mode and terminal size. On JDK 25
that triggers a restricted-method warning unless native access is granted:

```bash
java --enable-native-access=ALL-UNNAMED -jar your-app.jar
```

The `tui4j` jar manifest declares `Enable-Native-Access: ALL-UNNAMED`, which
covers code on the classpath; explicit launchers or modular applications should
pass the flag themselves.

## Roadmap

- Tree widget with expand/collapse navigation.
- Form/wizard composition on top of `Modal` and `TextInput`.
- Viewport selection cursor.
- API stabilization towards `1.0`, driven by real consumers.

## License

MIT - see [LICENSE](LICENSE).
