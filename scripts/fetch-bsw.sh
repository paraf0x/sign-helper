#!/bin/sh
# Downloads Big Sign Writer 3.1.1+26.3 from Modrinth into libs-dev/ and checks the SHA-512 from the API response.
# The jar is for the gametest run with bsw only. libs-dev/ is gitignored; never commit the jar.
set -eu
MOD="$(cd "$(dirname "$0")/.." && pwd)"
VERSION="3.1.1+26.3"
OUT="$MOD/libs-dev/bigsignwriter-$VERSION.jar"
API='https://api.modrinth.com/v2/project/bigsignwriter/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%2226.3%22%5D'
mkdir -p "$MOD/libs-dev"
META="$(curl -fsS -A 'sign-helper-gametest-fetch' "$API")"
FILE="$(printf '%s' "$META" | jq -c --arg v "$VERSION" \
  '[.[] | select(.version_number == $v)][0].files | (map(select(.primary))[0] // .[0])')"
[ "$FILE" != null ] && [ -n "$FILE" ] || { echo "Big Sign Writer $VERSION not found in the Modrinth response" >&2; exit 1; }
URL="$(printf '%s' "$FILE" | jq -r .url)"
WANT="$(printf '%s' "$FILE" | jq -r .hashes.sha512)"
curl -fsSL -A 'sign-helper-gametest-fetch' -o "$OUT.part" "$URL"
GOT="$(sha512sum "$OUT.part" | cut -d' ' -f1)"
if [ "$GOT" != "$WANT" ]; then
  rm -f "$OUT.part"
  echo "sha512 mismatch: expected $WANT, got $GOT" >&2
  exit 1
fi
mv "$OUT.part" "$OUT"
echo "ok $OUT"
