package lettre.cli;

import java.nio.file.Path;

import picocli.CommandLine.Option;

/** Options shared by every subcommand. */
public class GlobalOptions {

    /**
     * Path to the OAuth client_secret.json. Resolution order: this option, then the
     * LETTRE_CLIENT_SECRET env var, then ~/.lettre/client_secret.json.
     */
    @Option(names = "--client-secret", paramLabel = "FILE",
            description = "OAuth client_secret.json path (default: $LETTRE_CLIENT_SECRET or ~/.lettre/client_secret.json)")
    Path clientSecret;

    Path resolveClientSecret() {
        if (clientSecret != null) {
            return clientSecret;
        }
        String env = System.getenv("LETTRE_CLIENT_SECRET");
        if (env != null && !env.isEmpty()) {
            return Path.of(env);
        }
        return Path.of(System.getProperty("user.home"), ".lettre", "client_secret.json");
    }
}
