package dev.watashi.tui4j.examples.counter;

import dev.watashi.tui4j.App;
import dev.watashi.tui4j.Program;
import dev.watashi.tui4j.Step;
import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.style.Border;
import dev.watashi.tui4j.style.Style;
import dev.watashi.tui4j.theme.Theme;
import dev.watashi.tui4j.view.View;
import dev.watashi.tui4j.widget.Help;

/**
 * The smallest useful tui4j app: a counter with two keys and a quit key.
 */
public final class Counter implements App<Counter.Model> {

    /**
     * Counter model.
     *
     * @param count current count
     */
    public record Model(int count) {
    }

    @Override
    public Step<Model> init() {
        return Step.of(new Model(0));
    }

    @Override
    public Step<Model> update(final Model model, final Msg msg) {
        if (msg instanceof KeyMsg k) {
            if (k.is("q", "ctrl+c")) {
                return Step.with(model, Cmd.quit());
            }
            if (k.is("+", "=")) {
                return Step.of(new Model(model.count() + 1));
            }
            if (k.is("-", "_")) {
                return Step.of(new Model(Math.max(0, model.count() - 1)));
            }
        }
        return Step.of(model);
    }

    @Override
    public View view(final Model model) {
        final Theme theme = Theme.dark();
        final View body = View.column(
                View.text(" tui4j / counter ").style(Style.of().bold().fg(theme.brand())),
                View.text(""),
                View.text("Count: " + model.count()).style(Style.of().bold().fg(theme.text())),
                View.text(""),
                Help.view(Help.State.of(
                        new Help.Binding("+/-", "change"),
                        new Help.Binding("q", "quit"))));
        return body.style(Style.of()
                .border(Border.ROUNDED, theme.border())
                .padding(1, 2));
    }

    public static void main(final String[] args) {
        Program.<Model>builder(new Counter()).title("tui4j counter").build().run();
    }
}
