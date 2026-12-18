package dev.watashi.tui4j.examples.todo;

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
import dev.watashi.tui4j.widget.List;
import dev.watashi.tui4j.widget.TextInput;

import java.util.ArrayList;

/**
 * Todo list composing {@link List} navigation, a {@link TextInput} for new
 * items and a {@link Help} footer.
 */
public final class TodoApp implements App<TodoApp.Model> {

    /** Editable width for the input and the list. */
    public static final int WIDTH = 42;

    /**
     * Todo model.
     *
     * @param list    list state holding the items (also the cursor)
     * @param input   text input state for new items
     * @param editing true while the input has focus, false while the list does
     */
    public record Model(List.State<String> list, TextInput.State input, boolean editing) {
    }

    @Override
    public Step<Model> init() {
        return Step.of(new Model(
                List.State.<String>of().withTitle("Items").withWidth(WIDTH).withHeight(8),
                TextInput.State.of("Type a task and press Enter", WIDTH),
                true));
    }

    @Override
    public Step<Model> update(final Model model, final Msg msg) {
        if (msg instanceof KeyMsg key && key.is("ctrl+c")) {
            return Step.with(model, Cmd.quit());
        }
        if (model.editing()) {
            return updateEditing(model, msg);
        }
        return updateBrowsing(model, msg);
    }

    private static Step<Model> updateEditing(final Model model, final Msg msg) {
        if (msg instanceof KeyMsg key) {
            if (key.is("tab", "down")) {
                return Step.of(new Model(model.list(), model.input().withFocused(false), false));
            }
            if (key.is("enter")) {
                final String text = model.input().value().strip();
                if (text.isEmpty()) {
                    return Step.of(model);
                }
                final List.State<String> next = model.list().withItems(append(model.list().items(), text));
                return Step.of(new Model(next, model.input().withValue(""), true));
            }
        }
        return Step.of(new Model(model.list(), TextInput.update(model.input(), msg), true));
    }

    private static Step<Model> updateBrowsing(final Model model, final Msg msg) {
        if (msg instanceof KeyMsg key) {
            if (key.is("q")) {
                return Step.with(model, Cmd.quit());
            }
            if (key.is("tab", "esc", "up")) {
                return Step.of(new Model(model.list(), model.input().withFocused(true), true));
            }
            if (key.is("d", "delete", "backspace")) {
                final List.State<String> next = removeSelected(model.list());
                return Step.of(new Model(next, model.input().withFocused(false), false));
            }
        }
        final List.Result<String> result = List.update(model.list(), msg);
        return Step.of(new Model(result.state(), model.input().withFocused(false), false));
    }

    private static java.util.List<String> append(final java.util.List<String> items, final String text) {
        final java.util.List<String> next = new ArrayList<>(items);
        next.add(text);
        return next;
    }

    private static List.State<String> removeSelected(final List.State<String> list) {
        final java.util.List<String> visible = list.visible();
        if (visible.isEmpty()) {
            return list;
        }
        final String selected = visible.get(Math.max(0, Math.min(list.cursor(), visible.size() - 1)));
        final java.util.List<String> next = new ArrayList<>(list.items());
        next.remove(selected);
        final int cursor = Math.max(0, Math.min(list.cursor(), next.size() - 1));
        return new List.State<>(next, cursor, list.offset(), list.filter(), list.title(), list.height(),
                list.width());
    }

    @Override
    public View view(final Model model) {
        final Theme theme = Theme.dark();
        final Style promptStyle = model.editing()
                ? Style.of().bold().fg(theme.brand())
                : Style.of().faint();
        final View inputRow = View.row(
                View.text("\u276f ").style(promptStyle),
                TextInput.view(model.input()));
        final View body = View.column(
                View.text(" tui4j / todo ").style(Style.of().bold().fg(theme.brand())),
                View.text(""),
                List.view(model.list()),
                View.text(""),
                View.text("\u2500".repeat(WIDTH)).style(Style.of().faint()),
                inputRow);
        final View framed = body.style(Style.of()
                .border(Border.ROUNDED, theme.border())
                .padding(1, 2));
        final java.util.List<Help.Binding> bindings = new ArrayList<>();
        if (model.editing()) {
            bindings.add(new Help.Binding("enter", "add"));
            bindings.add(new Help.Binding("tab", "browse"));
            bindings.add(new Help.Binding("ctrl+c", "quit"));
        } else {
            bindings.add(new Help.Binding("tab", "edit"));
            bindings.add(new Help.Binding("d", "delete"));
            bindings.add(new Help.Binding("q", "quit"));
        }
        final Help.State help = new Help.State(java.util.List.copyOf(bindings), 0);
        return View.column(framed, View.text(""), Help.view(help.withWidth(WIDTH + 6)));
    }

    public static void main(final String[] args) {
        Program.<Model>builder(new TodoApp()).title("tui4j todo").build().run();
    }
}
