package dev.watashi.tui4j.msg;

/**
 * Marker interface for every message delivered to an application's update
 * function.
 *
 * <p>This interface is open: applications declare their own messages, usually
 * as records.
 *
 * <pre>{@code
 * record Reload(String path) implements Msg {}
 * }</pre>
 */
public interface Msg {
}
