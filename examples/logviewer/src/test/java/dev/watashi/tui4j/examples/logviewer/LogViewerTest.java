package dev.watashi.tui4j.examples.logviewer;

import dev.watashi.tui4j.msg.KeyMsg;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogViewerTest {

    @Test
    void levelTabFiltersEntries() {
        final LogViewer app = new LogViewer();
        LogViewer.Model model = app.init().model();
        final int all = model.filtered().size();
        for (int i = 0; i < 3; i++) {
            model = app.update(model, KeyMsg.of("tab")).model();
        }
        assertTrue(model.filtered().size() < all);
        assertTrue(model.filtered().stream().allMatch(e -> e.level().equals("ERROR")));
    }

    @Test
    void searchFiltersAndDetailOpens() {
        final LogViewer app = new LogViewer();
        LogViewer.Model model = app.init().model();
        model = app.update(model, KeyMsg.rune("/")).model();
        assertTrue(model.searching());
        for (final char c : "cache".toCharArray()) {
            model = app.update(model, KeyMsg.rune(Character.toString(c))).model();
        }
        assertFalse(model.filtered().isEmpty());
        assertTrue(model.filtered().stream()
                .allMatch(e -> e.line().toLowerCase().contains("cache")));
        model = app.update(model, KeyMsg.of("esc")).model();
        assertFalse(model.searching());
        model = app.update(model, KeyMsg.of("enter")).model();
        assertTrue(model.detail());
        assertTrue(app.view(model).plain().contains("Log entry"));
        model = app.update(model, KeyMsg.of("esc")).model();
        assertFalse(model.detail());
        assertEquals(0, model.selected());
    }
}
