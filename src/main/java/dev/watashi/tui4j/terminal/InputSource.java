package dev.watashi.tui4j.terminal;

import java.io.IOException;

/**
 * A blocking source of raw terminal input bytes.
 *
 * <p>Implementations must be safe to close from another thread to unblock a
 * pending {@link #read} call.
 */
public interface InputSource extends AutoCloseable {

    /**
     * Reads up to {@code length} bytes, blocking until at least one byte is
     * available or the end of input is reached.
     *
     * @param buffer destination buffer
     * @param offset first index to fill
     * @param length maximum number of bytes to read
     * @return number of bytes read, or {@code -1} at end of input
     * @throws IOException if reading fails or the wait is interrupted
     */
    int read(byte[] buffer, int offset, int length) throws IOException;

    /**
     * Closes the source and unblocks pending reads. The default implementation
     * does nothing.
     *
     * @throws IOException if closing fails
     */
    @Override
    default void close() throws IOException {
    }
}
