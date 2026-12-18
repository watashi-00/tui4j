package dev.watashi.tui4j;

import dev.watashi.tui4j.cmd.Cmd;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.view.View;

/**
 * A tui4j application: an immutable model, a pure update function and a
 * declarative view.
 *
 * <p>{@link #init()} and {@link #update(Object, Msg)} run on the single UI
 * thread and must not block. Side effects are described by returning
 * {@link Cmd} values.
 *
 * @param <M> model type
 */
public interface App<M> {

    /**
     * Produces the initial model and an optional startup command.
     *
     * @return initial step
     */
    Step<M> init();

    /**
     * Handles a message and returns the next model plus an optional command.
     *
     * @param model current model
     * @param msg   message to handle
     * @return next step
     */
    Step<M> update(M model, Msg msg);

    /**
     * Renders the model into a view.
     *
     * @param model current model
     * @return the view
     */
    View view(M model);
}
