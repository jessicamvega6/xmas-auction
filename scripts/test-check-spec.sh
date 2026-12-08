#!/usr/bin/env bash
# Tests for check-spec.sh. Run: scripts/test-check-spec.sh
set -uo pipefail
cd "$(dirname "$0")/.."

SCRIPT="$PWD/scripts/check-spec.sh"
fails=0

# Fixture repo with one real spec, so tests don't depend on which specs exist.
FIXTURE="$(mktemp -d)"
trap 'rm -rf "$FIXTURE"' EXIT
mkdir -p "$FIXTURE/specs"
touch "$FIXTURE/specs/001-demo.md" "$FIXTURE/specs/_TEMPLATE.md" "$FIXTURE/specs/README.md"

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

expect 0 "docs-only change needs no spec"          $'README.md\ndocs/PLAN.md\n'                                ""
expect 0 "backend test-only change needs no spec"  $'backend/src/test/java/X.java\n'                            ""
expect 0 "frontend test-only change needs no spec" $'frontend/src/App.test.jsx\nfrontend/src/setupTests.js\n'   ""
expect 0 "CI-only change needs no spec"            $'.github/workflows/ci.yml\n'                                ""
expect 0 "no changed files needs no spec"          ""                                                           ""
expect 1 "backend code without spec fails"         "$BACKEND"   ""
expect 1 "frontend code without spec fails"        "$FRONTEND"  ""
expect 1 "infra code without spec fails"           "$INFRA"     ""
expect 1 "spec reference to missing file fails"    "$BACKEND"   "Spec: specs/999-does-not-exist.md"
expect 1 "referencing the template is not a spec"  "$BACKEND"   "Spec: specs/_TEMPLATE.md"
expect 1 "specs/README.md is not a spec"           "$BACKEND"   "Spec: specs/README.md"
expect 1 "path traversal is not a spec"            "$BACKEND"   "Spec: specs/../001-demo.md"
expect 0 "backend code with existing spec passes"  "$BACKEND"   $'Adds things\n\nSpec: specs/001-demo.md'
expect 0 "spec line is case-insensitive"           "$FRONTEND"  "spec: specs/001-demo.md"
expect 0 "Windows line endings in PR body"         "$INFRA"     $'Spec: specs/001-demo.md\r\n'

echo
if [ "$fails" -gt 0 ]; then
  echo "$fails test(s) failed"
  exit 1
fi
echo "All tests passed"
