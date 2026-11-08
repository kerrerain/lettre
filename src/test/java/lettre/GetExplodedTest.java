package lettre;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Exploded mode: MIME walk through the payload, charset decoding, attachments, collisions. */
class GetExplodedTest extends CliTest {

    @TempDir
    Path temp;

    @Test
    void walksMultipartAlternativeIntoBodyTxtAndBodyHtml() throws Exception {
        Path out = temp.resolve("m1");
        CliRun run = run(Fixtures.gmail(), "get", "--id", "m1", "--out", out.toString());

        assertEquals(0, run.exit(), run.err());
        assertEquals("Voilà le café\r\n", Files.readString(out.resolve("body.txt"), StandardCharsets.UTF_8));
        assertEquals("<html><body><p>Voilà</p></body></html>",
                Files.readString(out.resolve("body.html"), StandardCharsets.UTF_8));
    }

    @Test
    void secondAttachmentWithTheSameNameIsRenamedNotClobbered() throws Exception {
        Path attachments = getM1Attachments();

        List<String> names = Files.list(attachments).map(p -> p.getFileName().toString()).collect(Collectors.toList());
        assertEquals(4, names.size(), String.valueOf(names));
        assertTrue(names.contains("invoice.pdf"), String.valueOf(names));
        assertTrue(names.contains("invoice-2.pdf"), "duplicate name must get a suffix, not be overwritten");
    }

    @Test
    void attachmentsFetchedThroughTheAttachmentEndpoint() throws Exception {
        // the fixture part carries only an attachmentId: only attachments.get can return these bytes
        Path attachments = getM1Attachments();

        assertEquals("%PDF-1.4\nfake invoice one\n",
                Files.readString(attachments.resolve("invoice.pdf"), StandardCharsets.UTF_8));
    }

    @Test
    void attachmentDataCarriedInlineInFullIsWrittenDirectly() throws Exception {
        Path attachments = getM1Attachments();

        assertEquals("%PDF-1.4\nfake invoice two\n",
                Files.readString(attachments.resolve("invoice-2.pdf"), StandardCharsets.UTF_8));
    }

    @Test
    void inlineImagesAreSavedAsRealFiles() throws Exception {
        Path attachments = getM1Attachments();

        byte[] png = Files.readAllBytes(attachments.resolve("logo.png"));
        assertEquals(40, png.length);
        assertArrayEquals(new byte[]{-119, 80, 78, 71, 13, 10, 26, 10}, Arrays.copyOf(png, 8));
        assertEquals(0, png[39]);
    }

    @Test
    void filenamesWithPathComponentsAreSanitized() throws Exception {
        Path attachments = getM1Attachments();

        assertFalse(Files.exists(attachments.resolve("../evil.txt")));
        assertFalse(Files.exists(attachments.resolve("..").resolve("evil.txt")));
        assertEquals("path traversal attempt\n",
                Files.readString(attachments.resolve("evil.txt"), StandardCharsets.UTF_8));
    }

    @Test
    void headersJsonSummarizesTheMimeTree() throws Exception {
        Path out = temp.resolve("m1");
        CliRun run = run(Fixtures.gmail(), "get", "--id", "m1", "--out", out.toString());

        assertEquals(0, run.exit(), run.err());
        String headersJson = Files.readString(out.resolve("headers.json"), StandardCharsets.UTF_8);
        assertTrue(headersJson.contains("multipart/mixed"), headersJson);
        assertTrue(headersJson.contains("multipart/alternative"), headersJson);
        assertTrue(headersJson.contains("att_inv1"), "parts summary should mention the attachmentId");
        assertTrue(headersJson.contains("logo.png"));
    }

    private Path getM1Attachments() throws Exception {
        Path out = temp.resolve("m1");
        CliRun run = run(Fixtures.gmail(), "get", "--id", "m1", "--out", out.toString());
        assertEquals(0, run.exit(), run.err());
        return out.resolve("attachments");
    }
}
