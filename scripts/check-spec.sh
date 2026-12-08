#!/usr/bin/env bash
# Spec gate: a PR that changes production code must reference an existing spec.
#
# Input:
#   stdin      changed file paths, one per line (e.g. from `git diff --name-only base...head`)
#   PR_BODY    the pull request description; must contain a line `Spec: specs/NNN-name.md`
#   REPO_ROOT  where to look for spec files (default: current directory)
# Exit 0 = OK, 1 = missing/invalid spec.
set -euo pipefail

REPO_ROOT="${REPO_ROOT:-.}"
PR_BODY="${PR_BODY:-}"

is_production_code() {
  case "$1" in
    *.test.js|*.test.jsx|*.test.ts|*.test.tsx|frontend/src/setupTests.js) return 1 ;;
    backend/src/main/*|frontend/src/*|infra/*) return 0 ;;
    *) return 1 ;;
  esac
}

prod_files=()
while IFS= read -r file || [ -n "$file" ]; do
  [ -z "$file" ] && continue
  if is_production_code "$file"; then prod_files+=("$file"); fi
done

if [ "${#prod_files[@]}" -eq 0 ]; then
  echo "spec-check: no production code changed, so no spec required."
  exit 0
fi

echo "spec-check: production code changed:"
printf '  %s\n' "${prod_files[@]}"

# Only specs/NNN-lowercase-name.md counts; no README, template, or path tricks.
specs=$(printf '%s\n' "$PR_BODY" | tr -d '\r' \
  | grep -ioE '^[[:space:]]*spec:[[:space:]]*specs/[0-9]{3}-[a-z0-9-]+\.md[[:space:]]*$' \
  | sed -E 's/^[[:space:]]*[Ss][Pp][Ee][Cc]:[[:space:]]*//; s/[[:space:]]+$//' || true)

if [ -z "$specs" ]; then
  echo "spec-check: FAIL. Add a line 'Spec: specs/NNN-feature-name.md' to the PR description." >&2
  exit 1
fi

ok=1
while IFS= read -r spec; do
  if [ -f "$REPO_ROOT/$spec" ]; then
    echo "spec-check: found $spec"
  else
    echo "spec-check: FAIL. $spec does not exist in this branch." >&2
    ok=0
  fi
done <<< "$specs"

[ "$ok" = 1 ] && exit 0 || exit 1
