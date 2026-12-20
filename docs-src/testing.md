# Testing

Terminal UIs are usually untestable because time, input and rendering are tangled together. In tui4j they are separate, so tests are deterministic: no sleeps, no pseudo-terminal, no flakiness.

## Test update directly

`update` is a pure function. Most behavior is covered by feeding messages and asserting the next model.

```java
Counter app = new Counter();
Step<Model> step = app.update(new Model(0), KeyMsg.of("+"));
assertEquals(1, step.model().count());
```

## Test the view as text

`view.plain()` returns the rendered text without styles. Assert on what the user reads.

```java
String screen = app.view(new Model(3)).plain();
assertTrue(screen.contains("Count: 3"));
```

## VirtualTerminal and ManualScheduler

For full-program tests, inject a `VirtualTerminal` and a `ManualScheduler` through the builder. The virtual terminal captures output at a fixed size and color profile; the manual scheduler only runs timers when you advance it.

```java
ManualScheduler scheduler = new ManualScheduler();
Program<Model> program = Program.<Model>builder(new Counter())
        .terminal(new VirtualTerminal(80, 24))
        .scheduler(scheduler)
        .build();
```

`ManualScheduler.advance(Duration)` fires due tasks synchronously and `pendingCount()` tells you what is scheduled. A spinner test advances 100 milliseconds and asserts the next frame, in microseconds of wall time.

## What to cover

- Key handling for every screen, including quit from every state.
- Resize: feed `WindowSizeMsg` at large, standard and tiny sizes and assert the layout does not throw or overflow.
- External events: call the same message records your `Program.send` producers send.
- Command results: deliver the success and `CmdFailedMsg` variants to `update`.
