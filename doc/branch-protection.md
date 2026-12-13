# Branch protection: keeping the security tests un-tamperable

This is the checklist that makes an AI agent's changes reviewable instead of trusted.
It is done once, in GitHub's settings; after that it enforces itself.

## What this protects

CI catches weakened production code (tests fail, check goes red).
It does not catch weakened tests, so the review gate exists for those:
a gutted test still passes, but it cannot reach `main` without a diff you approved.

`.github/CODEOWNERS` marks the security-critical files as owned by the repo owner,
so any PR touching them is flagged for review and cannot be merged without it:

- `TokenStore`, `LoopbackReceiver`, `Auth`, `ClientSecret` (the OAuth and token invariants)
- `TokenStoreTest`, `LoopbackReceiverTest` (the tests pinning those invariants)

## Setup (GitHub web UI, repo Settings, Branches)

Branch protection rule for `main`, configured as follows:

1. Require a pull request before merging.
   - Required approvals: 1. Direct pushes to `main` are then impossible, agent included.
2. Require review from Code Owners.
   - This is what turns the CODEOWNERS file into a hard gate on the six files above.
3. Require status checks to pass: `check` (the workflow in `.github/workflows/check.yml`).
   - Add it after the first run of the workflow, once GitHub knows the check by name.
4. Block force pushes and deletions.
   - No rewriting history to smuggle a change past the gate.

Free plan caveat: these settings are only available on public repos or paid plans.
On a private free-tier repo, the fallback is discipline: never let an agent push to
`main` directly, always ask for a PR or a local diff to review.

## Reviewing an agent's PR

- Red check: read the failure, fix the code, never the test.
- Green check: open the "Files changed" tab. Anything under `lettre/gmail/`
  or matching `*Test*` gets read line by line before approval.
- In the two security tests, the smell to look for needs no security expertise:
  removed assertions, changed expected values (e.g. `rw-------` to anything else),
  removed setup lines, `@Disabled`, or tests that got shorter.
- A diff that only touches unrelated code is fine to approve quickly.

## Optional next step

PIT mutation testing on `lettre.gmail` (verify the tests actually fail when the
invariant code is mutated). Run it, note the baseline score, and re-run after
agent sessions: a score drop means a test or a code path got softer.
