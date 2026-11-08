package lettre;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Raw mode (message.eml + headers.json) and the error paths of `lettre get`. */
class GetCommandTest extends CliTest {

    @TempDir
    Path temp;

    @Test
    void writesMessageDotEmlByteForByte() throws Exception {
        Path out = temp.resolve("out");
        CliRun run = run(Fixtures.gmail(), "get", "--id", "m2", "--out", out.toString());

        assertEquals(0, run.exit(), run.err());
        assertArrayEquals(Fixtures.decode("raw-m2.json", "raw"), Files.readAllBytes(out.resolve("message.eml")));
        String eml = Files.readString(out.resolve("message.eml"), StandardCharsets.UTF_8);
        assertTrue(eml.contains("X-Gmail-Hidden-Header"), "hidden header must survive in the raw bytes");
    }

    @Test
    void writesParsedHeadersJson() throws Exception {
        Path out = temp.resolve("out");
        CliRun run = run(Fixtures.gmail(), "get", "--id", "m2", "--out", out.toString());

        assertEquals(0, run.exit(), run.err());
        JsonObject headers = JsonParser.parseString(
                Files.readString(out.resolve("headers.json"), StandardCharsets.UTF_8)).getAsJsonObject();

        assertEquals("m2", headers.get("id").getAsString());
        assertEquals("t2", headers.get("threadId").getAsString());
        assertEquals(812, headers.get("sizeEstimate").getAsInt());
        assertEquals("1762630800000", headers.get("internalDateRaw").getAsString());
        assertEquals("2025-11-08T19:40:00Z", headers.get("internalDateIso").getAsString());
        assertEquals("[\"INBOX\"]", headers.get("labelIds").toString());
        assertEquals("Carol <carol@example.com>", header(headers, "From"));
        assertEquals("Body text", header(headers, "Subject"));
    }

    @Test
    void aPlainTextOnlyMessageStillGetsABodyTxt() throws Exception {
        Path out = temp.resolve("out");
        CliRun run = run(Fixtures.gmail(), "get", "--id", "m2", "--out", out.toString());

        assertEquals(0, run.exit(), run.err());
        assertEquals("Body text here.\r\n", Files.readString(out.resolve("body.txt"), StandardCharsets.UTF_8));
        assertFalse(Files.exists(out.resolve("attachments")), "no attachments: no attachments dir");
    }

    @Test
    void aBadIdGivesAClean404NotAStackTrace() throws Exception {
        Path out = temp.resolve("should-not-exist");
        CliRun run = run(Fixtures.gmail(), "get", "--id", "no-such-id", "--out", out.toString());

        assertEquals(2, run.exit(), run.err());
        assertTrue(run.err().contains("no message with id 'no-such-id'"), run.err());
        assertTrue(run.err().contains("404"), run.err());
        assertFalse(run.err().contains("Exception"), "stack traces must not reach the user\n" + run.err());
        assertFalse(Files.exists(out), "a failed get must not leave a folder behind");
    }

    @Test
    void refusesToOverwriteAnExistingFolder() throws Exception {
        Path out = temp.resolve("existing");
        Files.createDirectory(out);
        Files.writeString(out.resolve("keep.txt"), "precious");

        CliRun run = run(Fixtures.gmail(), "get", "--id", "m2", "--out", out.toString());

        assertEquals(4, run.exit(), run.err());
        assertTrue(run.err().contains("refusing to overwrite"), run.err());
        assertEquals("precious", Files.readString(out.resolve("keep.txt")));
        assertEquals(1, Files.list(out).count());
    }

    @Test
    void warnsWhenTheIdLooksLikeAWebUiHash() throws Exception {
        CliRun run = run(Fixtures.gmail(), "get", "--id", "FMfcHashFromBrowser", "--out", temp.resolve("x").toString());

        assertTrue(run.err().contains("web UI hash"), run.err());
        assertTrue(run.err().contains("lettre latest"), run.err());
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
