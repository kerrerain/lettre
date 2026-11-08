package lettre;

import org.junit.jupiter.api.Test;

import lettre.gmail.JsonGmailClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LatestCommandTest extends CliTest {

    @Test
    void listsIdDateSenderAndSnippet() throws Exception {
        CliRun run = run(Fixtures.gmail(), "latest");

        assertEquals(0, run.exit(), run.err());
        assertEquals(2, run.out().trim().split("\n").length, run.out());
        assertTrue(run.out().contains("m1"), run.out());
        assertTrue(run.out().contains("Sat, 8 Nov 2025 10:00:00 +0100"), run.out());
        assertTrue(run.out().contains("Alice <alice@example.com>"), run.out());
        assertTrue(run.out().contains("Q3 invoice attached"), run.out());
    }

    @Test
    void missingSnippetAndSenderBecomeExplicitMarkers() throws Exception {
        CliRun run = run(Fixtures.gmail(), "latest");

        assertTrue(run.out().contains("(no snippet)"), run.out());
        assertTrue(run.out().contains("(unknown sender)"), run.out());
    }

    @Test
    void limitCapsTheList() throws Exception {
        CliRun run = run(Fixtures.gmail(), "latest", "--limit", "1");

        assertEquals(0, run.exit(), run.err());
        assertTrue(run.out().contains("m1"), run.out());
        assertFalse(run.out().contains("m_missing"), run.out());
    }

    @Test
    void noMessagesPrintsANote() throws Exception {
        CliRun run = run(new JsonGmailClient().listResponse("{\"messages\":[]}"), "latest");

        assertEquals(0, run.exit(), run.err());
        assertTrue(run.out().contains("no messages"), run.out());
    }
}
