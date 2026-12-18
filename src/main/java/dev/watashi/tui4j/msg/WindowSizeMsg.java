package dev.watashi.tui4j.msg;

/**
 * The terminal was resized, or this is the initial size report.
 *
 * @param width  new width in columns
 * @param height new height in rows
 */
public record WindowSizeMsg(int width, int height) implements Msg {
}
