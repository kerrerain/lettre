package lettre;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;

import lettre.gmail.Payloads;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayloadsTest {

    @Test
    void decodesStandardAlphabetWithPadding() {
        // base64 of these bytes starts with '+' in the standard alphabet
        byte[] original = {(byte) 0xFB, 0x01, 0x02, 0x03, 0x0D, 0x0A};
        String standardPadded = Base64.getEncoder().encodeToString(original);
        assertTrue(standardPadded.chars().anyMatch(c -> c == '+' || c == '/' || c == '='));

        assertArrayEquals(original, Payloads.decodeBase64Url(standardPadded));
    }

    @Test
    void decodesUrlSafeAlphabetWithoutPadding() {
        byte[] original = "Hello, decoded world!".getBytes(StandardCharsets.UTF_8);
        String urlUnpadded = Base64.getUrlEncoder().withoutPadding().encodeToString(original);

        assertArrayEquals(original, Payloads.decodeBase64Url(urlUnpadded));
    }

    @Test
    void toleratesEmbeddedWhitespace() {
        byte[] original = {(byte) 0xFB, 0x01, 0x02, 0x03, 0x0D, 0x0A};
        String withNewlines = Base64.getEncoder().encodeToString(original).replaceAll("(.{4})", "$1\n");

        assertArrayEquals(original, Payloads.decodeBase64Url(withNewlines));
    }

    @Test
    void charsetResolutionWithQuirks() {
        assertEquals(StandardCharsets.ISO_8859_1, Payloads.charsetOf("text/plain; charset=ISO-8859-1"));
        assertEquals(StandardCharsets.UTF_8, Payloads.charsetOf("text/plain; charset=\"UTF-8\""));
        assertEquals(StandardCharsets.UTF_8, Payloads.charsetOf("text/plain"));
        assertEquals(StandardCharsets.UTF_8, Payloads.charsetOf(null));
        assertEquals(StandardCharsets.UTF_8, Payloads.charsetOf("text/plain; charset=Nose-Dialect"));
    }
}
