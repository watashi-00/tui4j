package dev.watashi.tui4j;

import org.jline.terminal.Terminal;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Phase 0 smoke test: verifies the build, test runner and JLine dependency.
 */
class BootstrapTest {

    @Test
    void jlineTerminalApiIsOnTheClasspath() {
        assertEquals("org.jline.terminal.Terminal", Terminal.class.getName());
    }
}
