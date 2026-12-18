package dev.watashi.tui4j.examples.spinner;

import dev.watashi.tui4j.App;
import dev.watashi.tui4j.Program;
import dev.watashi.tui4j.Step;
import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.msg.TickMsg;
import dev.watashi.tui4j.style.Border;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.theme.Theme;
import dev.watashi.tui4j.view.View;
import dev.watashi.tui4j.widget.Help;
import dev.watashi.tui4j.widget.ProgressBar;
import dev.watashi.tui4j.widget.Spinner;

import java.time.Duration;

/**
 * Spinner and progress bar driven by a single rescheduled tick.
 */
public final class SpinnerDemo implements App<SpinnerDemo.Model> {

    private static final String TICK_TAG = "spinner-demo";
    private static final Duration FRAME = Duration.ofMillis(80);
    private static final double STEP = 0.03;

    /**
     * Demo model.
     *
     * @param spinner  spinner state
     * @param bar      progress bar state
     * @param finished whether the simulated job completed
     * @param paused   whether ticking is paused
     */
    public record Model(Spinner.State spinner, ProgressBar.State bar, boolean finished, boolean paused) {
    }

    @Override
    public Step<Model> init() {
        final Model model = initial();
        return Step.with(model, nextTick());
    }

    @Override
    public Step<Model> update(final Model model, final Msg msg) {
        if (msg instanceof KeyMsg key) {
            if (key.is("q", "ctrl+c")) {
                return Step.with(model, Cmd.quit());
            }
            if (key.is("r")) {
                final Model fresh = initial();
                return Step.with(fresh, nextTick());
            }
            if (key.is(" ") && !model.finished()) {
                final Model next = new Model(model.spinner(), model.bar(), false, !model.paused());
                return next.paused() ? Step.of(next) : Step.with(next, nextTick());
            }
        }
        if (msg instanceof TickMsg tick && tick.is(TICK_TAG) && !model.paused() && !model.finished()) {
            final double percent = Math.min(1.0, model.bar().percent() + STEP);
            final boolean finished = percent >= 1.0;
            final Model next = new Model(model.spinner().advance(), model.bar().withPercent(percent),
                    finished, false);
            return finished ? Step.of(next) : Step.with(next, nextTick());
        }
        return Step.of(model);
    }

    @Override
    public View view(final Model model) {
        final Theme theme = Theme.dark();
        final Spinner.State spinner = model.spinner().withStyle(Style.of().bold().fg(theme.brand()));
        final String status = model.finished() ? "Done" : model.paused() ? "Paused" : "Working";

        final View statusLine = View.row(
                Spinner.view(spinner),
                View.text(" " + status + " ").style(Style.of().fg(model.finished() ? theme.success() : theme.text())),
                View.text("(" + Math.round(model.bar().percent() * 100.0) + "%)").style(Style.of().faint()));
        final View body = View.column(
                View.text(" tui4j / spinner ").style(Style.of().bold().fg(theme.brand())),
                View.text(""),
                statusLine,
                View.text(""),
                ProgressBar.view(model.bar().withWidth(40).withColors(theme.brand(), theme.accent())),
                View.text(""),
                Help.view(Help.State.of(
                        new Help.Binding("space", "pause"),
                        new Help.Binding("r", "restart"),
                        new Help.Binding("q", "quit"))));
        return body.style(Style.of()
                .border(Border.ROUNDED, theme.border())
                .padding(1, 2));
    }

    private static Model initial() {
        return new Model(
                Spinner.State.of(Spinner.DOTS).withTag(TICK_TAG).withInterval(FRAME),
                ProgressBar.State.of(0.0).withWidth(40),
                false,
                false);
    }

    private static Cmd nextTick() {
        return Cmd.tick(FRAME, TICK_TAG);
    }

    public static void main(final String[] args) {
        Program.<Model>builder(new SpinnerDemo()).title("tui4j spinner").build().run();
    }
}
