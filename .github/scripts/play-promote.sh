#!/usr/bin/env bash
# Move an already uploaded versionCode to the Play production track as a draft.
# Usage: play-promote.sh <package> <versionCode> <notes-file>; service account JSON in $PLAY_JSON.
set -euo pipefail
token=$("$(dirname "$0")/play-token.sh")
api="https://androidpublisher.googleapis.com/androidpublisher/v3/applications/$1"
call() { curl -fsS -H "Authorization: Bearer $token" -H 'Content-Type: application/json' "$@"; }
notes=$(mktemp)
grep -vx '<!-- changelog -->' "$3" | awk '{n += length($0) + 1; if (n > 500) {if (NR == 1) print substr($0, 1, 500); exit} print}' > "$notes"
edit=$(call -X POST "$api/edits" -d '{}' | jq -r .id)
body=$(jq -nc --arg c "$2" --rawfile n "$notes" \
  '{track:"production",releases:[{status:"draft",versionCodes:[$c],releaseNotes:[{language:"en-US",text:$n}]}]}')
call -X PUT "$api/edits/$edit/tracks/production" -d "$body" > /dev/null
call -X POST "$api/edits/$edit:commit" > /dev/null
