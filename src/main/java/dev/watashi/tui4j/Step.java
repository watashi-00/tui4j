package dev.watashi.tui4j;

import dev.watashi.tui4j.cmd.Cmd;

/**
 * The result of {@code init} or {@code update}: the next model and a command
 * to run.
 *
 * @param model the next model; may be {@code null} only if the application
 *              permits it
 * @param cmd   the command to run; {@code null} is normalized to
 *              {@link Cmd#none()}
 * @param <M>   model type
 */
public record Step<M>(M model, Cmd cmd) {

    /**
     * Validates and normalizes the components.
     *
     * @param model the next model; may be {@code null} only if the application * permits it
     * @param cmd the command to run; {@code null} is normalized to * {@link Cmd#none()}
     */
    public Step {
        cmd = cmd == null ? Cmd.none() : cmd;
    }

    /**
     * Creates a step with no command.
     *
     * @param model next model
     * @param <M>   model type
     * @return the step
     */
    public static <M> Step<M> of(final M model) {
        return new Step<>(model, Cmd.none());
    }

    /**
     * Creates a step with a command.
     *
     * @param model next model
     * @param cmd   command to run; {@code null} becomes {@link Cmd#none()}
     * @param <M>   model type
     * @return the step
     */
    public static <M> Step<M> with(final M model, final Cmd cmd) {
        return new Step<>(model, cmd);
    }
}
