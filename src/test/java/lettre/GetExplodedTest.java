package lettre;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

/** Exploded mode: MIME walk through the payload, charset decoding, attachments, collisions. */
class GetExplodedTest extends CliTest {

    @TempDir
    Path temp;

    @Test
    void walksMultipartAlternativeIntoBodyTxtAndBodyHtml() throws Exception {
        Path out = temp.resolve("m1");
        CliRun run = run(Fixtures.gmail(), "get", "--id", "m1", "--out", out.toString());

        assertThat(run.exit()).as("stderr: %s", run.err()).isZero();
        assertThat(Files.readString(out.resolve("body.txt"), StandardCharsets.UTF_8)).isEqualTo("Voilà le café\r\n");
        assertThat(Files.readString(out.resolve("body.html"), StandardCharsets.UTF_8))
                .isEqualTo("<html><body><p>Voilà</p></body></html>");
    }

    @Test
    void secondAttachmentWithTheSameNameIsRenamedNotClobbered() throws Exception {
        Path attachments = getM1Attachments();

        List<String> names = Files.list(attachments).map(p -> p.getFileName().toString()).collect(Collectors.toList());
        assertThat(names).hasSize(4);
        assertThat(names).contains("invoice.pdf");
        assertThat(names).as("duplicate name must get a suffix, not be overwritten").contains("invoice-2.pdf");
    }

    @Test
    void attachmentsFetchedThroughTheAttachmentEndpoint() throws Exception {
        // the fixture part carries only an attachmentId: only attachments.get can return these bytes
        Path attachments = getM1Attachments();

        assertThat(Files.readString(attachments.resolve("invoice.pdf"), StandardCharsets.UTF_8))
                .isEqualTo("%PDF-1.4\nfake invoice one\n");
    }

    @Test
    void attachmentDataCarriedInlineInFullIsWrittenDirectly() throws Exception {
        Path attachments = getM1Attachments();

        assertThat(Files.readString(attachments.resolve("invoice-2.pdf"), StandardCharsets.UTF_8))
                .isEqualTo("%PDF-1.4\nfake invoice two\n");
    }

    @Test
    void inlineImagesAreSavedAsRealFiles() throws Exception {
        Path attachments = getM1Attachments();

        byte[] png = Files.readAllBytes(attachments.resolve("logo.png"));
        assertThat(png).hasSize(40);
        assertThat(png).startsWith(new byte[]{-119, 80, 78, 71, 13, 10, 26, 10});
        assertThat(png[39]).isZero();
    }

    @Test
    void filenamesWithPathComponentsAreSanitized() throws Exception {
        Path attachments = getM1Attachments();

        assertThat(attachments.resolve("../evil.txt")).doesNotExist();
        assertThat(attachments.resolve("..").resolve("evil.txt")).doesNotExist();
        assertThat(Files.readString(attachments.resolve("evil.txt"), StandardCharsets.UTF_8))
                .isEqualTo("path traversal attempt\n");
    }

    @Test
    void headersJsonSummarizesTheMimeTree() throws Exception {
        Path out = temp.resolve("m1");
        CliRun run = run(Fixtures.gmail(), "get", "--id", "m1", "--out", out.toString());

        assertThat(run.exit()).as("stderr: %s", run.err()).isZero();
        String headersJson = Files.readString(out.resolve("headers.json"), StandardCharsets.UTF_8);
        assertThat(headersJson).contains("multipart/mixed");
        assertThat(headersJson).contains("multipart/alternative");
        assertThat(headersJson).as("parts summary should mention the attachmentId").contains("att_inv1");
        assertThat(headersJson).contains("logo.png");
    }

    private Path getM1Attachments() throws Exception {
        Path out = temp.resolve("m1");
        CliRun run = run(Fixtures.gmail(), "get", "--id", "m1", "--out", out.toString());
        assertThat(run.exit()).as("stderr: %s", run.err()).isZero();
        return out.resolve("attachments");
    }
}
