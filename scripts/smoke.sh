#!/usr/bin/env bash
# Read-only check of the live API after a deploy. It changes no data.
# Usage: ADMIN_TOKEN=<token> scripts/smoke.sh https://<id>.lambda-url.<region>.on.aws
set -euo pipefail
API="${1:?Usage: ADMIN_TOKEN=... scripts/smoke.sh <api-url>}"; API="${API%/}"
: "${ADMIN_TOKEN:?Set ADMIN_TOKEN}"
check() { # expected-status description curl-args...
  local want="$1" what="$2"; shift 2
  local got; got=$(curl -s -o /dev/null -w '%{http_code}' "$@")
  if [ "$got" = "$want" ]; then echo "ok   $what ($got)"; else echo "FAIL $what: wanted $want, got $got"; exit 1; fi
}
check 200 "public game"            "$API/api/game"
check 401 "admin without token"    "$API/api/admin/game"
check 200 "admin with token"       -H "X-Admin-Token: $ADMIN_TOKEN" "$API/api/admin/game"
check 400 "join with a bad PIN"    -X POST -H 'Content-Type: application/json' -d '{"name":"x","pin":"1"}' "$API/api/players"
echo "Smoke check passed."
