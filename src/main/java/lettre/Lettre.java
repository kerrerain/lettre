package lettre;

import java.nio.file.Path;

import picocli.CommandLine;
import picocli.CommandLine.Command;

import lettre.auth.Auth;
import lettre.auth.ClientSecret;
import lettre.cli.GetCommand;
import lettre.cli.GmailClientFactory;
import lettre.cli.LatestCommand;
import lettre.gmail.GmailClient;
import lettre.gmail.GoogleGmailClient;

/**
 * lettre: read a Gmail mailbox through the API to learn what it actually gives you.
 * Scope is gmail.readonly; the OAuth token lives in ~/.lettre/.
 */
@Command(name = "lettre", mixinStandardHelpOptions = true, version = "lettre 0.1.0",
        description = "Exploration tool for a single Gmail mailbox (read-only):"
                + " use `latest` to list messages, `get` to dump one.")
public final class Lettre {

    private final GmailClientFactory clientFactory;

    public Lettre(GmailClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    /** Real factory: OAuth desktop flow around the Google Gmail client. */
    public static Lettre real() {
        return new Lettre(clientSecretFile -> {
            ClientSecret secret = ClientSecret.load(clientSecretFile);
            return new Auth().openGmailClient(secret);
        });
    }

    public CommandLine commandLine() {
        CommandLine root = new CommandLine(this);
        root.addSubcommand(new LatestCommand(clientFactory));
        root.addSubcommand(new GetCommand(clientFactory));
        return root;
    }

    public static void main(String[] args) {
        System.exit(real().commandLine().execute(args));
    }
}
