package dev.watashi.tui4j.examples.todo;

import dev.watashi.tui4j.Program;
import dev.watashi.tui4j.Step;
import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.runtime.ManualScheduler;
import dev.watashi.tui4j.terminal.VirtualTerminal;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TodoAppTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(3);

    private record Run<M>(Thread thread, AtomicReference<M> result, AtomicReference<Throwable> error) {

        M await() throws Exception {
            thread.join(TIMEOUT.toMillis());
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
        final Thread thread = new Thread(() -> {
            try {
                result.set(program.run());
            } catch (final Throwable t) {
                error.set(t);
            }
        });
        thread.start();
        return new Run<>(thread, result, error);
    }

    private static TodoApp.Model type(final TodoApp app, TodoApp.Model model, final String text) {
        TodoApp.Model current = model;
        for (int i = 0; i < text.length(); i++) {
            current = app.update(current, KeyMsg.rune(text.substring(i, i + 1))).model();
        }
        return current;
    }

    @Test
    void escapeReturnsToEditingAndDeleteRemovesTheSelection() {
        final TodoApp app = new TodoApp();
        TodoApp.Model model = app.init().model();

        model = type(app, model, "milk");
        model = app.update(model, KeyMsg.of("enter")).model();
        assertEquals(List.of("milk"), model.list().items());
        assertEquals("", model.input().value());
        assertTrue(model.editing());

        model = type(app, model, "eggs");
        model = app.update(model, KeyMsg.of("tab")).model();
        assertFalse(model.editing());
        assertFalse(model.input().focused());

        final Step<TodoApp.Model> escaped = app.update(model, KeyMsg.of("esc"));
        model = escaped.model();
        assertTrue(model.editing(), "esc (the canonical key name) returns to editing");
        assertTrue(model.input().focused());
        assertEquals("eggs", model.input().value(), "unsubmitted text is preserved");

        model = app.update(model, KeyMsg.of("enter")).model();
        assertEquals(List.of("milk", "eggs"), model.list().items());
        model = app.update(model, KeyMsg.of("tab")).model();
        model = app.update(model, KeyMsg.of("d")).model();
        assertEquals(List.of("eggs"), model.list().items());

        final Step<TodoApp.Model> quit = app.update(model, KeyMsg.of("q"));
        assertInstanceOf(Cmd.Quit.class, quit.cmd());
    }

    @Test
    void keyboardFlowAddsItemsAndQuitsFromBrowsing() throws Exception {
        final VirtualTerminal terminal = new VirtualTerminal(90, 24);
        final Run<TodoApp.Model> run = start(Program.builder(new TodoApp())
                .terminal(terminal)
                .scheduler(new ManualScheduler())
                .build());

        assertTrue(terminal.awaitOutput("tui4j / todo", TIMEOUT), "initial frame");
        terminal.type("milk");
        terminal.sendKey("enter");
        terminal.type("eggs");
        terminal.sendKey("enter");
        terminal.type("later");
        terminal.sendKey("tab");
        assertTrue(terminal.awaitOutput("delete", TIMEOUT), "browsing help visible");
        terminal.sendKey("q");

        final TodoApp.Model result = run.await();
        assertEquals(List.of("milk", "eggs"), result.list().items());
        assertEquals("later", result.input().value());
        assertFalse(result.editing());
    }
}
