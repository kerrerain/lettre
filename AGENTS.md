# lettre — reading a Gmail mailbox through the API

Exploration CLI, read-only (`gmail.readonly`). Spec lives in `drafts/mail-reader-draft.md`,
the bigger picture in `drafts/architecture-draft.md`. Java 25 LTS via Gradle toolchain.

## Commands

- `./gradlew test` — JUnit 5, run through the picocli commands against JSON fixtures.
- `./gradlew check` — tests + PMD + CPD. Must stay green.
- `./gradlew cpd` — duplication report at `build/reports/cpd.txt`.
- `./gradlew run --args="latest --limit 10"` / `installDist` for the real CLI.

## Quality gates (PMD + CPD)

- PMD rule set: `config/pmd.xml`, curated to high-signal rules (dead code, null-handling
  bugs). Add rules by reference, do not include whole categories: the broad ones drown in
  style noise and `LooseCoupling` false-positives on the generated Gmail model classes.
- CPD fails the build on duplicated token runs >= 75 tokens across `src/`. Refactor the
  duplication; do not raise the threshold.
- Known blind spot: PMD only flags unused *private* members. Unused public methods
  (e.g. helpers left in `Payloads`) pass every gate; IntelliJ's "Unused declaration"
  inspection finds them.

## Conventions worth keeping

- `lettre.gmail` is a single package hiding everything behind a small public surface:
  `GmailClient`, `GmailClientFactory`, `OAuthGmailClientFactory`, `GmailApiException`,
  `AuthFailedException`, `Payloads`. The rest (OAuth flow, token store, loopback receiver,
  the Google-backed client) is package-private. `JsonGmailClient` lives in the test sources,
  fed with real API response JSON from `src/test/resources/gmail-fixtures/`; no mocking
  framework. `GmailClient` is the one seam: the interface is batch-shaped on purpose —
  go through Gmail's batch endpoint because there is no bulk endpoint — one HTTP round
  trip instead of N+1. Quota still scales with the number of messages fetched.
- OAuth: `LoopbackReceiver` generates a random `state` and rejects mismatching
  redirects — any change to the flow must keep that check (anti token-substitution).
  The token file must be created 0600 atomically (`TokenStore.writeOwnerOnly`);
  never write-then-chmod.
- Every error the user can act on maps to a one-liner + exit code in `GmailCommand`;
  bad ids must not leave half-written output folders.
