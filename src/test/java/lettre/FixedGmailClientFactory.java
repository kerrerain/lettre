package lettre;

import java.nio.file.Path;

import lettre.gmail.GmailClientFactory;
import lettre.gmail.GmailClient;
import lettre.gmail.JsonGmailClient;

/** Test factory: hands back a fixed JSON-fed client, ignoring the secret file. */
final class FixedGmailClientFactory implements GmailClientFactory {

    private final JsonGmailClient client;

    FixedGmailClientFactory(JsonGmailClient client) {
        this.client = client;
    }

    @Override
    public GmailClient open(Path clientSecretFile) {
        return client;
    }
}
