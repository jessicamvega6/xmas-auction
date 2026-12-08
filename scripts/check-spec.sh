#!/usr/bin/env bash
# Spec gate: a PR that changes production code must reference a spec, and the spec must be
# traceable to tests.
#
# Input:
#   stdin      changed file paths, one per line (e.g. from `git diff --name-only base...head`)
#   PR_BODY    the pull request description; must contain a line `Spec: specs/NNN-name.md`
#   REPO_ROOT  the checked-out PR branch (default: current directory)
#
# Rules (see specs/README.md):
#   Always:            every AC-NNN-n tag in a test must exist in spec NNN (no stale tags).
#   Production change: the PR names >= 1 spec (specs/NNN-name.md) that exists;
#                      >= 1 named spec is added or changed in this PR;
#                      each named spec has >= 1 criterion of its own (AC-NNN-n);
#                      each of those criteria is tagged in at least one test file.
# Exit 0 = OK, 1 = gate failed.
set -euo pipefail

REPO_ROOT="${REPO_ROOT:-.}"
PR_BODY="${PR_BODY:-}"
ok=1
fail() { echo "spec-check: FAIL. $*" >&2; ok=0; }

is_production_code() {
  case "$1" in
    *.test.js|*.test.jsx|*.test.ts|*.test.tsx|frontend/src/setupTests.js) return 1 ;;
    backend/src/main/*|frontend/src/*|infra/*) return 0 ;;
    *) return 1 ;;
  esac
}

# All test files in the branch: backend tests, and *.test.* files in the frontend.
test_files() {
  {
    [ -d "$REPO_ROOT/backend/src/test" ] && find "$REPO_ROOT/backend/src/test" -type f
    [ -d "$REPO_ROOT/frontend/src" ] && find "$REPO_ROOT/frontend/src" -type f \
      \( -name '*.test.js' -o -name '*.test.jsx' -o -name '*.test.ts' -o -name '*.test.tsx' \)
  } 2>/dev/null || true
}

# Every AC id tagged anywhere in the tests, one per line, deduplicated.
tagged_ids() {
  test_files | while IFS= read -r f; do grep -oE 'AC-[0-9]{3}-[0-9]+' "$f" || true; done | sort -u
}

# The criteria a spec file defines for itself: AC-<its own number>-n.
spec_ids() {
  local file="$1" num
  num=$(basename "$file" | cut -c1-3)
  grep -oE "AC-$num-[0-9]+" "$file" | sort -u || true
}

TAGS=$(tagged_ids)

# --- Always: no stale tags ---------------------------------------------------
while IFS= read -r tag; do
  [ -z "$tag" ] && continue
  num=$(echo "$tag" | cut -d- -f2)
  spec_file=$(ls "$REPO_ROOT"/specs/"$num"-*.md 2>/dev/null | head -1 || true)
  if [ -z "$spec_file" ]; then
    fail "a test cites $tag, but there is no specs/$num-*.md."
  elif ! spec_ids "$spec_file" | grep -qxF "$tag"; then
    fail "a test cites $tag, but $(basename "$spec_file") does not define it (stale tag?)."
  fi
done <<< "$TAGS"

# --- Which files changed -------------------------------------------------------
changed=()
prod_files=()
while IFS= read -r file || [ -n "$file" ]; do
  [ -z "$file" ] && continue
  changed+=("$file")
  if is_production_code "$file"; then prod_files+=("$file"); fi
done

if [ "${#prod_files[@]}" -eq 0 ]; then
  [ "$ok" = 1 ] && echo "spec-check: no production code changed, so no spec required."
  [ "$ok" = 1 ] && exit 0 || exit 1
fi

echo "spec-check: production code changed:"
printf '  %s\n' "${prod_files[@]}"

# --- The PR names a real spec --------------------------------------------------
# Only specs/NNN-lowercase-name.md counts; no README, template, or path tricks.
specs=$(printf '%s\n' "$PR_BODY" | tr -d '\r' \
  | grep -ioE '^[[:space:]]*spec:[[:space:]]*specs/[0-9]{3}-[a-z0-9-]+\.md[[:space:]]*$' \
  | sed -E 's/^[[:space:]]*[Ss][Pp][Ee][Cc]:[[:space:]]*//; s/[[:space:]]+$//' || true)

if [ -z "$specs" ]; then
  fail "add a line 'Spec: specs/NNN-feature-name.md' to the PR description."
  exit 1
fi

spec_in_pr=0
while IFS= read -r spec; do
  if [ ! -f "$REPO_ROOT/$spec" ]; then
    fail "$spec does not exist in this branch."
    continue
  fi
  echo "spec-check: found $spec"

  for f in "${changed[@]}"; do [ "$f" = "$spec" ] && spec_in_pr=1; done

  # --- Traceability: criteria exist, and each one is tagged in a test ---------
  ids=$(spec_ids "$REPO_ROOT/$spec")
  if [ -z "$ids" ]; then
    num=$(basename "$spec" | cut -c1-3)
    fail "$spec has no acceptance criteria. Add items like '**AC-$num-1:** Given …, when …, then …'."
    continue
  fi
  while IFS= read -r id; do
    if printf '%s\n' "$TAGS" | grep -qxF "$id"; then
      echo "spec-check:   $id covered"
    else
      fail "$id in $spec has no test. Tag a test with '// $id'."
    fi
  done <<< "$ids"
done <<< "$specs"

if [ "$spec_in_pr" = 0 ]; then
  fail "none of the referenced specs is added or changed in this PR. New behaviour (or a bug fix) needs a new or updated acceptance criterion."
fi

[ "$ok" = 1 ] && exit 0 || exit 1
