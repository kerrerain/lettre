package lettre;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;

import lettre.gmail.Payloads;

import static org.assertj.core.api.Assertions.assertThat;

class PayloadsTest {

    @Test
    void decodesStandardAlphabetWithPadding() {
        // base64 of these bytes starts with '+' in the standard alphabet
        byte[] original = {(byte) 0xFB, 0x01, 0x02, 0x03, 0x0D, 0x0A};
        String standardPadded = Base64.getEncoder().encodeToString(original);
        assertThat(standardPadded).containsAnyOf("+", "/", "=");

        assertThat(Payloads.decodeBase64Url(standardPadded)).containsExactly(original);
    }

    @Test
    void decodesUrlSafeAlphabetWithoutPadding() {
        byte[] original = "Hello, decoded world!".getBytes(StandardCharsets.UTF_8);
        String urlUnpadded = Base64.getUrlEncoder().withoutPadding().encodeToString(original);

        assertThat(Payloads.decodeBase64Url(urlUnpadded)).containsExactly(original);
    }

    @Test
    void toleratesEmbeddedWhitespace() {
        byte[] original = {(byte) 0xFB, 0x01, 0x02, 0x03, 0x0D, 0x0A};
        String withNewlines = Base64.getEncoder().encodeToString(original).replaceAll("(.{4})", "$1\n");

        assertThat(Payloads.decodeBase64Url(withNewlines)).containsExactly(original);
    }

    @Test
    void charsetResolutionWithQuirks() {
        assertThat(Payloads.charsetOf("text/plain; charset=ISO-8859-1")).isEqualTo(StandardCharsets.ISO_8859_1);
        assertThat(Payloads.charsetOf("text/plain; charset=\"UTF-8\"")).isEqualTo(StandardCharsets.UTF_8);
        assertThat(Payloads.charsetOf("text/plain")).isEqualTo(StandardCharsets.UTF_8);
        assertThat(Payloads.charsetOf(null)).isEqualTo(StandardCharsets.UTF_8);
        assertThat(Payloads.charsetOf("text/plain; charset=Nose-Dialect")).isEqualTo(StandardCharsets.UTF_8);
    }
}
