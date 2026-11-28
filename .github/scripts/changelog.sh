#!/usr/bin/env bash
# Usage: changelog.sh [git-range]  -> grouped Conventional Commit subjects on stdout
set -euo pipefail
git log --no-merges --format=%s "$@" > subjects.txt
section() { # title, regex
  local out; out=$(grep -E "$2" subjects.txt | sed 's/^/- /' || true)
  [ -n "$out" ] && printf '## %s\n%s\n\n' "$1" "$out"
  return 0
}
section Features '^feat(\(.+\))?!?:'
section Fixes '^fix(\(.+\))?!?:'
out=$(grep -vE '^(feat|fix)(\(.+\))?!?:' subjects.txt | sed 's/^/- /' || true)
[ -n "$out" ] && printf '## Other\n%s\n' "$out"
rm -f subjects.txt
