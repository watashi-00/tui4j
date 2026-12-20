# tui4j

Bubble Tea-style terminal UIs for Java: an immutable model, a pure update function, a declarative view, and effects as data. Java 17 or newer, one jar, a single runtime dependency (JLine).

> Status: `0.1.0`, first release. The API may still change before `1.0`.

![GateBridge DevOps panel built on tui4j](assets/gatebridge-dashboard.png)

The GateBridge DevOps panel above runs on tui4j in production: focusable panels, a selectable table, progress bars, border titles and modal prompts.

## Install

Maven:

```xml
<dependency>
    <groupId>io.github.watashi-00</groupId>
    <artifactId>tui4j</artifactId>
    <version>0.1.0</version>
</dependency>
```

Gradle:

```groovy
implementation "io.github.watashi-00:tui4j:0.1.0"
```

## Quick start

```java
import dev.watashi.tui4j.App;
import dev.watashi.tui4j.Program;
import dev.watashi.tui4j.Step;
import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.view.View;

public final class Counter implements App<Counter.Model> {

    public record Model(int count) {}

    public Step<Model> init() {
        return Step.of(new Model(0));
    }

    public Step<Model> update(Model model, Msg msg) {
        if (msg instanceof KeyMsg k) {
            if (k.is("q", "ctrl+c")) {
                return Step.with(model, Cmd.quit());
            }
            if (k.is("+", "=")) {
                return Step.of(new Model(model.count() + 1));
            }
        }
        return Step.of(model);
    }

    public View view(Model model) {
        return View.text("Count: " + model.count() + "  (+ to increment, q to quit)");
    }

    public static void main(String[] args) {
        Program.start(new Counter());
    }
}
```

## Where to go next

- [Getting started](getting-started.html) builds this app step by step.
- [Concepts](concepts.html) explains the MVI loop, commands and messages.
- [Widgets](widgets.html) covers the composable widget set.
- [Examples](examples.html) shows complete applications.
- The [API reference](https://javadoc.io/doc/io.github.watashi-00/tui4j) has every public type.
