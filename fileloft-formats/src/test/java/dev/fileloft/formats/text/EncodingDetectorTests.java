package dev.fileloft.formats.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class EncodingDetectorTests {

    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

    @Test
    void utf8BomIsDetected() throws IOException {
        DetectedEncoding result = detect(concat(bytes(0xEF, 0xBB, 0xBF), "a,b".getBytes(StandardCharsets.UTF_8)));

        assertThat(result.charset()).isEqualTo(StandardCharsets.UTF_8);
        assertThat(result.bomLength()).isEqualTo(3);
    }

    @Test
    void utf16LeBomIsDetected() throws IOException {
        DetectedEncoding result = detect(concat(bytes(0xFF, 0xFE), "a,b".getBytes(StandardCharsets.UTF_16LE)));

        assertThat(result.charset()).isEqualTo(StandardCharsets.UTF_16LE);
        assertThat(result.bomLength()).isEqualTo(2);
    }

    @Test
    void utf16BeBomIsDetected() throws IOException {
        DetectedEncoding result = detect(concat(bytes(0xFE, 0xFF), "a,b".getBytes(StandardCharsets.UTF_16BE)));

        assertThat(result.charset()).isEqualTo(StandardCharsets.UTF_16BE);
        assertThat(result.bomLength()).isEqualTo(2);
    }

    @Test
    void asciiIsUtf8() throws IOException {
        DetectedEncoding result = detect("name,age".getBytes(StandardCharsets.US_ASCII));

        assertThat(result.charset()).isEqualTo(StandardCharsets.UTF_8);
        assertThat(result.bomLength()).isZero();
    }

    @Test
    void multibyteUtf8IsDetected() throws IOException {
        DetectedEncoding result = detect("café,₹".getBytes(StandardCharsets.UTF_8));

        assertThat(result.charset()).isEqualTo(StandardCharsets.UTF_8);
        assertThat(result.bomLength()).isZero();
    }

    @Test
    void invalidUtf8FallsBackToWindows1252() throws IOException {
        DetectedEncoding result = detect("café,x".getBytes(WINDOWS_1252));

        assertThat(result.charset()).isEqualTo(WINDOWS_1252);
        assertThat(result.bomLength()).isZero();
    }

    @Test
    void invalidUtf8AtEndOfFileFallsBackToWindows1252() throws IOException {
        // "é" is the single byte E9, which looks like the start of a cut-off UTF-8 character.
        // The whole file was read, so it is a real error, not a split character.
        DetectedEncoding result = detect("café".getBytes(WINDOWS_1252));

        assertThat(result.charset()).isEqualTo(WINDOWS_1252);
    }

    @Test
    void nulByteMeansNotText() {
        assertThatThrownBy(() -> detect(bytes('a', 0, 'b'))).isInstanceOf(NotTextException.class);
    }

    @Test
    void emptyInputIsUtf8() throws IOException {
        DetectedEncoding result = detect(new byte[0]);

        assertThat(result.charset()).isEqualTo(StandardCharsets.UTF_8);
        assertThat(result.bomLength()).isZero();
    }

    @Test
    void characterSplitAtSampleBoundaryIsUtf8() throws IOException {
        byte[] content = new byte[EncodingDetector.SAMPLE_SIZE + 10];
        Arrays.fill(content, (byte) 'x');
        // "₹" is 3 bytes in UTF-8; place it so only its first byte falls inside the sample.
        byte[] rupee = "₹".getBytes(StandardCharsets.UTF_8);
        System.arraycopy(rupee, 0, content, EncodingDetector.SAMPLE_SIZE - 1, rupee.length);

        DetectedEncoding result = detect(content);

        assertThat(result.charset()).isEqualTo(StandardCharsets.UTF_8);
    }

    private static DetectedEncoding detect(byte[] content) throws IOException {
        return EncodingDetector.detect(new ByteArrayInputStream(content));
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
