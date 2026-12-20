package dev.watashi.tui4j.examples.sysmon;

import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.TickMsg;
import dev.watashi.tui4j.msg.WindowSizeMsg;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SysMonTest {

    @Test
    void initSamplesRealMetricsAndTickResamples() {
        final SysMon app = new SysMon();
        final SysMon.Model model = app.init().model();
        assertTrue(model.memTotal() > 0);
        assertTrue(model.diskTotal() > 0);
        assertEquals(1, model.history().size());
        final SysMon.Model next = app.update(model, new TickMsg("sysmon")).model();
        assertEquals(2, next.history().size());
    }

    @Test
    void selectionWrapsAndResizeApplies() {
        final SysMon app = new SysMon();
        SysMon.Model model = app.init().model();
        model = app.update(model, new WindowSizeMsg(100, 30)).model();
        assertEquals(100, model.width());
        if (!model.processes().isEmpty()) {
            final SysMon.Model up = app.update(model, KeyMsg.of("up")).model();
            assertEquals(model.processes().size() - 1, up.selected());
            final SysMon.Model down = app.update(up, KeyMsg.of("down")).model();
            assertEquals(0, down.selected());
        }
        assertTrue(app.view(model).plain().contains("Resources"));
        assertTrue(app.view(model).plain().contains("Processes by CPU time"));
    }
}
