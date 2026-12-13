package lettre.gmail;

import java.nio.file.Path;

/** Real factory: loads the OAuth client secret and opens the Google Gmail client behind it. */
public final class OAuthGmailClientFactory implements GmailClientFactory {

    @Override
    public GmailClient open(Path clientSecretFile) {
        return new Auth().openGmailClient(ClientSecret.load(clientSecretFile));
    }
}
