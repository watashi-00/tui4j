# Concepts

tui4j follows the Model-View-Update architecture popularized by Bubble Tea. State lives in one immutable model, changes happen in one pure function, and rendering is a function of state.

## The loop

1. `init()` returns the initial model and an optional first command.
2. The runtime waits for input or command results and delivers each as a `Msg`.
3. `update(model, msg)` returns a `Step`: the next model and an optional `Cmd`.
4. `view(model)` renders the new model. The renderer diffs frames and only repaints what changed.

Because `update` is pure, it is trivial to test: feed messages, assert models. See [Testing](testing.html).

## Messages

`Msg` is an open interface. Built-in messages cover the terminal; your application declares its own, usually as records.

| Message | Meaning |
|---|---|
| `KeyMsg` | A key press. `k.is("q", "ctrl+c")` matches names, `k.isRune()` and `k.text()` give typed text |
| `MouseMsg` | Button, row, column, press, release and wheel flags |
| `WindowSizeMsg` | Terminal width and height, at startup and on resize |
| `TickMsg` | A timer fired; `tick.is("tag")` identifies which one |
| `PasteMsg` | Bracketed paste content as one message |
| `CmdFailedMsg` | A command threw; the error is delivered instead of crashing the loop |
| `QuitMsg` | The program is quitting |
| `NoopMsg` | Nothing happened; useful as a command result |

Custom messages are plain records:

```java
record ReloadFinished(List<String> rows) implements Msg {}
```

## Commands

A `Cmd` describes an effect as data. The runtime executes it off the update path and delivers the result back as a message.

| Factory | Effect |
|---|---|
| `Cmd.none()` | No effect |
| `Cmd.quit()` | Exit the program, restoring the terminal |
| `Cmd.of(supplier)` | Run a supplier on a worker thread, deliver its message |
| `Cmd.attempt(callable)` | Like `of`, but failures arrive as `CmdFailedMsg` |
| `Cmd.run(runnable)` | Fire and forget |
| `Cmd.batch(cmds...)` | Run several commands concurrently |
| `Cmd.sequence(cmds...)` | Run commands one after another |
| `Cmd.tick(duration, tag)` | Deliver a `TickMsg` after a delay |
| `Cmd.tick(duration, supplier)` | Deliver your own message after a delay |

A blinking cursor or a periodic refresh is a tick that reschedules itself:

```java
if (msg instanceof TickMsg tick && tick.is("refresh")) {
    return Step.with(reload(model), Cmd.tick(Duration.ofSeconds(1), "refresh"));
}
```

## External events with Program.send

Background threads, event buses and log appenders can inject messages into a running program. `Program.send(msg)` is safe to call from any thread and is the supported way to push external state into the loop.

```java
Program<Model> program = Program.of(new Dashboard());
bus.subscribe(event -> program.send(new BusEvent(event)));
Model result = program.run();
```

This is how GateBridge feeds live cluster and log events into its panel, with a periodic tick only as a fallback.

## Program lifecycle

`Program.start(app)` is the one-line entry point. The builder exposes alternate screen, mouse reporting, frame rate, window title, bracketed paste and non-interactive behavior. On quit, the terminal is restored: raw mode off, cursor back, alternate screen left. `run()` returns the final model.

When stdout is not a terminal, the program still runs against the non-interactive mode you configure, which keeps CLI tools scriptable in pipes and CI.
