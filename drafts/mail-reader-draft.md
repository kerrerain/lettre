# Mail reader draft

Goal: hack to learn what the Gmail API gives me for a single mail, and define what I can do with the extracted data. Exploration tool, not a product.

Stack: Java + picocli (CLI, manual trigger), JUnit 5 Jupiter, Gradle.

## Commands

```
lettre latest --limit 10
-> prints API id, date, sender, snippet (source of message IDs)

lettre get --id <api-id> --out ./mail-<id>/
```

Input is always the API message id, taken from `latest`. Web UI hashes (FMfc...) are not usable with the API and no conversion is attempted.

## `get` output folder

```
mail-<id>/
|-- message.eml        <- format=raw, byte-for-byte original (hidden headers included)
|-- headers.json       <- parsed metadata (from format=full)
|-- body.txt / body.html
`-- attachments/       <- decoded real files, inline images included
```

Both raw and exploded serve the goal: raw shows what the API hands over, exploded teaches MIME structure and the raw vs full tradeoffs.

## Auth

OAuth desktop flow, scope `gmail.readonly` only. Token cached at `~/.lettre/` with 0600 permissions. Revocable any time from Google account security page. First run does the browser consent dance.

## Tests

JUnit 5. Test seam: stub the Gmail client with fixed API JSON payloads, drive the picocli commands end to end, assert on the output folder. No mocking framework unless a need shows up.

Covered:
- raw mode writes message.eml and headers.json correctly
- bad id -> clean 404 error, not a stack trace
- output folder: creates it, refuses to overwrite existing
- exploded mode (once implemented): MIME walk, filename collisions, decoding
- latest: formats sender/snippet, handles missing snippet

## Known edge cases

- attachments need a second endpoint (attachments.get) even after format=full
- inline images are MIME parts with an attachmentId
- odd charsets / base64 quirks in parts

## Out of scope for now

Defining what to do with the extracted data. Keep the tool lean until real output folders have been seen.
