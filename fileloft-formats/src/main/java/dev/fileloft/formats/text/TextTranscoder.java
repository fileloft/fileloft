package dev.fileloft.formats.text;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Converts text files to UTF-8 without a byte order mark.
 *
 * <p>Decoding is strict: bytes that are not valid in the detected encoding fail the conversion
 * rather than being replaced, so a file's content is never silently changed.
 */
public final class TextTranscoder {

    private TextTranscoder() {
        // static helpers only
    }

    /**
     * Copies {@code source} to {@code target} as UTF-8, skipping any byte order mark.
     *
     * @param source the file to read
     * @param encoding the source's encoding, as detected by {@link EncodingDetector}
     * @param target the file to write; created, or replaced if it exists
     * @throws java.nio.charset.CharacterCodingException if the source has bytes that are not valid
     *     in {@code encoding}
     * @throws IOException if reading or writing fails
     */
    public static void toUtf8(Path source, DetectedEncoding encoding, Path target) throws IOException {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(encoding, "encoding");
        Objects.requireNonNull(target, "target");

        CharsetDecoder decoder = encoding.charset()
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);

        try (InputStream in = Files.newInputStream(source)) {
            in.skipNBytes(encoding.bomLength());
            try (Reader reader = new InputStreamReader(in, decoder);
                    Writer writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
                reader.transferTo(writer);
            }
        }
    }
}
