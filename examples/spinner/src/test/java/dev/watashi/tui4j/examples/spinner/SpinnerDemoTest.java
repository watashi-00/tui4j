package dev.watashi.tui4j.examples.spinner;

import dev.watashi.tui4j.Program;
import dev.watashi.tui4j.Step;
import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.TickMsg;
import dev.watashi.tui4j.runtime.ManualScheduler;
import dev.watashi.tui4j.terminal.VirtualTerminal;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpinnerDemoTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(3);

    private record Run<M>(Thread thread, AtomicReference<M> result, AtomicReference<Throwable> error) {

        M await() throws Exception {
            thread.join(TIMEOUT);
            assertFalse(thread.isAlive(), "program did not finish");
            if (error.get() != null) {
                throw new AssertionError("program failed", error.get());
            }
            return result.get();
        }
    }

    private static <M> Run<M> start(final Program<M> program) {
        final AtomicReference<M> result = new AtomicReference<>();
        final AtomicReference<Throwable> error = new AtomicReference<>();
        final Thread thread = Thread.ofVirtual().name("spinner-test").start(() -> {
            try {
                result.set(program.run());
            } catch (final Throwable t) {
                error.set(t);
            }
        });
        return new Run<>(thread, result, error);
    }

    @Test
    void tickAdvancesProgressAndPauseStopsTheTickChain() throws Exception {
        final VirtualTerminal terminal = new VirtualTerminal(90, 24);
        final ManualScheduler scheduler = new ManualScheduler();
        final Run<SpinnerDemo.Model> run = start(Program.builder(new SpinnerDemo())
                .terminal(terminal)
                .scheduler(scheduler)
                .build());

        assertTrue(terminal.awaitOutput("Working", TIMEOUT),
                "initial frame: " + terminal.plainOutput());
        assertTrue(terminal.awaitOutput("(0%)", TIMEOUT), "initial percentage");
        assertEquals(1, scheduler.pendingCount(), "one tick scheduled");
        assertEquals(1, scheduler.advance(Duration.ofMillis(80)), "tick fires at 80 ms");
        assertTrue(terminal.awaitOutput("(3%)", TIMEOUT), "progress advanced");

        terminal.clearOutput();
        terminal.sendKey("space");
        assertTrue(terminal.awaitOutput("Paused", TIMEOUT), "paused frame");
        assertTrue(terminal.awaitOutput("(3%)", TIMEOUT), "paused percentage");
        assertEquals(1, scheduler.pendingCount(), "the already scheduled tick is still in flight");
        assertEquals(1, scheduler.advance(Duration.ofMillis(80)), "the in-flight tick fires once");
        assertTrue(terminal.awaitOutput("Paused", TIMEOUT), "paused frame after in-flight tick");
        assertEquals(0, scheduler.pendingCount(), "a paused app does not reschedule");
        assertEquals(0, scheduler.advance(Duration.ofMillis(500)), "no further ticks while paused");

        terminal.clearOutput();
        terminal.sendKey("space");
        assertTrue(terminal.awaitOutput("Working", TIMEOUT), "resumed frame");
        assertTrue(terminal.awaitOutput("(3%)", TIMEOUT), "resumed percentage");
        assertEquals(1, scheduler.pendingCount(), "resume schedules the tick");
        assertEquals(1, scheduler.advance(Duration.ofMillis(80)), "tick fires after resume");
        assertTrue(terminal.awaitOutput("(6%)", TIMEOUT), "progress advanced again");

        terminal.sendKey("q");
        final SpinnerDemo.Model result = run.await();
        assertEquals(0.06, result.bar().percent(), 1e-9);
        assertFalse(result.paused());
        assertEquals(0, scheduler.pendingCount(), "quit cancels the pending tick");
    }

    @Test
    void pauseResumeAndRestartAreHandledByUpdate() {
        final SpinnerDemo app = new SpinnerDemo();
        SpinnerDemo.Model model = app.init().model();
        assertEquals(0.0, model.bar().percent(), 1e-9);

        final Step<SpinnerDemo.Model> paused = app.update(model, KeyMsg.of(" "));
        assertTrue(paused.model().paused());
        assertInstanceOf(Cmd.None.class, paused.cmd());

        final Step<SpinnerDemo.Model> ticked = app.update(app.init().model(), new TickMsg("spinner-demo"));
        assertEquals(0.03, ticked.model().bar().percent(), 1e-9);
        assertInstanceOf(Cmd.Tick.class, ticked.cmd());

        final Step<SpinnerDemo.Model> restarted = app.update(ticked.model(), KeyMsg.of("r"));
        assertEquals(0.0, restarted.model().bar().percent(), 1e-9);
        assertFalse(restarted.model().finished());
        assertInstanceOf(Cmd.Tick.class, restarted.cmd());
    }
}
