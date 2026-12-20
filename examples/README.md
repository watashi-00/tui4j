# tui4j examples

Seven small, self-contained applications that show how the pieces of `tui4j`
fit together. Every example is a plain `App<Model>` with an immutable model,
a pure `update` and a pure `view`.

## Running an example

Build and install the library first, then run any example from the repository
root:

```bash
mvn -q install -DskipTests
mvn -q -f examples/counter/pom.xml exec:java
```

To compile all examples at once:

```bash
mvn -q -f examples/pom.xml compile
```

The examples need a real terminal to accept input. When stdin or stdout is
piped, `tui4j` falls back to `NonInteractive.PRINT` and prints the initial
view once as plain text — useful as a quick smoke check.

## What each example shows

### `counter` — the smallest useful app

`Counter` has a one-field model, three key bindings and a styled view. Start
here to see the `App` interface without any widgets or commands.

| Key            | Action                    |
|----------------|---------------------------|
| `+` or `=`     | Increment the counter     |
| `-` or `_`     | Decrement (stops at zero) |
| `q` or `Ctrl+C`| Quit                      |

### `spinner` — timers and progress

`SpinnerDemo` drives a braille spinner and a gradient progress bar from a
single rescheduled `Cmd.tick`. Pressing space pauses the tick chain; pressing
it again continues it. Finishing or restarting cancels nothing manually — the
update function simply stops returning the next tick.

| Key            | Action                              |
|----------------|-------------------------------------|
| `Space`        | Pause or resume while running       |
| `r`            | Restart from 0% and schedule a tick |
| `q` or `Ctrl+C`| Quit                                |

### `todo` — composing widgets

`TodoApp` combines `List`, `TextInput` and `Help`. The app starts with the
input focused; adding an item keeps focus in the input, while Tab or Down
moves focus to the list.

| Mode    | Key                       | Action                         |
|---------|---------------------------|--------------------------------|
| Editing | type text, `Enter`        | Add an item                    |
| Editing | `Tab` or `Down`           | Focus the list                 |
| Editing | `Ctrl+C`                  | Quit                           |
| Browsing| `Up`/`Down`, `j`/`k`      | Move the selection             |
| Browsing| `Up`, `Tab` or `Esc`      | Focus the input                |
| Browsing| `d`, `Delete`, `Backspace`| Delete the selected item       |
| Browsing| `q` or `Ctrl+C`           | Quit                           |

### `filebrowser` — commands and custom messages

`FileBrowser` lists a directory on the left and previews the selected text
file on the right. Directory listings and file previews run as `Cmd.attempt`
jobs; their results arrive as the custom messages `DirectoryLoaded`,
`DirectoryFailed`, `PreviewLoaded` and `PreviewFailed`. Stale preview results
are ignored by comparing the path.

| Key                        | Action                                  |
|----------------------------|-----------------------------------------|
| `Up`/`Down`, `j`/`k`       | Move the selection and preview the file |
| `Enter`, `l` or `Right`    | Open a directory or load the preview    |
| `Left`, `h` or `Backspace` | Go to the parent directory              |
| `r`                        | Reload the current directory            |
| `q` or `Ctrl+C`            | Quit                                    |

Directories are listed first, followed by files in case-insensitive name
order. Up to 400 lines of a file are shown.

### `dashboard` — putting it all together

`Dashboard` animates synthetic metrics from a 120 ms tick, with tabs, a
`Table`, gradient `ProgressBar`s, a `Spinner`, a scrollable `Viewport` of log
lines, a compact `Help` footer and a `Modal` overlay.

| Key                        | Action                                        |
|----------------------------|-----------------------------------------------|
| `Left`/`Right`, `h`/`l`    | Switch tabs                                   |
| `1`–`4`                    | Jump directly to a tab                        |
| `Up`/`Down`, `j`/`k`       | Scroll the log (on the Logs tab)              |
| `PgUp`/`PgDn`, `Home`/`End`| Page or jump through the log                  |
| `m`                        | Open or close the About dialog                |
| `Esc`                      | Close the About dialog                        |
| `q` or `Ctrl+C`            | Quit                                          |

While the About dialog is open, other keys are ignored except `m`, `Esc` and
the quit keys.

### `sysmon` - real system metrics

`SysMon` reads live OS and JVM metrics every 500 ms: `ProgressBar` meters
for CPU, RAM and disk, a CPU history sparkline drawn on a `Canvas`, and a
selectable `Table` of processes ranked by total CPU time.

| Key            | Action           |
|----------------|------------------|
| `Up`/`Down`    | Select a process |
| `q` or `Ctrl+C`| Quit             |

### `logviewer` - tabs, search and modal

`LogViewer` filters a synthetic log stream by level `Tabs` and live
`TextInput` search, with per-level colors and a detail `Modal`.

| Key            | Action                    |
|----------------|---------------------------|
| `Tab`          | Cycle level filter        |
| `/`            | Focus search              |
| `Up`/`Down`    | Select an entry           |
| `Enter`        | Open entry detail         |
| `Esc`          | Close search or detail    |
| `q` or `Ctrl+C`| Quit                      |
