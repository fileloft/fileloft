package dev.fileloft.formats.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TextTranscoderTests {

    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

    @TempDir
    Path dir;

    @Test
    void convertsWindows1252ToUtf8() throws IOException {
        Path source = write("café,naïve".getBytes(WINDOWS_1252));

        Path target = transcode(source, new DetectedEncoding(WINDOWS_1252, 0));

        assertThat(Files.readString(target, StandardCharsets.UTF_8)).isEqualTo("café,naïve");
    }

    @Test
    void stripsUtf8Bom() throws IOException {
        Path source = write(concat(bytes(0xEF, 0xBB, 0xBF), "a,b".getBytes(StandardCharsets.UTF_8)));

        Path target = transcode(source, new DetectedEncoding(StandardCharsets.UTF_8, 3));

        assertThat(Files.readAllBytes(target)).isEqualTo("a,b".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void convertsUtf16LeToUtf8() throws IOException {
        Path source = write(concat(bytes(0xFF, 0xFE), "a,b".getBytes(StandardCharsets.UTF_16LE)));

        Path target = transcode(source, new DetectedEncoding(StandardCharsets.UTF_16LE, 2));

        assertThat(Files.readAllBytes(target)).isEqualTo("a,b".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void rejectsInvalidBytesAfterTheSample() throws IOException {
        // Valid UTF-8 for well past the detector's sample, then one byte that is not valid UTF-8.
        byte[] valid = "a,b\n".repeat(EncodingDetector.SAMPLE_SIZE).getBytes(StandardCharsets.UTF_8);
        Path source = write(concat(valid, bytes(0xE9, ',', 'x')));
        Path target = dir.resolve("out.csv");

        assertThatThrownBy(() -> TextTranscoder.toUtf8(source, new DetectedEncoding(StandardCharsets.UTF_8, 0), target))
                .isInstanceOf(IOException.class);
    }

    @Test
    void isPlainUtf8OnlyForUtf8WithoutBom() {
        assertThat(new DetectedEncoding(StandardCharsets.UTF_8, 0).isPlainUtf8())
                .isTrue();
        assertThat(new DetectedEncoding(StandardCharsets.UTF_8, 3).isPlainUtf8())
                .isFalse();
        assertThat(new DetectedEncoding(WINDOWS_1252, 0).isPlainUtf8()).isFalse();
    }

    private Path write(byte[] content) throws IOException {
        Path source = dir.resolve("in.csv");
        Files.write(source, content);
        return source;
    }

    private Path transcode(Path source, DetectedEncoding encoding) throws IOException {
        Path target = dir.resolve("out.csv");
        TextTranscoder.toUtf8(source, encoding, target);
        return target;
    }

    private static byte[] bytes(int... values) {
        byte[] result = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = (byte) values[i];
        }
        return result;
    }

    private static byte[] concat(byte[] first, byte[] second) {
        byte[] result = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }
}
