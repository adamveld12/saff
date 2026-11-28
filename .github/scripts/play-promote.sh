#!/usr/bin/env bash
# Move an already uploaded versionCode to the Play production track as a draft.
# Usage: play-promote.sh <package> <versionCode> <notes-file>; service account JSON in $PLAY_JSON.
set -euo pipefail
b64() { openssl base64 -A | tr '+/' '-_' | tr -d '='; }
now=$(date +%s)
head=$(printf '{"alg":"RS256","typ":"JWT"}' | b64)
claim=$(jq -nc --arg e "$(jq -r .client_email <<<"$PLAY_JSON")" --argjson n "$now" \
  '{iss:$e,scope:"https://www.googleapis.com/auth/androidpublisher",aud:"https://oauth2.googleapis.com/token",iat:$n,exp:($n+3600)}' | b64)
key=$(mktemp)
jq -r .private_key <<<"$PLAY_JSON" > "$key"
sig=$(printf '%s.%s' "$head" "$claim" | openssl dgst -sha256 -sign "$key" | b64)
token=$(curl -fsS https://oauth2.googleapis.com/token \
  -d grant_type=urn:ietf:params:oauth:grant-type:jwt-bearer -d "assertion=$head.$claim.$sig" | jq -r .access_token)
api="https://androidpublisher.googleapis.com/androidpublisher/v3/applications/$1"
call() { curl -fsS -H "Authorization: Bearer $token" -H 'Content-Type: application/json' "$@"; }
notes=$(mktemp)
grep -vx '<!-- changelog -->' "$3" | awk '{n += length($0) + 1; if (n > 500) {if (NR == 1) print substr($0, 1, 500); exit} print}' > "$notes"
edit=$(call -X POST "$api/edits" -d '{}' | jq -r .id)
body=$(jq -nc --arg c "$2" --rawfile n "$notes" \
  '{track:"production",releases:[{status:"draft",versionCodes:[$c],releaseNotes:[{language:"en-US",text:$n}]}]}')
call -X PUT "$api/edits/$edit/tracks/production" -d "$body" > /dev/null
call -X POST "$api/edits/$edit:commit" > /dev/null
