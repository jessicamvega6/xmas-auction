#!/usr/bin/env bash
# Tests for check-spec.sh. Run: scripts/test-check-spec.sh
set -uo pipefail
cd "$(dirname "$0")/.."

SCRIPT="$PWD/scripts/check-spec.sh"
fails=0
FIXTURE=""
ROOTS=()
trap 'rm -rf "${ROOTS[@]}"' EXIT

# --- fixture helpers ---------------------------------------------------------
# Each case starts from a fresh, empty fake repo.
fresh() {
  FIXTURE="$(mktemp -d)"
  ROOTS+=("$FIXTURE")
  mkdir -p "$FIXTURE/specs" "$FIXTURE/backend/src/test/java" "$FIXTURE/frontend/src" "$FIXTURE/backend/src/main/java"
  touch "$FIXTURE/specs/_TEMPLATE.md" "$FIXTURE/specs/README.md"
}
# spec <NNN> [AC ids...]: write specs/NNN-demo.md listing those criteria
spec() {
  local n="$1"; shift
  { echo "# $n: Demo"; echo; echo "## Acceptance criteria"; for ac in "$@"; do echo "- **$ac:** Given x, when y, then z."; done; } \
    > "$FIXTURE/specs/$n-demo.md"
}
# backend_test / frontend_test / main_code [tags...]: write a file whose comments tag those ids
backend_test()  { printf '// %s\n' "$@" > "$FIXTURE/backend/src/test/java/DemoTest.java"; }
frontend_test() { printf '// %s\n' "$@" > "$FIXTURE/frontend/src/Demo.test.jsx"; }
main_code()     { printf '// %s\n' "$@" > "$FIXTURE/backend/src/main/java/Demo.java"; }

# expect <exit-code> <description> <changed-files> <pr-body>
expect() {
  local want="$1" desc="$2" files="$3" body="$4"
  printf '%s' "$files" | PR_BODY="$body" REPO_ROOT="$FIXTURE" "$SCRIPT" >/dev/null 2>&1
  local got=$?
  if [ "$got" = "$want" ]; then
    echo "PASS  $desc"
  else
    echo "FAIL  $desc (expected exit $want, got $got)"
    fails=$((fails + 1))
  fi
}

BACKEND=$'backend/src/main/java/com/xmasauction/service/AuctionService.java\n'
FRONTEND=$'frontend/src/App.jsx\n'
INFRA=$'infra/template.yaml\n'
SPEC1=$'specs/001-demo.md\n'
BODY1="Spec: specs/001-demo.md"

echo "== Which changes need a spec"
fresh; expect 0 "docs-only change needs no spec"          $'README.md\ndocs/PLAN.md\n'                              ""
fresh; expect 0 "backend test-only change needs no spec"  $'backend/src/test/java/X.java\n'                          ""
fresh; expect 0 "frontend test-only change needs no spec" $'frontend/src/App.test.jsx\nfrontend/src/setupTests.js\n' ""
fresh; expect 0 "CI-only change needs no spec"            $'.github/workflows/ci.yml\n'                              ""
fresh; expect 0 "no changed files needs no spec"          ""                                                         ""

echo "== The PR must name a real spec"
fresh; expect 1 "backend code without spec fails"         "$BACKEND"   ""
fresh; expect 1 "frontend code without spec fails"        "$FRONTEND"  ""
fresh; expect 1 "infra code without spec fails"           "$INFRA"     ""
fresh; expect 1 "spec reference to missing file fails"    "$BACKEND"   "Spec: specs/999-does-not-exist.md"
fresh; expect 1 "referencing the template is not a spec"  "$BACKEND"   "Spec: specs/_TEMPLATE.md"
fresh; expect 1 "specs/README.md is not a spec"           "$BACKEND"   "Spec: specs/README.md"
fresh; spec 001 AC-001-1; backend_test AC-001-1
       expect 1 "path traversal is not a spec"            "$BACKEND$SPEC1" "Spec: specs/../001-demo.md"

echo "== Traceability: the spec must have criteria, each covered by a test"
fresh; spec 001
       expect 1 "spec with no acceptance criteria fails"  "$BACKEND$SPEC1" "$BODY1"
fresh; spec 001 AC-002-1; backend_test AC-002-1
       expect 1 "criteria numbered for another spec don't count" "$BACKEND$SPEC1" "$BODY1"
fresh; spec 001 AC-001-1 AC-001-2; backend_test AC-001-1
       expect 1 "criterion with no test fails"            "$BACKEND$SPEC1" "$BODY1"
fresh; spec 001 AC-001-1 AC-001-2; main_code AC-001-1 AC-001-2
       expect 1 "tag in production code is not a test"    "$BACKEND$SPEC1" "$BODY1"
fresh; spec 001 AC-001-1 AC-001-12; backend_test AC-001-12
       expect 1 "AC-001-12 does not cover AC-001-1"       "$BACKEND$SPEC1" "$BODY1"
fresh; spec 001 AC-001-1 AC-001-2; backend_test AC-001-1 AC-001-2
       expect 0 "all criteria covered by backend tests passes" "$BACKEND$SPEC1" $'Adds things\n\nSpec: specs/001-demo.md'
fresh; spec 001 AC-001-1 AC-001-2; backend_test AC-001-1; frontend_test AC-001-2
       expect 0 "frontend tests count as coverage"        "$FRONTEND$SPEC1" "$BODY1"
fresh; spec 001 AC-001-1; backend_test AC-001-1
       expect 0 "spec line is case-insensitive"           "$FRONTEND$SPEC1" "spec: specs/001-demo.md"
fresh; spec 001 AC-001-1; backend_test AC-001-1
       expect 0 "Windows line endings in PR body"         "$INFRA$SPEC1"    $'Spec: specs/001-demo.md\r\n'

echo "== The spec must be part of this PR (no reusing an old spec)"
fresh; spec 001 AC-001-1; backend_test AC-001-1
       expect 1 "unchanged old spec fails"                "$BACKEND"   "$BODY1"
fresh; spec 001 AC-001-1; spec 002 AC-002-1; backend_test AC-001-1 AC-002-1
       expect 0 "two specs, one changed in this PR, passes" "$BACKEND"$'specs/002-demo.md\n' $'Spec: specs/001-demo.md\nSpec: specs/002-demo.md'
fresh; spec 001 AC-001-1; spec 002 AC-002-1 AC-002-2; backend_test AC-001-1 AC-002-1
       expect 1 "two specs, second not fully covered, fails" "$BACKEND$SPEC1" $'Spec: specs/001-demo.md\nSpec: specs/002-demo.md'

echo "== No stale tags: tests may only cite criteria that exist (checked on every PR)"
fresh; spec 001 AC-001-1; backend_test AC-001-1 AC-001-9
       expect 1 "test citing a removed criterion fails, even docs-only" $'docs/PLAN.md\n' ""
fresh; backend_test AC-007-1
       expect 1 "test citing a spec that doesn't exist fails" $'docs/PLAN.md\n' ""
fresh; spec 001 AC-001-1; frontend_test AC-001-1
       expect 0 "valid tags on a docs-only PR pass"       $'docs/PLAN.md\n' ""

echo
if [ "$fails" -gt 0 ]; then
  echo "$fails test(s) failed"
  exit 1
fi
echo "All tests passed"
