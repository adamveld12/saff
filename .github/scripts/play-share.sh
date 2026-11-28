#!/usr/bin/env bash
# Upload an APK to Play internal app sharing and print its download URL.
# Usage: play-share.sh <package> <apk>; service account JSON in $PLAY_JSON.
set -euo pipefail
token=$("$(dirname "$0")/play-token.sh")
curl -fsS -X POST -H "Authorization: Bearer $token" -H 'Content-Type: application/octet-stream' --data-binary "@$2" \
  "https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/internalappsharing/$1/artifacts/apk?uploadType=media" | jq -r '.downloadUrl // empty'
