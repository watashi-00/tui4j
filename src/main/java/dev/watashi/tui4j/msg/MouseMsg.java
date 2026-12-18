package dev.watashi.tui4j.msg;

/**
 * Mouse input decoded from SGR 1006 sequences.
 *
 * <p>Reserved for a later phase; the decoder only emits it when mouse mode is
 * enabled.
 *
 * @param button  mouse button number
 * @param row     zero-based row
 * @param column  zero-based column
 * @param press   button press
 * @param release button release
 * @param wheel   wheel event
 */
public record MouseMsg(int button, int row, int column, boolean press, boolean release, boolean wheel) implements Msg {
}
