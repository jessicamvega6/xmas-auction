# Specs

Every feature starts here, **before** code. No PR that changes production code can merge
without referencing a spec in this folder whose acceptance criteria are all covered by tests
(enforced by the `spec-check` CI job and branch protection).

## How to add a spec

1. Copy [`_TEMPLATE.md`](_TEMPLATE.md) to `NNN-short-name.md` (next free number, lowercase, dashes).
2. Write the acceptance criteria as Given/When/Then items with IDs **`AC-NNN-n`**, where `NNN` is the spec's
   own number (e.g. `AC-001-1`, `AC-001-2` in `001-setup-and-join.md`).
3. Write tests and tag each one with the criteria it checks in a comment (`// AC-001-2`). Watch them fail.
4. Implement until they pass.
5. In the PR description, add a line: `Spec: specs/NNN-short-name.md`.

## What the gate checks

`scripts/check-spec.sh` runs on every PR (tests: `scripts/test-check-spec.sh`).

**On every PR:**
- Every `AC-NNN-n` tag in a test must exist in `specs/NNN-*.md`. This stops tags from going stale when a spec changes.

**When the PR changes production code** (`backend/src/main/**`, `frontend/src/**` except `*.test.*` and `setupTests.js`, or `infra/**`):
1. The PR description names at least one spec: `Spec: specs/NNN-name.md`. The file must exist; `README.md`, `_TEMPLATE.md` and `../` paths don't count.
2. At least one named spec is **added or changed in this PR**. You can't reuse an old spec for new behaviour; a bug fix adds a criterion describing the fix.
3. Each named spec defines at least one criterion of its own (`AC-NNN-n`).
4. **Each of those criteria is tagged in at least one test file** (`backend/src/test/**` or `frontend/src/**/*.test.*`).
   CI's `backend` and `frontend` jobs must also pass, so every criterion has a test that passes.

Docs-only, test-only and CI-only PRs don't need a spec, but the stale-tag check still applies.

**What it can't check:** whether a tagged test really verifies its criterion, or whether a skipped test
(`@Disabled`, `it.skip`) carries a tag. That's for the reviewer.

## Index

| Spec | Status |
|---|---|
| [000-remove-template-sample](000-remove-template-sample.md) | Implemented |
| [001-setup-and-join](001-setup-and-join.md) | Implemented (deploy pending) |
| [002-start-and-record-sale](002-start-and-record-sale.md) | Implemented |
| [003-player-view](003-player-view.md) | Implemented |
| [004-undo-and-reset](004-undo-and-reset.md) | Implemented |
| [005-manage-players](005-manage-players.md) | Implemented |
