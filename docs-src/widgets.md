# Widgets

Widgets are stateless functions over immutable state records. You keep the state inside your model, forward messages to `Widget.update`, and render with `Widget.view`. Nothing is hidden in mutable component instances.

## List

A selectable, filterable list. `update` returns a `Result` with the new state and the chosen item when the user confirms.

```java
List.State<String> state = List.State.of("alpha", "beta", "gamma");

List.Result<String> result = List.update(state, msg);
View view = List.view(result.state());
```

## Table

Columns with optional fixed widths, rows, zebra striping, a header style, row selection with a cursor, per-cell styles and a viewport limit for long tables.

```java
Table.State state = Table.State.of(
        Table.Column.of("Node", 18),
        Table.Column.of("Status", 10),
        Table.Column.of("Latency", 9))
    .withRows(List.of("node-1", "ON", "12ms"), List.of("node-2", "OFF", "-"));

View view = Table.view(state);
```

## TextInput

Single-line input with placeholder, cursor and focus state. Forward key messages to it while it is focused; read `state.value()` when the user submits.

```java
TextInput.State input = TextInput.State.of("search...", 30);
input = TextInput.update(input, msg);
View view = TextInput.view(input);
```

## Viewport

Scrollable text with an optional scrollbar. Arrow keys, page keys and mouse wheel are handled by its default key map.

```java
Viewport.State state = Viewport.State.of(lines);
state = Viewport.update(state, msg);
View view = Viewport.view(state);
```

## Tabs

A tab strip with keyboard navigation. You render the body for `state.activeIndex()` yourself.

```java
Tabs.State tabs = Tabs.State.of("All", "Errors", "Warnings");
tabs = Tabs.update(tabs, msg);
View view = Tabs.view(tabs);
```

## Modal

A centered dialog over an optional background view. Pair it with `TextInput` for prompts and forms, as GateBridge does for its configuration flow.

```java
Modal.State modal = Modal.State.of("Rename cluster", contentView, 48);
View view = Modal.view(modal, backgroundView);
```

## Spinner

Animated spinner frames driven by ticks. `update` returns the next state and the command that schedules the next frame.

```java
Spinner.State spinner = Spinner.State.of(Spinner.DOTS);
Spinner.Update update = Spinner.update(spinner, msg);
View view = Spinner.view(update.state());
```

Frame sets include `DOTS`, `LINE`, `PULSE` and `MOON`, or pass your own list of frames.

## ProgressBar

A percentage bar with configurable width, colors, track color and percent label.

```java
View view = ProgressBar.view(ProgressBar.State.of(0.72));
```

## Help and KeyMap

`Help` renders key bindings as a compact footer or a full listing. `KeyMap` names bindings so widgets and your app share one vocabulary, and users of your app can be offered remapping.

```java
View footer = Help.view(Help.State.of(
        new Help.Binding("tab", "focus"),
        new Help.Binding("enter", "open"),
        new Help.Binding("q", "quit")));

KeyMap keys = KeyMap.empty().bind("up", "up", "k").bind("down", "down", "j");
```

Widgets accept a custom `KeyMap` in their `update` overloads.

## Canvas

When a widget does not exist yet, draw directly. `Canvas` gives cell-level painting inside a `View`, including blitting another view at an offset with clipping.

```java
View chart = View.canvas(40, 8, canvas -> {
    canvas.hline(0, 7, 40, '-', Style.plain());
    canvas.text(0, 0, "cpu", Style.of().bold());
    canvas.draw(2, 2, someWidgetView);
});
```

The sysmon example draws its CPU history sparkline this way.
