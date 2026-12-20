# Migration

Moving a hand-rolled terminal UI to tui4j means deleting infrastructure and keeping screens. The GateBridge DevOps panel is the reference case.

## The GateBridge case

GateBridge shipped a hand-written TUI: its own frame buffer, renderer, event loop, key decoding and resize handling. Migrating to tui4j:

- 3,129 lines of TUI code across 16 files became 2,939 lines across 15 files.
- 614 lines of terminal infrastructure were deleted outright: frame buffer, renderer, event loop and the internal event type.
- The smaller codebase does more: a focusable panel layout, selectable table, progress bars, border titles and sequential modal prompts replaced the previous single-screen layout.

The honest reading is not the line count. Screen logic survives any migration; what disappears is the layer that breaks on a different terminal, leaks raw mode on failure, or busy-polls for input. New screens after the migration are composed from widgets instead of paying that tax again.

## How to migrate your own TUI

1. **Model first.** Collect the state your screens already keep in fields into one immutable record per screen, or one record with a screen enum.
2. **Messages instead of callbacks.** Key handling, timers, resize and background events become `Msg` records delivered to `update`.
3. **Delete the renderer.** Replace frame buffer writes with `View` composition; let the diffing renderer repaint.
4. **Widgets for the standard parts.** Lists, tables, inputs, viewports and modals map directly. Keep custom drawing on `Canvas` where a widget does not exist yet.
5. **External producers send messages.** Event buses and log appenders call `Program.send` instead of touching screen state from their own threads.
6. **Test at three sizes.** 80x24, your usual terminal, and a small size. The migration is where layout assumptions surface.

## Status and roadmap

tui4j is at `0.1.0`. The core loop, widgets and testing story are stable enough for production use, as GateBridge demonstrates, but the API may still change before `1.0`. Known gaps on the roadmap: a tree widget, form and wizard helpers, and a selection cursor for `Viewport`. Until those land, `Canvas` covers the custom cases.
