package dev.watashi.tui4j.examples.dashboard;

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

class DashboardTest {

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
        final Thread thread = Thread.ofVirtual().name("dashboard-test").start(() -> {
            try {
                result.set(program.run());
            } catch (final Throwable t) {
                error.set(t);
            }
        });
        return new Run<>(thread, result, error);
    }

    @Test
    void modalAndTabsFollowCanonicalKeyNames() {
        final Dashboard app = new Dashboard();
        Dashboard.Model model = app.init().model();

        model = app.update(model, KeyMsg.of("m")).model();
        assertTrue(model.modal());
        model = app.update(model, KeyMsg.rune("2")).model();
        assertEquals(0, model.tabs().activeIndex(), "tabs ignore input while the modal is open");
        model = app.update(model, KeyMsg.of("esc")).model();
        assertFalse(model.modal(), "esc closes the modal");

        model = app.update(model, KeyMsg.rune("3")).model();
        assertEquals(2, model.tabs().activeIndex(), "3 jumps to the third tab");
        model = app.update(model, KeyMsg.of("pgdown")).model();
        assertEquals(10, model.log().yOffset(), "page down reaches the decoder's pgdown key");

        final Step<Dashboard.Model> ticked = app.update(model, new TickMsg("dashboard"));
        assertEquals(model.frame() + 1, ticked.model().frame());
        assertInstanceOf(Cmd.Tick.class, ticked.cmd());
    }

    @Test
    void tickAnimatesTheDashboardAndTabKeysSwitchViews() throws Exception {
        final VirtualTerminal terminal = new VirtualTerminal(100, 32);
        final ManualScheduler scheduler = new ManualScheduler();
        final Run<Dashboard.Model> run = start(Program.builder(new Dashboard())
                .terminal(terminal)
                .scheduler(scheduler)
                .build());

        assertTrue(terminal.awaitOutput("frame 0", TIMEOUT), "initial frame");
        assertEquals(1, scheduler.pendingCount(), "one animation tick scheduled");
        assertEquals(1, scheduler.advance(Duration.ofMillis(120)));
        assertTrue(terminal.awaitOutput("frame 1", TIMEOUT), "tick advanced the frame");
        assertEquals(1, scheduler.pendingCount(), "update rescheduled the tick");

        terminal.sendKey("3");
        assertTrue(terminal.awaitOutput("Application log", TIMEOUT), "logs tab rendered");
        terminal.sendKey("q");

        final Dashboard.Model result = run.await();
        assertEquals(1, result.frame());
        assertEquals(2, result.tabs().activeIndex());
        assertFalse(result.modal());
        assertEquals(0, scheduler.pendingCount(), "quit cancels the pending tick");
    }
}
