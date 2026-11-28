#!/usr/bin/env bash
# Upload an APK to Play internal app sharing and print its download URL.
# Usage: play-share.sh <package> <apk>; service account JSON in $PLAY_JSON.
set -euo pipefail
token=$("$(dirname "$0")/play-token.sh")
resp=$(curl -sS -w '\n%{http_code}' -X POST -H "Authorization: Bearer $token" -H 'Content-Type: application/octet-stream' --data-binary "@$2" \
  "https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/internalappsharing/$1/artifacts/apk?uploadType=media")
code=${resp##*$'\n'}
body=${resp%$'\n'*}
if [ "$code" != 200 ]; then echo "internal app sharing upload failed ($code): $body" >&2; exit 1; fi
jq -r '.downloadUrl // empty' <<<"$body"
