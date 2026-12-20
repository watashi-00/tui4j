# Getting started

You need Java 17 or newer and a VT-capable terminal (Windows Terminal, a recent conhost, or any modern Linux or macOS terminal). Add the dependency from the [home page](index.html), then write three methods.

## 1. Define the model

The model is your entire application state, usually a record. It is immutable: every change produces a new model.

```java
public record Model(int count, int width, int height) {}
```

## 2. Implement App

`App<M>` has three methods. `init` returns the starting model. `update` receives the current model and a message, and returns the next model plus an optional command. `view` renders the model.

```java
public final class Counter implements App<Counter.Model> {

    public record Model(int count) {}

    @Override
    public Step<Model> init() {
        return Step.of(new Model(0));
    }

    @Override
    public Step<Model> update(Model model, Msg msg) {
        if (msg instanceof KeyMsg k && k.is("+")) {
            return Step.of(new Model(model.count() + 1));
        }
        if (msg instanceof KeyMsg k && k.is("q", "ctrl+c")) {
            return Step.with(model, Cmd.quit());
        }
        return Step.of(model);
    }

    @Override
    public View view(Model model) {
        return View.text("Count: " + model.count());
    }
}
```

`Step.of(model)` means "new model, no side effect". `Step.with(model, cmd)` attaches a command, which is how you ask the runtime to do something: quit, run work, or deliver a message later. `update` itself never blocks and never touches the terminal.

## 3. Run it

```java
public static void main(String[] args) {
    Program.start(new Counter());
}
```

For more control, use the builder: alternate screen, mouse reporting, frame rate, window title.

```java
Program.<Model>builder(new Counter())
        .title("counter")
        .altScreen(true)
        .mouse(true)
        .fps(30)
        .build()
        .run();
```

`run()` returns the final model when the program quits, which is handy for wizards and pickers that produce a result.

## 4. React to the terminal size

The runtime delivers a `WindowSizeMsg` at startup and on every resize. Store the size in your model and lay out against it.

```java
if (msg instanceof WindowSizeMsg size) {
    return Step.of(new Model(model.count(), size.width(), size.height()));
}
```

The first frame already renders at the real terminal size, so there is no 80x24 flash to work around.

## Next steps

Read [Concepts](concepts.html) for commands and external events, then [Widgets](widgets.html) to compose real screens instead of plain text.
