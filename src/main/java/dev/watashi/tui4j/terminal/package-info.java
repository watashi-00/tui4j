/**
 * Terminal abstraction and platform backends.
 *
 * <p>The runtime never touches standard input or output directly; everything
 * goes through a {@link dev.watashi.tui4j.terminal.Terminal}. Real terminals
 * are backed by JLine, while tests use an in-memory virtual terminal.
 */
package dev.watashi.tui4j.terminal;
