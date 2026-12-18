package dev.watashi.tui4j.examples.filebrowser;

import dev.watashi.tui4j.Program;
import dev.watashi.tui4j.runtime.ManualScheduler;
import dev.watashi.tui4j.terminal.VirtualTerminal;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileBrowserTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);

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
        final Thread thread = Thread.ofVirtual().name("filebrowser-test").start(() -> {
            try {
                result.set(program.run());
            } catch (final Throwable t) {
                error.set(t);
            }
        });
        return new Run<>(thread, result, error);
    }

    @Test
    void directoryLoadAndEndKeyPreviewUseCommands() throws Exception {
        final Path moduleDir = Path.of("pom.xml").toAbsolutePath().normalize().getParent();
        final VirtualTerminal terminal = new VirtualTerminal(110, 32);
        final Run<FileBrowser.Model> run = start(Program.builder(new FileBrowser())
                .terminal(terminal)
                .scheduler(new ManualScheduler())
                .build());

        assertTrue(terminal.awaitOutput("pom.xml", TIMEOUT), "directory listing loaded");
        terminal.sendKey("end");
        assertTrue(terminal.awaitOutput("example-filebrowser", TIMEOUT), "pom.xml preview loaded");
        terminal.sendKey("q");

        final FileBrowser.Model result = run.await();
        assertEquals(moduleDir, result.dir());
        assertNotNull(result.previewPath(), "a file is selected after End");
        assertEquals("pom.xml", result.previewPath().getFileName().toString());
        assertFalse(result.preview().lines().isEmpty());
        assertFalse(terminal.rawMode(), "terminal restored");
    }
}
