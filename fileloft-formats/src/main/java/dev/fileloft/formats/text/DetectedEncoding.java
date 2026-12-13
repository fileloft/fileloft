package dev.fileloft.formats.text;

import java.nio.charset.Charset;
import java.util.Objects;

/**
 * The encoding detected for a text file.
 *
 * @param charset the character set to decode the file with
 * @param bomLength the number of byte order mark bytes at the start of the
 *     file (0 if there is none); skip these bytes before decoding
 */
public record DetectedEncoding(Charset charset, int bomLength) {

    public DetectedEncoding {
        Objects.requireNonNull(charset, "charset");
        if (bomLength < 0) {
            throw new IllegalArgumentException("bomLength must not be negative");
        }
    }
}
