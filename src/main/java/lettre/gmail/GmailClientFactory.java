package lettre.gmail;

import java.nio.file.Path;

/** Factory seam: the real implementation does OAuth, tests hand back a JSON-fed stub. */
@FunctionalInterface
public interface GmailClientFactory {

    GmailClient open(Path clientSecretFile);
}
