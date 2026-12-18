package dev.watashi.tui4j.examples.counter;

import dev.watashi.tui4j.Program;
import dev.watashi.tui4j.runtime.ManualScheduler;
import dev.watashi.tui4j.terminal.VirtualTerminal;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CounterTest {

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
        final Thread thread = Thread.ofVirtual().name("counter-test").start(() -> {
            try {
                result.set(program.run());
            } catch (final Throwable t) {
                error.set(t);
            }
        });
        return new Run<>(thread, result, error);
    }

    @Test
    void plusMinusAndQuitKeysDriveTheCounter() throws Exception {
        final VirtualTerminal terminal = new VirtualTerminal(80, 24);
        final Run<Counter.Model> run = start(Program.builder(new Counter())
                .terminal(terminal)
                .scheduler(new ManualScheduler())
                .build());

        assertTrue(terminal.awaitOutput("Count: 0", TIMEOUT), "initial frame");
        terminal.sendKey("+");
        assertTrue(terminal.awaitOutput("Count: 1", TIMEOUT), "increment");
        terminal.sendKey("=");
        assertTrue(terminal.awaitOutput("Count: 2", TIMEOUT), "alias for plus");
        terminal.clearOutput();
        terminal.sendKey("-");
        assertTrue(terminal.awaitOutput("Count: 1", TIMEOUT), "decrement");
        terminal.sendKey("q");

        assertEquals(1, run.await().count());
        assertFalse(terminal.rawMode(), "terminal restored");
    }
}
