# Layout and style

## Views compose

A `View` is a width-aware grid of styled cells. Build screens by composing smaller views; the library measures display width, including wide characters, so columns line up.

```java
View screen = View.column(
        header,
        View.row(sidebar, content),
        footer);
```

`View.text` creates text, `View.row` and `View.column` compose, `View.canvas` paints freely, and `view.place(width, height, horizontal, vertical)` positions a view inside a box. `view.plain()` returns the unstyled text, which is what tests assert on.

## Style

`Style` is an immutable builder: foreground, background, emphasis, padding, margin, borders, size limits and alignment. Apply it with `view.style(style)`.

```java
Style panel = Style.of()
        .border(Border.ROUNDED, Color.hex("#a855f7"))
        .borderTitle("Clusters")
        .padding(0, 1);

View boxed = content.style(panel);
```

`borderTitle` puts a title in the top border, the pattern panel dashboards use to label regions and show focus. Border shapes are `NORMAL`, `ROUNDED`, `DOUBLE`, `THICK`, `HIDDEN` and `NONE`.

Colors come from `Color.hex`, `Color.rgb`, `Color.indexed` and `Color.ansi`. The renderer degrades truecolor to the terminal profile automatically, so the same code looks right on a 256-color terminal and on a modern one.

## Theme

`Theme.dark()` and `Theme.light()` provide a coherent palette: brand, accent, text, muted, faint, success, warn, danger, border and selection colors. It is a plain record, so an application can define its own theme value and pass colors around explicitly.

```java
Theme theme = Theme.dark();
View title = View.text("dashboard").style(Style.of().bold().fg(theme.brand()));
```

## Responsive patterns

Store the terminal size from `WindowSizeMsg` in the model and branch on it in `view`. GateBridge uses a panel grid at 64 columns and wider, and stacks panels vertically below that, dropping the system panel on small terminals.

- Give tables and lists a height derived from the terminal, not a constant.
- Truncate or hide secondary panels before squeezing primary content.
- Test at 80x24 and at a small size such as 40x15; both are one `VirtualTerminal` away.
