package lettre.cli;

import java.nio.file.Path;

import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import lettre.dump.MessageDumper;
import lettre.gmail.GmailApiException;
import lettre.gmail.GmailClient;
import lettre.gmail.GmailClientFactory;

@Command(name = "get", mixinStandardHelpOptions = true,
        description = "Write one message to a folder: message.eml, headers.json, body, attachments.")
public final class GetCommand extends GmailCommand {

    @Option(names = "--id", required = true, paramLabel = "API-ID",
            description = "API message id, from `lettre latest` (web UI FMfc... hashes do not work)")
    String id;

    @Option(names = "--out", paramLabel = "DIR",
            description = "output folder (default: ./mail-<id>)")
    Path out;

    public GetCommand(GmailClientFactory clientFactory) {
        super(clientFactory);
    }

    @Override
    protected Integer withClient(GmailClient client) {
        if (id.startsWith("FMfc")) {
            err().println("warning: '" + id + "' looks like a Gmail web UI hash, "
                    + "which the API does not accept. Get ids from `lettre latest`.");
        }
        Path target = out != null ? out : Path.of("mail-" + id);
        new MessageDumper(client).dump(id, target);
        out().println("written to " + target);
        return ExitCodes.OK;
    }

    @Override
    protected int apiError(GmailApiException e) {
        if (e.isNotFound()) {
            err().println("lettre: no message with id '" + id + "' (Gmail returned 404)");
            return ExitCodes.API_ERROR;
        }
        return super.apiError(e);
    }
}
