#!/usr/bin/env bash
#
# Upload this project's Postman collection to your Postman account via the Postman API,
# so the collection in the Postman app always matches postman/*.postman_collection.json.
#
#   postman/sync-postman.sh            sync if the file changed since the last sync
#   postman/sync-postman.sh --force    sync even if unchanged
#   postman/sync-postman.sh --hook     same as no flag, but prints a Claude Code hook JSON message
#                                      (used by the Stop hook in .claude/settings.json)
#
# API key (never stored in the repo), first match wins:
#   1. env var POSTMAN_API_KEY
#   2. macOS Keychain item "postman-api-key":
#        security add-generic-password -a "$USER" -s postman-api-key -w
#      (prompts for the key; create the key in Postman: avatar -> Settings -> API keys)
# Optional: POSTMAN_WORKSPACE_ID to create the collection in a specific workspace (default: your default workspace).
#
# Which Postman collection is updated: the one remembered in postman/.sync-state; otherwise the single collection
# in your account with the same name as the file's info.name (e.g. one you imported by hand); otherwise a new one
# is created. The upload REPLACES the collection in Postman: edits made only in the Postman app are overwritten.
#
set -euo pipefail

API="https://api.getpostman.com"
MODE="normal"
for arg in "$@"; do
    case "$arg" in
        --force) MODE="force" ;;
        --hook) HOOK=1 ;;
        -h|--help) sed -n '3,22p' "$0" | sed 's/^# \{0,1\}//'; exit 0 ;;
        *) echo "unknown option: $arg" >&2; exit 2 ;;
    esac
done
HOOK="${HOOK:-0}"

DIR="$(cd "$(dirname "$0")" && pwd)"
STATE="$DIR/.sync-state"

# Report a result. In hook mode: JSON systemMessage on stdout (shown in Claude Code); otherwise plain text.
report() {
    local msg="$1" status="${2:-0}"
    if [ "$HOOK" = "1" ]; then
        python3 -c 'import json,sys; print(json.dumps({"systemMessage": sys.argv[1]}))' "$msg"
        exit 0   # never block Claude Code on a sync problem
    fi
    if [ "$status" = "0" ]; then echo "$msg"; else echo "$msg" >&2; fi
    exit "$status"
}

# ---------- collection file ----------
shopt -s nullglob
files=("$DIR"/*.postman_collection.json)
shopt -u nullglob
[ "${#files[@]}" -eq 1 ] || report "Postman sync: expected exactly one postman/*.postman_collection.json, found ${#files[@]}" 1
FILE="${files[0]}"

NAME="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["info"]["name"])' "$FILE" 2>/dev/null)" \
    || report "Postman sync: $(basename "$FILE") is not valid collection JSON; not uploaded" 1
HASH="$(shasum -a 256 "$FILE" | cut -d' ' -f1)"

SAVED_UID=""; SAVED_HASH=""
if [ -f "$STATE" ]; then
    read -r SAVED_UID SAVED_HASH < "$STATE" || true
fi

if [ "$MODE" != "force" ] && [ "$HASH" = "$SAVED_HASH" ]; then
    [ "$HOOK" = "1" ] && exit 0      # silent when nothing changed
    report "Postman sync: '$NAME' unchanged since last sync"
fi

# ---------- API key ----------
KEY="${POSTMAN_API_KEY:-}"
if [ -z "$KEY" ] && command -v security >/dev/null 2>&1; then
    KEY="$(security find-generic-password -s postman-api-key -w 2>/dev/null || true)"
fi
if [ -z "$KEY" ]; then
    # In hook mode, mention the missing key only once per collection version instead of after every turn.
    NOTIFIED="$DIR/.sync-nokey-notified"
    if [ "$HOOK" = "1" ] && [ "$(cat "$NOTIFIED" 2>/dev/null)" = "$HASH" ]; then exit 0; fi
    [ "$HOOK" = "1" ] && echo "$HASH" > "$NOTIFIED"
    report "Postman sync: '$NAME' changed but no Postman API key is set (env POSTMAN_API_KEY or Keychain item 'postman-api-key'); see postman/sync-postman.sh --help" 1
fi
rm -f "$DIR/.sync-nokey-notified"

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

# api METHOD PATH [BODY_FILE] -> prints HTTP status; response body in $TMP/resp.json.
# The key is passed on stdin (-H @-) so it never appears in the process list.
api() {
    local method="$1" path="$2" body="${3:-}"
    local args=(-sS --max-time 30 -o "$TMP/resp.json" -w '%{http_code}' -X "$method" -H @- "$API$path")
    [ -n "$body" ] && args+=(-H 'Content-Type: application/json' --data-binary "@$body")
    printf 'X-Api-Key: %s\n' "$KEY" | curl "${args[@]}" || echo "000"
}

api_error() {
    python3 -c 'import json,sys
try:
    e = json.load(open(sys.argv[1])).get("error", {})
    print(e.get("message") or e.get("name") or "unknown error")
except Exception:
    print("no response")' "$TMP/resp.json"
}

# Request body: {"collection": <file contents>}
python3 -c 'import json,sys; json.dump({"collection": json.load(open(sys.argv[1]))}, open(sys.argv[2], "w"))' \
    "$FILE" "$TMP/body.json"

# ---------- find the collection to update ----------
find_uid_by_name() {
    local code; code="$(api GET /collections)"
    [ "$code" = "200" ] || report "Postman sync: listing collections failed (HTTP $code: $(api_error))" 1
    python3 -c 'import json,sys
cols = [c for c in json.load(open(sys.argv[1])).get("collections", []) if c.get("name") == sys.argv[2]]
if len(cols) > 1: print("MULTIPLE")
elif cols: print(cols[0]["uid"])' "$TMP/resp.json" "$NAME"
}

COL_UID="$SAVED_UID"
[ -n "$COL_UID" ] || COL_UID="$(find_uid_by_name)"
[ "$COL_UID" != "MULTIPLE" ] || report "Postman sync: several collections named '$NAME' in Postman; delete the extras or put the right uid in postman/.sync-state" 1

ACTION="updated"
if [ -n "$COL_UID" ]; then
    code="$(api PUT "/collections/$COL_UID" "$TMP/body.json")"
    if [ "$code" = "404" ] && [ -n "$SAVED_UID" ]; then
        # remembered collection was deleted in Postman: look it up again by name, or create it
        COL_UID="$(find_uid_by_name)"
        [ "$COL_UID" != "MULTIPLE" ] || report "Postman sync: several collections named '$NAME' in Postman; delete the extras" 1
        if [ -n "$COL_UID" ]; then code="$(api PUT "/collections/$COL_UID" "$TMP/body.json")"; fi
    fi
fi
if [ -z "$COL_UID" ]; then
    path="/collections"
    [ -n "${POSTMAN_WORKSPACE_ID:-}" ] && path="/collections?workspace=$POSTMAN_WORKSPACE_ID"
    code="$(api POST "$path" "$TMP/body.json")"
    ACTION="created"
    if [ "$code" = "200" ]; then
        COL_UID="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["collection"]["uid"])' "$TMP/resp.json")"
    fi
fi

[ "$code" = "200" ] || report "Postman sync: upload of '$NAME' failed (HTTP $code: $(api_error))" 1

printf '%s %s\n' "$COL_UID" "$HASH" > "$STATE"
report "Postman sync: '$NAME' $ACTION in Postman"
