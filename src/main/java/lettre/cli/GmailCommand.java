package lettre.cli;

import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.concurrent.Callable;

import picocli.CommandLine;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;

import lettre.dump.UsageException;
import lettre.gmail.AuthFailedException;
import lettre.gmail.GmailApiException;
import lettre.gmail.GmailClient;
import lettre.gmail.GmailClientFactory;

/**
 * Shared plumbing for all commands: opens the Gmail client from the --client-secret option,
 * runs the command body and maps the known exception families to printed one-liners + exit codes.
 */
public abstract class GmailCommand implements Callable<Integer> {

    @Spec
    protected CommandSpec spec;

    @CommandLine.Mixin
    protected GlobalOptions globalOptions;

    private final GmailClientFactory clientFactory;

    protected GmailCommand(GmailClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    /** Command body; the returned int is the process exit code. */
    protected abstract Integer withClient(GmailClient client);

    @Override
    public final Integer call() {
        try (GmailClient client = clientFactory.open(globalOptions.resolveClientSecret())) {
            return withClient(client);
        } catch (GmailApiException e) {
            return apiError(e);
        } catch (UsageException e) {
            err().println("lettre: " + firstLine(e));
            return ExitCodes.USAGE_ERROR;
        } catch (AuthFailedException e) {
            err().println("lettre: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
            return ExitCodes.AUTH_ERROR;
        } catch (UncheckedIOException e) {
            err().println("lettre: file error: " + firstLine(e));
            return ExitCodes.IO_ERROR;
        }
    }

    protected int apiError(GmailApiException e) {
        err().println("lettre: Gmail API error"
                + (e.status == 0 ? "" : " (HTTP " + e.status + ")") + ": " + e.getMessage());
        return ExitCodes.API_ERROR;
    }

    protected CommandLine commandLine() {
        return spec.commandLine();
    }

    protected PrintWriter out() {
        return commandLine().getOut();
    }

    protected PrintWriter err() {
        return commandLine().getErr();
    }

    private static String firstLine(Exception e) {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage().split("\n", 2)[0];
    }
}
