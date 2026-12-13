package lettre;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import static org.assertj.core.api.Assertions.assertThat;

/** Raw mode (message.eml + headers.json) and the error paths of `lettre get`. */
class GetCommandTest extends CliTest {

    @TempDir
    Path temp;

    @Test
    void writesMessageDotEmlByteForByte() throws Exception {
        Path out = temp.resolve("out");
        CliRun run = run(Fixtures.gmail(), "get", "--id", "m2", "--out", out.toString());

        assertThat(run.exit()).as("stderr: %s", run.err()).isZero();
        assertThat(Files.readAllBytes(out.resolve("message.eml")))
                .containsExactly(Fixtures.decode("raw-m2.json", "raw"));
        String eml = Files.readString(out.resolve("message.eml"), StandardCharsets.UTF_8);
        assertThat(eml).as("hidden header must survive in the raw bytes").contains("X-Gmail-Hidden-Header");
    }

    @Test
    void writesParsedHeadersJson() throws Exception {
        Path out = temp.resolve("out");
        CliRun run = run(Fixtures.gmail(), "get", "--id", "m2", "--out", out.toString());

        assertThat(run.exit()).as("stderr: %s", run.err()).isZero();
        JsonObject headers = JsonParser.parseString(
                Files.readString(out.resolve("headers.json"), StandardCharsets.UTF_8)).getAsJsonObject();

        assertThat(headers.get("id").getAsString()).isEqualTo("m2");
        assertThat(headers.get("threadId").getAsString()).isEqualTo("t2");
        assertThat(headers.get("sizeEstimate").getAsInt()).isEqualTo(812);
        assertThat(headers.get("internalDateRaw").getAsString()).isEqualTo("1762630800000");
        assertThat(headers.get("internalDateIso").getAsString()).isEqualTo("2025-11-08T19:40:00Z");
        assertThat(headers.get("labelIds").toString()).isEqualTo("[\"INBOX\"]");
        assertThat(header(headers, "From")).isEqualTo("Carol <carol@example.com>");
        assertThat(header(headers, "Subject")).isEqualTo("Body text");
    }

    @Test
    void aPlainTextOnlyMessageStillGetsABodyTxt() throws Exception {
        Path out = temp.resolve("out");
        CliRun run = run(Fixtures.gmail(), "get", "--id", "m2", "--out", out.toString());

        assertThat(run.exit()).as("stderr: %s", run.err()).isZero();
        assertThat(Files.readString(out.resolve("body.txt"), StandardCharsets.UTF_8))
                .isEqualTo("Body text here.\r\n");
        assertThat(out.resolve("attachments")).as("no attachments: no attachments dir").doesNotExist();
    }

    @Test
    void aBadIdGivesAClean404NotAStackTrace() throws Exception {
        Path out = temp.resolve("should-not-exist");
        CliRun run = run(Fixtures.gmail(), "get", "--id", "no-such-id", "--out", out.toString());

        assertThat(run.exit()).as("stderr: %s", run.err()).isEqualTo(2);
        assertThat(run.err()).contains("no message with id 'no-such-id'");
        assertThat(run.err()).contains("404");
        assertThat(run.err())
                .as("stack traces must not reach the user%n%s", run.err())
                .doesNotContain("Exception");
        assertThat(out).as("a failed get must not leave a folder behind").doesNotExist();
    }

    @Test
    void refusesToOverwriteAnExistingFolder() throws Exception {
        Path out = temp.resolve("existing");
        Files.createDirectory(out);
        Files.writeString(out.resolve("keep.txt"), "precious");

        CliRun run = run(Fixtures.gmail(), "get", "--id", "m2", "--out", out.toString());

        assertThat(run.exit()).as("stderr: %s", run.err()).isEqualTo(4);
        assertThat(run.err()).contains("refusing to overwrite");
        assertThat(Files.readString(out.resolve("keep.txt"))).isEqualTo("precious");
        assertThat(Files.list(out)).hasSize(1);
    }

    @Test
    void warnsWhenTheIdLooksLikeAWebUiHash() throws Exception {
        CliRun run = run(Fixtures.gmail(), "get", "--id", "FMfcHashFromBrowser", "--out", temp.resolve("x").toString());

        assertThat(run.err()).contains("web UI hash");
        assertThat(run.err()).contains("lettre latest");
    }

    private static String header(JsonObject headers, String name) {
        JsonArray array = headers.getAsJsonArray("headers");
        for (var element : array) {
            JsonObject pair = element.getAsJsonObject();
            if (name.equals(pair.get("name").getAsString())) {
                return pair.get("value").getAsString();
            }
        }
        throw new AssertionError("no " + name + " header in " + headers);
    }
}
