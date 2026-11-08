package lettre;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import lettre.gmail.JsonGmailClient;

/** Loads the fixed Gmail API JSON payloads from src/test/resources/gmail-fixtures. */
final class Fixtures {

    private Fixtures() {
    }

    /** Stub client serving every fixture the tests talk about. Unknown ids answer 404. */
    static JsonGmailClient gmail() throws IOException {
        return new JsonGmailClient()
                .listResponse(read("list.json"))
                .metadata("m1", read("meta-m1.json"))
                .metadata("m2", read("meta-m2.json"))
                .metadata("m_missing", read("meta-m-missing.json"))
                .full("m1", read("full-m1.json"))
                .full("m2", read("full-m2.json"))
                .raw("m1", read("raw-m1.json"))
                .raw("m2", read("raw-m2.json"))
                .attachment("m1", "att_inv1", read("attachment-m1-att_inv1.json"))
                .attachment("m1", "att_logo", read("attachment-m1-att_logo.json"));
    }

    static String read(String name) throws IOException {
        try (InputStream in = Fixtures.class.getResourceAsStream("/gmail-fixtures/" + name)) {
            if (in == null) {
                throw new IOException("missing fixture resource: " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** Raw bytes a base64url field of a fixture decodes to (for byte-for-byte comparisons). */
    static byte[] decode(String fixture, String field) throws IOException {
        JsonObject json = JsonParser.parseString(read(fixture)).getAsJsonObject();
        return Base64.getUrlDecoder().decode(json.get(field).getAsString());
    }
}
