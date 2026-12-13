package dev.fileloft.formats.text;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/**
 * Detects the encoding of a text file by looking at its first bytes.
 *
 * <p>Detection runs in this order:
 *
 * <ol>
 *   <li>A byte order mark (BOM) for UTF-8, UTF-16LE or UTF-16BE decides the
 *       encoding.
 *   <li>A NUL byte means the file is binary, and {@link NotTextException} is
 *       thrown.
 *   <li>Bytes that are valid UTF-8 are reported as UTF-8.
 *   <li>Anything else is reported as Windows-1252, which can decode almost any
 *       byte.
 * </ol>
 *
 * <p>UTF-16 without a BOM is not supported: it contains NUL bytes, so it is
 * reported as binary.
 */
public final class EncodingDetector {

    /** How many bytes from the start of the file are examined. */
    public static final int SAMPLE_SIZE = 64 * 1024;

    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

    private EncodingDetector() {}

    /**
     * Detects the encoding of the text that {@code input} provides.
     *
     * <p>Reads at most {@link #SAMPLE_SIZE} + 1 bytes and does not close the
     * stream; the caller owns it and should read the file again from the start
     * afterwards.
     *
     * @param input the file's content, positioned at its first byte
     * @return the detected encoding
     * @throws NotTextException if the content looks binary
     * @throws IOException if reading fails
     */
    public static DetectedEncoding detect(InputStream input) throws IOException {
        Objects.requireNonNull(input, "input");
        // Read one byte more than we examine, to learn whether the sample was cut short.
        byte[] read = input.readNBytes(SAMPLE_SIZE + 1);
        boolean complete = read.length <= SAMPLE_SIZE;
        byte[] sample = complete ? read : Arrays.copyOf(read, SAMPLE_SIZE);
        return detect(sample, complete);
    }

    private static DetectedEncoding detect(byte[] sample, boolean complete) {
        // BOMs first: UTF-16 text is full of NUL bytes, so the binary check must come after.
        if (startsWith(sample, 0xEF, 0xBB, 0xBF)) {
            return new DetectedEncoding(StandardCharsets.UTF_8, 3);
        }
        if (startsWith(sample, 0xFF, 0xFE)) {
            return new DetectedEncoding(StandardCharsets.UTF_16LE, 2);
        }
        if (startsWith(sample, 0xFE, 0xFF)) {
            return new DetectedEncoding(StandardCharsets.UTF_16BE, 2);
        }
        if (containsNul(sample)) {
            throw new NotTextException("File does not appear to be text");
        }
        if (isValidUtf8(sample, complete)) {
            return new DetectedEncoding(StandardCharsets.UTF_8, 0);
        }
        return new DetectedEncoding(WINDOWS_1252, 0);
    }

    private static boolean startsWith(byte[] bytes, int... prefix) {
        if (bytes.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            // Java bytes are signed (-128..127); & 0xFF turns them into 0..255.
            if ((bytes[i] & 0xFF) != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean containsNul(byte[] bytes) {
        for (byte b : bytes) {
            if (b == 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns whether {@code bytes} are valid UTF-8. When the sample is not
     * {@code complete}, a character cut off at the very end is not an error.
     */
    private static boolean isValidUtf8(byte[] bytes, boolean complete) {
        CharsetDecoder decoder = StandardCharsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        // UTF-8 never decodes to more chars than it has bytes.
        CharBuffer out = CharBuffer.allocate(bytes.length);
        return !decoder.decode(ByteBuffer.wrap(bytes), out, complete).isError();
    }
}
