package dev.watashi.tui4j.input;

import dev.watashi.tui4j.msg.KeyMsg;
import dev.watashi.tui4j.msg.MouseMsg;
import dev.watashi.tui4j.msg.Msg;
import dev.watashi.tui4j.msg.PasteMsg;
import dev.watashi.tui4j.runtime.Cancellable;
import dev.watashi.tui4j.runtime.Scheduler;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Stateful decoder from raw terminal bytes to messages.
 *
 * <p>Handles UTF-8 text, control keys, escape sequences (CSI and SS3),
 * modifiers, function keys, bracketed paste and SGR mouse reports. Unknown
 * sequences are swallowed silently; malformed UTF-8 becomes U+FFFD. The
 * decoder never throws on input.
 *
 * <p>When a {@link Scheduler} is supplied, a lone ESC byte is resolved to
 * {@code esc} after the escape delay unless more bytes arrive first. Without
 * a scheduler the caller resolves a pending escape with
 * {@link #flush(Consumer)}.
 */
public final class KeyDecoder {

    /** Default delay used to distinguish a lone ESC from an escape sequence. */
    public static final Duration DEFAULT_ESC_DELAY = Duration.ofMillis(25);

    private static final byte[] PASTE_END = {0x1B, '[', '2', '0', '1', '~'};

    private enum State {
        GROUND, ESC_PENDING, CSI, SS3, PASTE, OSC
    }

    private final Duration escDelay;
    private final Scheduler scheduler;
    private final boolean mouseEnabled;

    private State state = State.GROUND;
    private final StringBuilder sequence = new StringBuilder();
    private final ByteArrayOutputStream paste = new ByteArrayOutputStream();
    private int pasteMatch;
    private boolean oscEsc;

    private final byte[] utf8 = new byte[4];
    private int utf8Len;
    private int utf8Expected;
    private boolean utf8Alt;

    private Cancellable escTimer;
    private long escGeneration;

    /**
     * Creates a decoder with the default escape delay and no scheduler.
     */
    public KeyDecoder() {
        this(DEFAULT_ESC_DELAY, null, false);
    }

    /**
     * Creates a decoder with an explicit escape delay and no scheduler.
     *
     * @param escDelay how long a lone ESC may stay pending
     */
    public KeyDecoder(final Duration escDelay) {
        this(escDelay, null, false);
    }

    /**
     * Creates a decoder whose lone-ESC timeout is driven by {@code scheduler}.
     *
     * @param escDelay  how long a lone ESC may stay pending
     * @param scheduler timer source, or {@code null} to require explicit flushes
     */
    public KeyDecoder(final Duration escDelay, final Scheduler scheduler) {
        this(escDelay, scheduler, false);
    }

    /**
     * Creates a decoder.
     *
     * @param escDelay     how long a lone ESC may stay pending
     * @param scheduler    timer source, or {@code null} to require explicit flushes
     * @param mouseEnabled whether SGR mouse reports are emitted as {@link MouseMsg}
     */
    public KeyDecoder(final Duration escDelay, final Scheduler scheduler, final boolean mouseEnabled) {
        this.escDelay = Objects.requireNonNull(escDelay, "escDelay");
        if (escDelay.isNegative()) {
            throw new IllegalArgumentException("escDelay must not be negative");
        }
        this.scheduler = scheduler;
        this.mouseEnabled = mouseEnabled;
    }

    /**
     * Decodes a chunk of raw bytes, emitting zero or more messages.
     *
     * <p>Bytes of an incomplete UTF-8 character, escape sequence or bracketed
     * paste are retained until the next call.
     *
     * @param bytes  input buffer
     * @param offset first byte to decode
     * @param length number of bytes to decode
     * @param sink   receiver for decoded messages
     */
    public synchronized void feed(final byte[] bytes, final int offset, final int length, final Consumer<Msg> sink) {
        Objects.requireNonNull(bytes, "bytes");
        Objects.requireNonNull(sink, "sink");
        if (offset < 0 || length < 0 || offset + length > bytes.length) {
            throw new IndexOutOfBoundsException("offset=" + offset + ", length=" + length + ", capacity=" + bytes.length);
        }
        final int end = offset + length;
        for (int i = offset; i < end; i++) {
            final int b = bytes[i] & 0xFF;
            switch (state) {
                case ESC_PENDING -> {
                    cancelEscTimer();
                    handleAfterEsc(b, sink);
                }
                case GROUND -> handleGround(b, sink);
                case CSI, SS3 -> handleSequenceByte(b, sink);
                case PASTE -> handlePasteByte(b, sink);
                case OSC -> handleOscByte(b);
            }
        }
    }

    /**
     * Resolves a pending lone ESC immediately, emitting {@code esc}.
     *
     * <p>Does nothing when no escape is pending. Intended for decoders without
     * a scheduler and for flushing at end of input.
     *
     * @param sink receiver for the emitted message
     */
    public synchronized void flush(final Consumer<Msg> sink) {
        Objects.requireNonNull(sink, "sink");
        if (state == State.ESC_PENDING) {
            cancelEscTimer();
            state = State.GROUND;
            sink.accept(new KeyMsg("esc", "", false));
        }
    }

    /**
     * Returns whether a lone ESC is waiting for continuation or timeout.
     *
     * @return true if the decoder is in the pending-escape state
     */
    public synchronized boolean escapePending() {
        return state == State.ESC_PENDING;
    }

    /**
     * Returns whether the decoder is currently collecting bracketed paste.
     *
     * @return true between {@code CSI 200~} and {@code CSI 201~}
     */
    public synchronized boolean inPaste() {
        return state == State.PASTE;
    }

    /**
     * Discards all pending state and cancels any escape timeout.
     */
    public synchronized void reset() {
        cancelEscTimer();
        state = State.GROUND;
        sequence.setLength(0);
        paste.reset();
        pasteMatch = 0;
        oscEsc = false;
        utf8Len = 0;
        utf8Expected = 0;
        utf8Alt = false;
    }

    private void enterEscPending(final Consumer<Msg> sink) {
        state = State.ESC_PENDING;
        if (scheduler == null) {
            return;
        }
        final long generation = ++escGeneration;
        escTimer = scheduler.schedule(escDelay, () -> {
            synchronized (KeyDecoder.this) {
                if (state == State.ESC_PENDING && escGeneration == generation) {
                    escTimer = null;
                    state = State.GROUND;
                    sink.accept(new KeyMsg("esc", "", false));
                }
            }
        });
    }

    private void cancelEscTimer() {
        escGeneration++;
        if (escTimer != null) {
            escTimer.cancel();
            escTimer = null;
        }
    }

    private void handleGround(final int b, final Consumer<Msg> sink) {
        if (utf8Expected > 0) {
            if ((b & 0xC0) == 0x80) {
                consumeUtf8(b, utf8Alt, sink);
                return;
            }
            emitReplacement(utf8Alt, sink);
            resetUtf8();
        }
        if (b == 0x1B) {
            enterEscPending(sink);
            return;
        }
        if (b >= 0x80) {
            consumeUtf8(b, false, sink);
            return;
        }
        if (b >= 0x20 && b <= 0x7E) {
            final String ch = String.valueOf((char) b);
            sink.accept(new KeyMsg(ch, ch, false));
            return;
        }
        final String key = controlKey(b);
        if (key != null) {
            sink.accept(new KeyMsg(key, "", false));
        }
    }

    private void handleAfterEsc(final int b, final Consumer<Msg> sink) {
        if (b == '[') {
            state = State.CSI;
            sequence.setLength(0);
            return;
        }
        if (b == 'O') {
            state = State.SS3;
            sequence.setLength(0);
            return;
        }
        if (b == ']') {
            state = State.OSC;
            oscEsc = false;
            return;
        }
        if (b == 0x1B) {
            // The first ESC was a complete key; the second starts a new one.
            sink.accept(new KeyMsg("esc", "", false));
            enterEscPending(sink);
            return;
        }
        state = State.GROUND;
        if (b >= 0x80) {
            consumeUtf8(b, true, sink);
            return;
        }
        if (b >= 0x20 && b <= 0x7E) {
            final String ch = String.valueOf((char) b);
            sink.accept(new KeyMsg("alt+" + ch, ch, true));
            return;
        }
        final String key = controlKey(b);
        if (key != null) {
            final String name = key.startsWith("ctrl+") ? "ctrl+alt+" + key.substring(5) : "alt+" + key;
            sink.accept(new KeyMsg(name, "", true));
        }
    }

    private void handleSequenceByte(final int b, final Consumer<Msg> sink) {
        if (b >= 0x40 && b <= 0x7E) {
            final String params = sequence.toString();
            final boolean wasSs3 = state == State.SS3;
            sequence.setLength(0);
            state = State.GROUND;
            handleSequence((char) b, params, wasSs3, sink);
            return;
        }
        if (b >= 0x20 && b <= 0x3F) {
            sequence.append((char) b);
            return;
        }
        if (b == 0x1B) {
            // A new escape aborts the malformed sequence.
            sequence.setLength(0);
            enterEscPending(sink);
            return;
        }
        // Other control bytes inside a sequence are invalid: abort and swallow.
        sequence.setLength(0);
        state = State.GROUND;
    }

    private void handleSequence(final char finalByte, final String params, final boolean ss3, final Consumer<Msg> sink) {
        if (!ss3 && finalByte == '~' && params.equals("200")) {
            state = State.PASTE;
            paste.reset();
            pasteMatch = 0;
            return;
        }
        if (!ss3 && finalByte == '~' && params.equals("201")) {
            return;
        }
        if (!ss3 && (finalByte == 'M' || finalByte == 'm') && params.startsWith("<")) {
            if (mouseEnabled) {
                parseMouse(finalByte, params, sink);
            }
            return;
        }
        if (params.startsWith("<") || params.startsWith("?") || params.startsWith(">") || params.startsWith("=")) {
            return;
        }
        final int[] numbers = parseNumbers(params);
        if (numbers == null) {
            return;
        }

        if (!ss3 && finalByte == 'Z') {
            if (numbers.length == 0) {
                sink.accept(new KeyMsg("shift+tab", "", false));
            }
            return;
        }

        final String base;
        switch (finalByte) {
            case 'A' -> base = "up";
            case 'B' -> base = "down";
            case 'C' -> base = "right";
            case 'D' -> base = "left";
            case 'H' -> base = "home";
            case 'F' -> base = "end";
            case 'P' -> base = "f1";
            case 'Q' -> base = "f2";
            case 'R' -> base = "f3";
            case 'S' -> base = "f4";
            case '~' -> {
                final String tildeBase = tildeKey(numbers);
                if (tildeBase == null) {
                    return;
                }
                final int mods = modifierFrom(numbers, 1);
                if (mods < 0) {
                    return;
                }
                emitSequenceKey(tildeBase, mods, sink);
                return;
            }
            default -> {
                return;
            }
        }

        final int mods;
        if (numbers.length == 0) {
            mods = 0;
        } else if (numbers.length == 1) {
            if (numbers[0] != 1) {
                return;
            }
            mods = 0;
        } else if (numbers.length == 2 && numbers[0] == 1) {
            mods = numbers[1] - 1;
            if (mods < 0) {
                return;
            }
        } else {
            return;
        }
        emitSequenceKey(base, mods, sink);
    }

    private static String tildeKey(final int[] numbers) {
        if (numbers.length == 0) {
            return null;
        }
        return switch (numbers[0]) {
            case 1, 7 -> "home";
            case 2 -> "insert";
            case 3 -> "delete";
            case 4, 8 -> "end";
            case 5 -> "pgup";
            case 6 -> "pgdown";
            case 11 -> "f1";
            case 12 -> "f2";
            case 13 -> "f3";
            case 14 -> "f4";
            case 15 -> "f5";
            case 17 -> "f6";
            case 18 -> "f7";
            case 19 -> "f8";
            case 20 -> "f9";
            case 21 -> "f10";
            case 23 -> "f11";
            case 24 -> "f12";
            default -> null;
        };
    }

    private static int modifierFrom(final int[] numbers, final int index) {
        if (numbers.length <= index) {
            return 0;
        }
        if (numbers.length != index + 1) {
            return -1;
        }
        final int m = numbers[index];
        return m >= 1 ? m - 1 : -1;
    }

    private static void emitSequenceKey(final String base, final int mods, final Consumer<Msg> sink) {
        final boolean ctrl = (mods & 4) != 0;
        final boolean alt = (mods & 2) != 0;
        final boolean shift = (mods & 1) != 0;
        final StringBuilder key = new StringBuilder();
        if (ctrl) {
            key.append("ctrl+");
        }
        if (alt) {
            key.append("alt+");
        }
        if (shift) {
            key.append("shift+");
        }
        key.append(base);
        sink.accept(new KeyMsg(key.toString(), "", alt));
    }

    private void parseMouse(final char finalByte, final String params, final Consumer<Msg> sink) {
        final String[] parts = params.substring(1).split(";", -1);
        if (parts.length != 3) {
            return;
        }
        try {
            final int code = Integer.parseInt(parts[0]);
            final int x = Integer.parseInt(parts[1]);
            final int y = Integer.parseInt(parts[2]);
            if (x < 1 || y < 1) {
                return;
            }
            final boolean wheel = (code & 64) != 0;
            final boolean press = finalByte == 'M';
            sink.accept(new MouseMsg(code & 3, y - 1, x - 1, press, !press, wheel));
        } catch (final NumberFormatException ignored) {
            // Malformed mouse report: swallow.
        }
    }

    /**
     * Parses a semicolon-separated list of non-negative integers.
     *
     * @return the values, or {@code null} when the text is malformed
     */
    private static int[] parseNumbers(final String params) {
        if (params.isEmpty()) {
            return new int[0];
        }
        final String[] parts = params.split(";", -1);
        final int[] result = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            final String part = parts[i];
            if (part.isEmpty()) {
                return null;
            }
            for (int j = 0; j < part.length(); j++) {
                final char c = part.charAt(j);
                if (c < '0' || c > '9') {
                    return null;
                }
            }
            try {
                result[i] = Integer.parseInt(part);
            } catch (final NumberFormatException e) {
                return null;
            }
        }
        return result;
    }

    private void handlePasteByte(final int b, final Consumer<Msg> sink) {
        paste.write(b);
        if (b == (PASTE_END[pasteMatch] & 0xFF)) {
            pasteMatch++;
            if (pasteMatch == PASTE_END.length) {
                final byte[] all = paste.toByteArray();
                final int contentLength = all.length - PASTE_END.length;
                final String text = normalizeNewlines(new String(all, 0, contentLength, StandardCharsets.UTF_8));
                paste.reset();
                pasteMatch = 0;
                state = State.GROUND;
                sink.accept(new PasteMsg(text));
            }
        } else {
            pasteMatch = b == 0x1B ? 1 : 0;
        }
    }

    private static String normalizeNewlines(final String text) {
        if (text.indexOf('\r') < 0) {
            return text;
        }
        final StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            final char c = text.charAt(i);
            if (c == '\r') {
                if (i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                out.append('\n');
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private void handleOscByte(final int b) {
        if (b == 0x07) {
            state = State.GROUND;
            oscEsc = false;
        } else if (oscEsc && b == '\\') {
            state = State.GROUND;
            oscEsc = false;
        } else {
            oscEsc = b == 0x1B;
        }
    }

    private void consumeUtf8(final int b, final boolean alt, final Consumer<Msg> sink) {
        if (utf8Expected == 0) {
            final int expected;
            if (b >= 0xC2 && b <= 0xDF) {
                expected = 2;
            } else if (b >= 0xE0 && b <= 0xEF) {
                expected = 3;
            } else if (b >= 0xF0 && b <= 0xF4) {
                expected = 4;
            } else {
                emitReplacement(alt, sink);
                return;
            }
            utf8[0] = (byte) b;
            utf8Len = 1;
            utf8Expected = expected;
            utf8Alt = alt;
            return;
        }
        if ((b & 0xC0) != 0x80) {
            // Incomplete sequence: report it and reprocess the current byte.
            final boolean wasAlt = utf8Alt;
            emitReplacement(wasAlt, sink);
            resetUtf8();
            handleGround(b, sink);
            return;
        }
        utf8[utf8Len++] = (byte) b;
        if (utf8Len < utf8Expected) {
            return;
        }
        final int cp = decodeCodePoint();
        final boolean wasAlt = utf8Alt;
        resetUtf8();
        if (cp < 0) {
            emitReplacement(wasAlt, sink);
        } else {
            final String text = new String(Character.toChars(cp));
            sink.accept(new KeyMsg(wasAlt ? "alt+" + text : text, text, wasAlt));
        }
    }

    private int decodeCodePoint() {
        final int b0 = utf8[0] & 0xFF;
        if (utf8Expected == 2) {
            final int cp = ((b0 & 0x1F) << 6) | (utf8[1] & 0x3F);
            return cp >= 0x80 ? cp : -1;
        }
        if (utf8Expected == 3) {
            final int cp = ((b0 & 0x0F) << 12) | ((utf8[1] & 0x3F) << 6) | (utf8[2] & 0x3F);
            if (cp < 0x800 || (cp >= 0xD800 && cp <= 0xDFFF)) {
                return -1;
            }
            return cp;
        }
        final int cp = ((b0 & 0x07) << 18) | ((utf8[1] & 0x3F) << 12)
                | ((utf8[2] & 0x3F) << 6) | (utf8[3] & 0x3F);
        return cp >= 0x10000 && cp <= 0x10FFFF ? cp : -1;
    }

    private void resetUtf8() {
        utf8Len = 0;
        utf8Expected = 0;
        utf8Alt = false;
    }

    private static void emitReplacement(final boolean alt, final Consumer<Msg> sink) {
        final String replacement = "\uFFFD";
        sink.accept(new KeyMsg(alt ? "alt+" + replacement : replacement, replacement, alt));
    }

    private static String controlKey(final int b) {
        return switch (b) {
            case 0x0D -> "enter";
            case 0x0A -> "ctrl+j";
            case 0x09 -> "tab";
            case 0x08, 0x7F -> "backspace";
            case 0x00 -> "ctrl+@";
            default -> b >= 0x01 && b <= 0x1A ? "ctrl+" + (char) ('a' + (b - 1)) : null;
        };
    }
}
