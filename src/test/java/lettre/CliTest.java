package lettre;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import picocli.CommandLine;

import lettre.gmail.JsonGmailClient;

/** Runs the real picocli command line end to end against the JSON-fed stub, capturing output. */
abstract class CliTest {

    private static final Logger logger = LoggerFactory.getLogger(CliTest.class);

    protected record CliRun(int exit, String out, String err) {
    }

    protected CliRun run(JsonGmailClient client, String... args) throws IOException {
        logger.info("lettre {}", String.join(" ", args));
        CommandLine cli = new Lettre(new FixedGmailClientFactory(client)).commandLine();
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
        ByteArrayOutputStream errBytes = new ByteArrayOutputStream();
        cli.setOut(new PrintWriter(new OutputStreamWriter(outBytes, StandardCharsets.UTF_8), true));
        cli.setErr(new PrintWriter(new OutputStreamWriter(errBytes, StandardCharsets.UTF_8), true));
        int exit = cli.execute(args);
        return new CliRun(exit,
                outBytes.toString(StandardCharsets.UTF_8),
                errBytes.toString(StandardCharsets.UTF_8));
    }
}
