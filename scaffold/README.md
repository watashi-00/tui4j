# tui4j Scaffold

A full-featured reference application built with `tui4j`. Demonstrates every
major widget, key binding customization via `KeyMap`, and the overall `App`
lifecycle. Use it as a starting point or a teaching tool.

## Run

```bash
mvn -q install -DskipTests          # install tui4j first
mvn -q -f scaffold/pom.xml exec:java
```

## Controls

| Key            | Action                                 |
|----------------|----------------------------------------|
| `1` – `4`      | Jump directly to a tab                 |
| `h` / `l`      | Previous / next tab                    |
| `m`            | Open the key configuration modal       |
| `q`            | Quit                                   |

**Services tab**

| Key            | Action                                 |
|----------------|----------------------------------------|
| `↑` / `↓`      | Move selection                         |
| `j` / `k`      | Move selection (vim aliases)           |
| `pgup` / `pgdn`| Page up / down                         |
| `g` / `home`   | Jump to first item                     |
| `G` / `end`    | Jump to last item                      |

**Logs tab** — uses the same navigation keys as Services.

## Key Binding Customization

Every widget that accepts key input has a static `DEFAULT_KEYS` field
(`KeyMap`) and an `update(state, msg, keys)` overload. Replace bindings
programmatically:

```java
// Instead of the defaults, use Ctrl+P / Ctrl+N for up / down
KeyMap emacsList = KeyMap.empty()
    .bind("up",   "ctrl+p")
    .bind("down", "ctrl+n")
    .bind("page-up",   "ctrl+v")
    .bind("page-down", "alt+v")
    .bind("home",  "alt+<")
    .bind("end",   "alt+>")
    .bind("select", "enter");

// Pass it directly to the widget's update function
List.Result<MyItem> result = List.update(listState, msg, emacsList);
```

`KeyConfig` in this project aggregates all widget key maps and provides
`rebind("widget:action", "new-key")` for runtime customization:

```java
KeyConfig config = KeyConfig.defaults();

// Rebind "list:up" to Ctrl+P
config = config.rebind("list:up", "ctrl+p");

// Disable the "home" binding
config = config.rebind("list:home");

// Use in your app
List.Result<MyItem> result = List.update(model.list(), msg, config.listKeys());
```

## What's shown

| Tab      | Widgets                                  |
|----------|------------------------------------------|
| Overview | `ProgressBar` with live gradients, frame counter |
| Services | `List` with filter, `Table` with zebra striping |
| Logs     | `Viewport` with scrollbar                 |
| Keys     | `Table` showing current bindings         |

A `Modal` overlay is rendered on top of the current tab when `m` is pressed.
Press `r` in the modal to reset all bindings to defaults.
