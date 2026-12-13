package lettre.cli;

import java.util.List;

import com.google.api.services.gmail.model.Message;

import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import lettre.gmail.GmailClient;
import lettre.gmail.GmailClientFactory;
import lettre.gmail.Payloads;

@Command(name = "latest", mixinStandardHelpOptions = true,
        description = "List the most recent messages: API id, date, sender, snippet.")
public final class LatestCommand extends GmailCommand {

    @Option(names = "--limit", defaultValue = "10", paramLabel = "N",
            description = "how many messages (default: ${DEFAULT-VALUE}, Gmail returns newest first)")
    int limit;

    public LatestCommand(GmailClientFactory clientFactory) {
        super(clientFactory);
    }

    @Override
    protected Integer withClient(GmailClient client) {
        List<String> ids = client.listRecentMessageIds(limit);
        if (ids.isEmpty()) {
            out().println("no messages");
            return ExitCodes.OK;
        }
        List<Message> metadataBatch = client.getMetadata(ids);
        for (Message metadata : metadataBatch) {
            String date = orMissing(Payloads.header(metadata.getPayload(), "Date"), "(no date)");
            String from = orMissing(Payloads.header(metadata.getPayload(), "From"), "(unknown sender)");
            String snippet = orMissing(metadata.getSnippet(), "(no snippet)");
            out().printf("%-18s  %-26s  %-32s  %s%n",
                    metadata.getId(), date, max32(from), max64(snippet));
        }
        return ExitCodes.OK;
    }

    private static String orMissing(String value, String fallback) {
        return value == null || value.isEmpty() ? fallback : value;
    }

    private static String max32(String value) {
        return value.length() <= 32 ? value : value.substring(0, 29) + "...";
    }

    private static String max64(String value) {
        return value.length() <= 64 ? value : value.substring(0, 61) + "...";
    }
}
