package dev.watashi.tui4j.runtime;

import dev.watashi.tui4j.App;
import dev.watashi.tui4j.NonInteractive;
import dev.watashi.tui4j.Program;
import dev.watashi.tui4j.Step;
import dev.watashi.tui4j.TuiException;
import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.CmdFailedMsg;
import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.msg.NoopMsg;
import dev.watashi.tui4j.msg.QuitMsg;
import dev.watashi.tui4j.msg.TickMsg;
import dev.watashi.tui4j.msg.WindowSizeMsg;
import dev.watashi.tui4j.style.ColorProfile;
import dev.watashi.tui4j.terminal.VirtualTerminal;
import dev.watashi.tui4j.view.View;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventLoopTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(3);

    private record AsyncRun<M>(Thread thread, AtomicReference<M> result, AtomicReference<Throwable> error) {

        void awaitSuccess() throws Exception {
            thread.join(TIMEOUT.toMillis());
            assertFalse(thread.isAlive(), "program did not finish");
            final Throwable failure = error.get();
            if (failure != null) {
                throw new AssertionError("program failed", failure);
            }
            assertNotNull(result.get(), "program returned null result");
        }

        M resultNow() {
            return result.get();
        }
    }

    private static <M> AsyncRun<M> start(final Program<M> program) {
        final AtomicReference<M> result = new AtomicReference<>();
        final AtomicReference<Throwable> error = new AtomicReference<>();
        final Thread thread = new Thread(() -> {
            try {
                result.set(program.run());
            } catch (final Throwable t) {
                error.set(t);
            }
        }, "test-tui");
        thread.start();
        return new AsyncRun<>(thread, result, error);
    }

    private static void quitAndJoin(final AsyncRun<?> run, final VirtualTerminal vt) throws Exception {
        try {
            vt.sendKey("q");
        } catch (final RuntimeException ignored) {
            // The program may already have closed its terminal.
        }
        run.awaitSuccess();
    }

    // ------------------------------------------------------------------
    // Counter application
    // ------------------------------------------------------------------

    private static final class CounterApp implements App<CounterApp.Model> {

        record Model(int count, boolean sawQuit, boolean sawNoop) {
        }

        @Override
        public Step<Model> init() {
            return Step.of(new Model(0, false, false));
        }

        @Override
        public Step<Model> update(final Model model, final Msg msg) {
            if (msg instanceof QuitMsg) {
                return Step.of(new Model(model.count(), true, model.sawNoop()));
            }
            if (msg instanceof NoopMsg) {
                return Step.of(new Model(model.count(), model.sawQuit(), true));
            }
            if (msg instanceof KeyMsg k) {
                if (k.is("q", "ctrl+c")) {
                    return Step.with(model, Cmd.quit());
                }
                if (k.is("+", "=")) {
                    return Step.of(new Model(model.count() + 1, model.sawQuit(), model.sawNoop()));
                }
                if (k.is("-")) {
                    return Step.of(new Model(Math.max(0, model.count() - 1), model.sawQuit(), model.sawNoop()));
                }
            }
            return Step.of(model);
        }

        @Override
        public View view(final Model model) {
            return View.column(
                    View.text("Count: " + model.count()),
                    View.text("+ / - to change \u00b7 q to quit"));
        }
    }

    @Test
    void scriptedInputUpdatesModelRendersFinalFrameAndRestoresTerminal() {
        final VirtualTerminal vt = new VirtualTerminal(80, 24);
        final ManualScheduler scheduler = new ManualScheduler();
        vt.type("++-q");

        final CounterApp.Model result = Program.builder(new CounterApp())
                .terminal(vt)
                .scheduler(scheduler)
                .build()
                .run();

        assertEquals(1, result.count());
        assertFalse(result.sawQuit(), "QuitMsg must never reach update");
        assertFalse(result.sawNoop(), "NoopMsg must never reach update");

        final String raw = vt.output();
        assertTrue(raw.contains("\u001b[?1049h"), "enters alternate screen");
        assertTrue(raw.contains("\u001b[?25l"), "hides cursor");
        assertTrue(raw.contains("\u001b[?2004h"), "enables bracketed paste");
        assertTrue(vt.plainOutput().contains("Count: 0"), "initial frame rendered");
        assertTrue(vt.plainOutput().contains("Count: 1"), "final frame rendered before quit");
        assertTrue(raw.endsWith("\u001b[0m\u001b[?25h\u001b[?1049l"), "restore sequences end the session");
        assertTrue(raw.contains("\u001b[?2004l"), "disables bracketed paste");
        assertFalse(vt.rawMode(), "raw mode restored");
        assertEquals(0, scheduler.pendingCount(), "no timers remain");
    }

    @Test
    void ctrlCIsDeliveredAsKeyAndAppDecides() {
        final VirtualTerminal vt = new VirtualTerminal(40, 8);
        vt.sendKey("ctrl+c");
        final CounterApp.Model result = Program.builder(new CounterApp())
                .terminal(vt).scheduler(new ManualScheduler()).build().run();
        assertEquals(0, result.count());
        assertTrue(vt.output().contains("\u001b[?1049l"));
    }

    @Test
    void initialWindowSizeMessageArrivesBeforeInitCommandResults() {
        record Loaded() implements Msg {
        }
        record Model(String size, List<String> log) {
        }
        final class OrderApp implements App<Model> {
            @Override
            public Step<Model> init() {
                return Step.with(new Model("", List.of()),
                        Cmd.sequence(Cmd.of(Loaded::new), Cmd.quit()));
            }

            @Override
            public Step<Model> update(final Model model, final Msg msg) {
                if (msg instanceof WindowSizeMsg w) {
                    final List<String> log = new ArrayList<>(model.log());
                    log.add("size:" + w.width() + "x" + w.height());
                    return Step.of(new Model(w.width() + "x" + w.height(), List.copyOf(log)));
                }
                if (msg instanceof Loaded) {
                    final List<String> log = new ArrayList<>(model.log());
                    log.add("loaded");
                    return Step.of(new Model(model.size(), List.copyOf(log)));
                }
                return Step.of(model);
            }

            @Override
            public View view(final Model model) {
                return View.text("size=" + model.size() + " log=" + String.join(",", model.log()));
            }
        }

        final VirtualTerminal vt = new VirtualTerminal(40, 8);
        final Model result = Program.builder(new OrderApp())
                .terminal(vt).scheduler(new ManualScheduler()).build().run();

        assertEquals("40x8", result.size());
        assertEquals(List.of("size:40x8", "loaded"), result.log());
        assertTrue(vt.plainOutput().contains("log=size:40x8,loaded"));
    }

    // ------------------------------------------------------------------
    // Initial size, resize, ticks, batch
    // ------------------------------------------------------------------

    private static final class SizeApp implements App<SizeApp.Model> {
        record Model(int columns, int rows) {
        }

        @Override
        public Step<Model> init() {
            return Step.of(new Model(0, 0));
        }

        @Override
        public Step<Model> update(final Model model, final Msg msg) {
            if (msg instanceof WindowSizeMsg w) {
                return Step.of(new Model(w.width(), w.height()));
            }
            if (msg instanceof KeyMsg k && k.is("q")) {
                return Step.with(model, Cmd.quit());
            }
            return Step.of(model);
        }

        @Override
        public View view(final Model model) {
            return View.text("size=" + model.columns() + "x" + model.rows());
        }
    }

    @Test
    void firstFrameAlreadyRendersAtTerminalSize() {
        final List<String> viewedSizes = new ArrayList<>();
        final class FirstFrameApp implements App<SizeApp.Model> {
            @Override
            public Step<SizeApp.Model> init() {
                return Step.with(new SizeApp.Model(80, 24), Cmd.quit());
            }

            @Override
            public Step<SizeApp.Model> update(final SizeApp.Model model, final Msg msg) {
                if (msg instanceof WindowSizeMsg w) {
                    return Step.of(new SizeApp.Model(w.width(), w.height()));
                }
                return Step.of(model);
            }

            @Override
            public View view(final SizeApp.Model model) {
                viewedSizes.add(model.columns() + "x" + model.rows());
                return View.text("size=" + model.columns() + "x" + model.rows());
            }
        }

        final VirtualTerminal vt = new VirtualTerminal(120, 40);
        final SizeApp.Model result = Program.builder(new FirstFrameApp())
                .terminal(vt).scheduler(new ManualScheduler()).build().run();

        assertEquals(new SizeApp.Model(120, 40), result);
        assertFalse(viewedSizes.isEmpty(), "at least one frame rendered");
        assertEquals("120x40", viewedSizes.get(0), "first frame must use the real terminal size");
        assertFalse(viewedSizes.contains("80x24"), "no frame may render at the app default size");
        assertFalse(vt.plainOutput().contains("size=80x24"));
    }

    @Test
    void resizeProducesWindowSizeMessagesAndRedraws() throws Exception {
        final VirtualTerminal vt = new VirtualTerminal(40, 8);
        final AsyncRun<SizeApp.Model> run = start(Program.builder(new SizeApp())
                .terminal(vt).scheduler(new ManualScheduler()).build());

        assertTrue(vt.awaitOutput("size=40x8", TIMEOUT), "initial size should be rendered");
        vt.resize(55, 12);
        assertTrue(vt.awaitOutput("size=55x12", TIMEOUT), "resized frame should be rendered");
        quitAndJoin(run, vt);

        assertEquals(new SizeApp.Model(55, 12), run.resultNow());
        assertFalse(vt.rawMode());
    }

    private static final class ZeroSizeApp implements App<SizeApp.Model> {
        @Override
        public Step<SizeApp.Model> init() {
            return Step.with(new SizeApp.Model(0, 0), Cmd.quit());
        }

        @Override
        public Step<SizeApp.Model> update(final SizeApp.Model model, final Msg msg) {
            if (msg instanceof WindowSizeMsg w) {
                return Step.of(new SizeApp.Model(w.width(), w.height()));
            }
            return Step.of(model);
        }

        @Override
        public View view(final SizeApp.Model model) {
            return View.text("size=" + model.columns() + "x" + model.rows());
        }
    }

    @Test
    void zeroSizedTerminalIsRenderedAsAtLeastOneByOne() {
        final VirtualTerminal vt = new VirtualTerminal(0, 0, ColorProfile.TRUECOLOR, true);
        final SizeApp.Model result = Program.builder(new ZeroSizeApp())
                .terminal(vt).scheduler(new ManualScheduler()).build().run();
        // WindowSizeMsg is processed before QuitMsg, so update sees the clamped size.
        assertEquals(new SizeApp.Model(1, 1), result);
    }

    private static final class TickApp implements App<TickApp.Model> {
        record Model(int ticks) {
        }

        private static final Duration INTERVAL = Duration.ofMillis(100);

        @Override
        public Step<Model> init() {
            return Step.with(new Model(0), Cmd.tick(INTERVAL, "spin"));
        }

        @Override
        public Step<Model> update(final Model model, final Msg msg) {
            if (msg instanceof TickMsg t && t.is("spin")) {
                return Step.with(new Model(model.ticks() + 1), Cmd.tick(INTERVAL, "spin"));
            }
            if (msg instanceof KeyMsg k && k.is("q")) {
                return Step.with(model, Cmd.quit());
            }
            return Step.of(model);
        }

        @Override
        public View view(final Model model) {
            return View.text("ticks=" + model.ticks());
        }
    }

    @Test
    void ticksFireOnManualSchedulerAdvanceAndAreCancelledOnQuit() throws Exception {
        final VirtualTerminal vt = new VirtualTerminal(40, 8);
        final ManualScheduler scheduler = new ManualScheduler();
        final AsyncRun<TickApp.Model> run = start(Program.builder(new TickApp())
                .terminal(vt).scheduler(scheduler).build());

        assertTrue(vt.awaitOutput("ticks=0", TIMEOUT));
        assertEquals(1, scheduler.pendingCount());
        assertEquals(0, scheduler.advance(Duration.ofMillis(99)));
        assertFalse(vt.plainOutput().contains("ticks=1"));
        assertEquals(1, scheduler.advance(Duration.ofMillis(1)));
        assertTrue(vt.awaitOutput("ticks=1", TIMEOUT));
        assertEquals(1, scheduler.advance(Duration.ofMillis(100)));
        assertTrue(vt.awaitOutput("ticks=2", TIMEOUT));
        assertEquals(1, scheduler.pendingCount(), "app rescheduled while running");

        quitAndJoin(run, vt);
        assertEquals(2, run.resultNow().ticks());
        assertEquals(0, scheduler.pendingCount(), "pending tick must be cancelled at quit");
    }

    private static final class BatchApp implements App<BatchApp.Model> {
        record Loaded(String name) implements Msg {
        }

        record Model(List<String> loaded, String error) {
            boolean complete() {
                return loaded.size() >= 2 && error != null;
            }
        }

        @Override
        public Step<Model> init() {
            return Step.with(new Model(List.of(), ""), Cmd.batch(
                    Cmd.of(() -> new Loaded("a")),
                    Cmd.of(() -> new Loaded("b")),
                    Cmd.attempt(() -> {
                        throw new IOException("nope");
                    })));
        }

        @Override
        public Step<Model> update(final Model model, final Msg msg) {
            if (msg instanceof Loaded loaded) {
                final List<String> names = new ArrayList<>(model.loaded());
                names.add(loaded.name());
                names.sort(String::compareTo);
                final Model next = new Model(List.copyOf(names), model.error());
                return next.complete() ? Step.with(next, Cmd.quit()) : Step.of(next);
            }
            if (msg instanceof CmdFailedMsg failed) {
                final Model next = new Model(model.loaded(), String.valueOf(failed.error().getMessage()));
                return next.complete() ? Step.with(next, Cmd.quit()) : Step.of(next);
            }
            if (msg instanceof KeyMsg k && k.is("q")) {
                return Step.with(model, Cmd.quit());
            }
            return Step.of(model);
        }

        @Override
        public View view(final Model model) {
            return View.text("loaded=" + model.loaded() + " error=" + model.error());
        }
    }

    @Test
    void batchDeliversConcurrentResultsAndFailuresToUpdate() {
        final VirtualTerminal vt = new VirtualTerminal(60, 8);
        final BatchApp.Model result = Program.builder(new BatchApp())
                .terminal(vt).scheduler(new ManualScheduler()).build().run();

        assertEquals(List.of("a", "b"), result.loaded());
        assertEquals("nope", result.error());
        assertTrue(vt.plainOutput().contains("loaded=[a, b] error=nope"));
        assertTrue(vt.output().endsWith("\u001b[0m\u001b[?25h\u001b[?1049l"));
    }

    private static final class NoopFilterApp implements App<NoopFilterApp.Model> {
        record Finish() implements Msg {
        }

        record Model(boolean sawNoop, boolean sawQuit) {
        }

        @Override
        public Step<Model> init() {
            return Step.with(new Model(false, false),
                    Cmd.sequence(Cmd.of(() -> null), Cmd.of(Finish::new)));
        }

        @Override
        public Step<Model> update(final Model model, final Msg msg) {
            if (msg instanceof NoopMsg) {
                return Step.of(new Model(true, model.sawQuit()));
            }
            if (msg instanceof QuitMsg) {
                return Step.of(new Model(model.sawNoop(), true));
            }
            if (msg instanceof Finish) {
                return Step.with(model, Cmd.quit());
            }
            return Step.of(model);
        }

        @Override
        public View view(final Model model) {
            return View.text("filtering");
        }
    }

    @Test
    void noopAndQuitMessagesAreNeverDeliveredToUpdate() {
        final VirtualTerminal vt = new VirtualTerminal(30, 5);
        final NoopFilterApp.Model result = Program.builder(new NoopFilterApp())
                .terminal(vt).scheduler(new ManualScheduler()).build().run();
        assertFalse(result.sawNoop());
        assertFalse(result.sawQuit());
        assertTrue(vt.plainOutput().contains("filtering"));
    }

    // ------------------------------------------------------------------
    // Options, EOF, non-interactive
    // ------------------------------------------------------------------

    @Test
    void optionsControlSequences() {
        final VirtualTerminal vt = new VirtualTerminal(50, 10);
        vt.sendKey("q");
        Program.builder(new CounterApp())
                .terminal(vt)
                .scheduler(new ManualScheduler())
                .altScreen(false)
                .mouse(true)
                .title("My\u0007App")
                .disableBracketedPaste(true)
                .build()
                .run();

        final String raw = vt.output();
        assertFalse(raw.contains("\u001b[?1049h"), "no alternate screen on");
        assertFalse(raw.contains("\u001b[?1049l"), "no alternate screen off");
        assertTrue(raw.contains("\u001b[?1000h\u001b[?1006h"), "mouse on");
        assertTrue(raw.contains("\u001b[?1000l\u001b[?1006l"), "mouse off");
        assertFalse(raw.contains("\u001b[?2004h"), "paste not enabled");
        assertFalse(raw.contains("\u001b[?2004l"), "paste not disabled because never enabled");
        assertTrue(raw.contains("\u001b]2;My App\u001b\\"), "title with control characters sanitized");
        assertTrue(raw.contains("\u001b[?25l"));
        assertTrue(raw.contains("\u001b[?25h"));
        assertTrue(raw.contains("Count: 0"));
        assertFalse(vt.rawMode());
    }

    @Test
    void stdinEofEndsTheProgram() {
        final VirtualTerminal vt = new VirtualTerminal(40, 8);
        vt.sendEof();
        final CounterApp.Model result = Program.builder(new CounterApp())
                .terminal(vt).scheduler(new ManualScheduler()).build().run();
        assertEquals(0, result.count());
        assertTrue(vt.plainOutput().contains("Count: 0"));
        assertFalse(vt.rawMode());
    }

    @Test
    void nonInteractivePrintRunsInitPrintsPlainViewAndSkipsCommands() {
        final VirtualTerminal vt = new VirtualTerminal(80, 24, ColorProfile.TRUECOLOR, false);
        final AtomicBoolean commandRan = new AtomicBoolean();
        final App<String> app = new App<>() {
            @Override
            public Step<String> init() {
                return Step.with("model", Cmd.run(() -> commandRan.set(true)));
            }

            @Override
            public Step<String> update(final String model, final Msg msg) {
                throw new AssertionError("update must not run non-interactively");
            }

            @Override
            public View view(final String model) {
                return View.text("plain output\nsecond line");
            }
        };

        final String result = Program.builder(app).terminal(vt).scheduler(new ManualScheduler()).build().run();

        assertEquals("model", result);
        assertEquals("plain output\nsecond line\n", vt.output());
        assertFalse(commandRan.get(), "init command must not run in PRINT mode");
        assertFalse(vt.rawMode());
    }

    @Test
    void nonInteractiveFailThrowsBeforeInit() {
        final VirtualTerminal vt = new VirtualTerminal(80, 24, ColorProfile.TRUECOLOR, false);
        final AtomicBoolean initCalled = new AtomicBoolean();
        final App<String> app = new App<>() {
            @Override
            public Step<String> init() {
                initCalled.set(true);
                return Step.of("never");
            }

            @Override
            public Step<String> update(final String model, final Msg msg) {
                return Step.of(model);
            }

            @Override
            public View view(final String model) {
                return View.text("never");
            }
        };

        final TuiException error = assertThrows(TuiException.class, () -> Program.builder(app)
                .terminal(vt)
                .scheduler(new ManualScheduler())
                .nonInteractive(NonInteractive.FAIL)
                .build()
                .run());
        assertEquals("stdin/stdout is not a terminal", error.getMessage());
        assertFalse(initCalled.get());
        assertEquals("", vt.output());
    }

    // ------------------------------------------------------------------
    // Failures restore the terminal
    // ------------------------------------------------------------------

    private static void assertRestored(final VirtualTerminal vt, final TuiException error) {
        final String raw = vt.output();
        assertTrue(raw.contains("\u001b[?2004l"), "paste disabled");
        assertTrue(raw.contains("\u001b[0m"), "style reset");
        assertTrue(raw.contains("\u001b[?25h"), "cursor shown");
        assertTrue(raw.contains("\u001b[?1049l"), "alternate screen left");
        assertFalse(vt.rawMode(), "raw mode restored");
    }

    @Test
    void updateExceptionRestoresTerminalAndWrapsInTuiException() {
        final VirtualTerminal vt = new VirtualTerminal(40, 8);
        vt.type("x");
        final App<String> app = new App<>() {
            @Override
            public Step<String> init() {
                return Step.of("m");
            }

            @Override
            public Step<String> update(final String model, final Msg msg) {
                throw new IllegalStateException("kaboom");
            }

            @Override
            public View view(final String model) {
                return View.text("ok");
            }
        };

        final TuiException error = assertThrows(TuiException.class, () -> Program.builder(app)
                .terminal(vt).scheduler(new ManualScheduler()).build().run());

        assertEquals("update failed: kaboom", error.getMessage());
        assertInstanceOf(IllegalStateException.class, error.getCause());
        assertNotNull(error.getCause());
        assertRestored(vt, error);
    }

    @Test
    void viewExceptionRestoresTerminalAndWrapsInTuiException() {
        final VirtualTerminal vt = new VirtualTerminal(40, 8);
        final App<String> app = new App<>() {
            @Override
            public Step<String> init() {
                return Step.of("m");
            }

            @Override
            public Step<String> update(final String model, final Msg msg) {
                return Step.of(model);
            }

            @Override
            public View view(final String model) {
                throw new IllegalArgumentException("bad view");
            }
        };

        final TuiException error = assertThrows(TuiException.class, () -> Program.builder(app)
                .terminal(vt).scheduler(new ManualScheduler()).build().run());

        assertEquals("view failed: bad view", error.getMessage());
        assertInstanceOf(IllegalArgumentException.class, error.getCause());
        assertNotNull(error.getCause());
        assertRestored(vt, error);
    }

    @Test
    void initExceptionIsWrappedAndTerminalIsClosed() {
        final VirtualTerminal vt = new VirtualTerminal(40, 8);
        final App<String> app = new App<>() {
            @Override
            public Step<String> init() {
                throw new IllegalStateException("bad init");
            }

            @Override
            public Step<String> update(final String model, final Msg msg) {
                return Step.of(model);
            }

            @Override
            public View view(final String model) {
                return View.text("never");
            }
        };

        final TuiException error = assertThrows(TuiException.class, () -> Program.builder(app)
                .terminal(vt).scheduler(new ManualScheduler()).build().run());

        assertEquals("init failed: bad init", error.getMessage());
        assertInstanceOf(IllegalStateException.class, error.getCause());
        assertFalse(vt.rawMode());
        assertEquals("", vt.output());
    }

    @Test
    void nullInitStepOrViewIsReportedAsTuiException() {
        final VirtualTerminal vt = new VirtualTerminal(40, 8);
        final App<String> nullInit = new App<>() {
            @Override
            public Step<String> init() {
                return null;
            }

            @Override
            public Step<String> update(final String model, final Msg msg) {
                return Step.of(model);
            }

            @Override
            public View view(final String model) {
                return View.text("never");
            }
        };
        final TuiException initError = assertThrows(TuiException.class, () -> Program.builder(nullInit)
                .terminal(vt).scheduler(new ManualScheduler()).build().run());
        assertEquals("init returned null", initError.getMessage());

        final App<String> nullView = new App<>() {
            @Override
            public Step<String> init() {
                return Step.of("m");
            }

            @Override
            public Step<String> update(final String model, final Msg msg) {
                return Step.of(model);
            }

            @Override
            public View view(final String model) {
                return null;
            }
        };
        final VirtualTerminal vt2 = new VirtualTerminal(40, 8);
        final TuiException viewError = assertThrows(TuiException.class, () -> Program.builder(nullView)
                .terminal(vt2).scheduler(new ManualScheduler()).build().run());
        assertEquals("view returned null", viewError.getMessage());
        assertRestored(vt2, viewError);
    }

    @Test
    void programSendDeliversExternalMessages() throws Exception {
        record External(String text) implements Msg {}
        final App<List<String>> app = new App<>() {
            @Override
            public Step<List<String>> init() {
                return Step.of(List.of());
            }

            @Override
            public Step<List<String>> update(final List<String> model, final Msg msg) {
                if (msg instanceof External e) {
                    final List<String> next = new ArrayList<>(model);
                    next.add(e.text());
                    return Step.of(List.copyOf(next));
                }
                if (msg instanceof KeyMsg k && k.is("q")) {
                    return Step.with(model, Cmd.quit());
                }
                return Step.of(model);
            }

            @Override
            public View view(final List<String> model) {
                return View.text(String.join(",", model));
            }
        };
        final VirtualTerminal vt = new VirtualTerminal(40, 8);
        final Program<List<String>> program = Program.builder(app)
                .terminal(vt).scheduler(new ManualScheduler()).build();
        program.send(new External("before"));
        final AsyncRun<List<String>> run = start(program);
        program.send(new External("during"));
        vt.awaitOutput("before,during", TIMEOUT);
        quitAndJoin(run, vt);
        assertEquals(List.of("before", "during"), run.resultNow());
    }

    @Test
    void tinyAndHugeTerminalsRenderWithoutCrashing() {
        for (final int[] size : new int[][]{{20, 5}, {300, 100}, {1, 1}}) {
            final VirtualTerminal vt = new VirtualTerminal(size[0], size[1]);
            vt.type("q");
            final SizeApp.Model result = Program.builder(new SizeApp())
                    .terminal(vt).scheduler(new ManualScheduler()).build().run();
            assertEquals(new SizeApp.Model(size[0], size[1]), result);
            assertFalse(vt.rawMode());
        }
    }

    @Test
    void rapidKeyInputIsFullyProcessed() {
        final VirtualTerminal vt = new VirtualTerminal(40, 8);
        vt.type("+".repeat(500) + "q");
        final CounterApp.Model result = Program.builder(new CounterApp())
                .terminal(vt).scheduler(new ManualScheduler()).build().run();
        assertEquals(500, result.count());
    }

    @Test
    void externalSendFromManyThreadsDeliversEveryMessage() throws Exception {
        record External(int id) implements Msg {}
        final App<Integer> app = new App<>() {
            @Override
            public Step<Integer> init() {
                return Step.of(0);
            }

            @Override
            public Step<Integer> update(final Integer model, final Msg msg) {
                if (msg instanceof External) {
                    return Step.of(model + 1);
                }
                if (msg instanceof KeyMsg k && k.is("q")) {
                    return Step.with(model, Cmd.quit());
                }
                return Step.of(model);
            }

            @Override
            public View view(final Integer model) {
                return View.text("count=" + model);
            }
        };
        final VirtualTerminal vt = new VirtualTerminal(40, 8);
        final Program<Integer> program = Program.builder(app)
                .terminal(vt).scheduler(new ManualScheduler()).build();
        final AsyncRun<Integer> run = start(program);
        final int threads = 8;
        final int perThread = 250;
        final Thread[] senders = new Thread[threads];
        for (int t = 0; t < threads; t++) {
            final int base = t * perThread;
            senders[t] = new Thread(() -> {
                for (int i = 0; i < perThread; i++) {
                    program.send(new External(base + i));
                }
            });
            senders[t].start();
        }
        for (final Thread sender : senders) {
            sender.join(TIMEOUT.toMillis());
        }
        assertTrue(vt.awaitOutput("count=" + (threads * perThread), TIMEOUT),
                "all externally sent messages delivered");
        quitAndJoin(run, vt);
        assertEquals(threads * perThread, run.resultNow());
    }
}
