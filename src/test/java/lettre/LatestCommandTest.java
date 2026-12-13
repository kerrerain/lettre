package lettre;

import org.junit.jupiter.api.Test;

import lettre.gmail.JsonGmailClient;

import static org.assertj.core.api.Assertions.assertThat;

class LatestCommandTest extends CliTest {

    @Test
    void listsIdDateSenderAndSnippet() throws Exception {
        CliRun run = run(Fixtures.gmail(), "latest");

        assertThat(run.exit()).as("stderr: %s", run.err()).isZero();
        assertThat(run.out().trim().split("\n")).hasSize(2);
        assertThat(run.out()).contains("m1");
        assertThat(run.out()).contains("Sat, 8 Nov 2025 10:00:00 +0100");
        assertThat(run.out()).contains("Alice <alice@example.com>");
        assertThat(run.out()).contains("Q3 invoice attached");
    }

    @Test
    void missingSnippetAndSenderBecomeExplicitMarkers() throws Exception {
        CliRun run = run(Fixtures.gmail(), "latest");

        assertThat(run.out()).contains("(no snippet)");
        assertThat(run.out()).contains("(unknown sender)");
    }

    @Test
    void limitCapsTheList() throws Exception {
        CliRun run = run(Fixtures.gmail(), "latest", "--limit", "1");

        assertThat(run.exit()).as("stderr: %s", run.err()).isZero();
        assertThat(run.out()).contains("m1");
        assertThat(run.out()).doesNotContain("m_missing");
    }

    @Test
    void noMessagesPrintsANote() throws Exception {
        CliRun run = run(new JsonGmailClient().listResponse("{\"messages\":[]}"), "latest");

        assertThat(run.exit()).as("stderr: %s", run.err()).isZero();
        assertThat(run.out()).contains("no messages");
    }
}
