#!/usr/bin/env bash
# Print an Android Publisher OAuth access token minted from the service account JSON in $PLAY_JSON.
set -euo pipefail
b64() { openssl base64 -A | tr '+/' '-_' | tr -d '='; }
now=$(date +%s)
head=$(printf '{"alg":"RS256","typ":"JWT"}' | b64)
claim=$(jq -nc --arg e "$(jq -r .client_email <<<"$PLAY_JSON")" --argjson n "$now" \
  '{iss:$e,scope:"https://www.googleapis.com/auth/androidpublisher",aud:"https://oauth2.googleapis.com/token",iat:$n,exp:($n+3600)}' | b64)
key=$(mktemp)
jq -r .private_key <<<"$PLAY_JSON" > "$key"
sig=$(printf '%s.%s' "$head" "$claim" | openssl dgst -sha256 -sign "$key" | b64)
curl -fsS https://oauth2.googleapis.com/token \
  -d grant_type=urn:ietf:params:oauth:grant-type:jwt-bearer -d "assertion=$head.$claim.$sig" | jq -r .access_token
