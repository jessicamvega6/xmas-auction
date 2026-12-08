# Specs

Every feature starts here, **before** code. No PR that changes production code can merge
without referencing a spec in this folder (enforced by the `spec-check` CI job and branch protection).

## How to add a spec

1. Copy [`_TEMPLATE.md`](_TEMPLATE.md) to `NNN-short-name.md` (next free number, lowercase, dashes).
2. Fill in the acceptance criteria as `AC-n` Given/When/Then items.
3. Write tests that reference the criteria (`// AC-2`), and watch them fail.
4. Implement until they pass.
5. In the PR description, add a line: `Spec: specs/NNN-short-name.md`.

## What the gate checks

`scripts/check-spec.sh` runs on every PR. It **fails** when:

- the PR changes production code (`backend/src/main/**`, `frontend/src/**` except `*.test.*` and `setupTests.js`, or `infra/**`), **and**
- the PR description has no `Spec: specs/NNN-name.md` line, or the referenced file doesn't exist in the PR.

Docs-only, test-only, and CI-only PRs pass without a spec.

## Index

| Spec | Status |
|---|---|
| _(none yet)_ | |
