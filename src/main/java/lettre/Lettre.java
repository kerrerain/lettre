package lettre;

import java.nio.file.Path;

import picocli.CommandLine;
import picocli.CommandLine.Command;

import lettre.cli.GetCommand;
import lettre.cli.LatestCommand;
import lettre.gmail.GmailClientFactory;
import lettre.gmail.OAuthGmailClientFactory;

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
        return new Lettre(new OAuthGmailClientFactory());
    }

    public CommandLine commandLine() {
        CommandLine root = new CommandLine(this);
        root.addSubcommand(new LatestCommand(clientFactory));
        root.addSubcommand(new GetCommand(clientFactory));
        return root;
    }

    static void main(String[] args) {
        System.exit(real().commandLine().execute(args));
    }
}
