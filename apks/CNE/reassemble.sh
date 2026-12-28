#!/usr/bin/env sh
set -eu

SCRIPT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
OUT="${1:-$SCRIPT_DIR/../CNE.apk}"
EXPECTED_SHA256="fbea9a2345454749c4066e5a05e318e553baa3e82c0dda2f96134b77a8cefbab"

echo "Reassembling CNE.apk -> $OUT"
cat \
  "$SCRIPT_DIR/CNE.apk.part00" \
  "$SCRIPT_DIR/CNE.apk.part01" \
  "$SCRIPT_DIR/CNE.apk.part02" \
  "$SCRIPT_DIR/CNE.apk.part03" \
  > "$OUT"

if command -v sha256sum >/dev/null 2>&1; then
  ACTUAL="$(sha256sum "$OUT" | awk '{print $1}')"
elif command -v shasum >/dev/null 2>&1; then
  ACTUAL="$(shasum -a 256 "$OUT" | awk '{print $1}')"
else
  echo "Done (install sha256sum or shasum to verify integrity)."
  exit 0
fi

if [ "$ACTUAL" = "$EXPECTED_SHA256" ]; then
  echo "OK: SHA-256 verified ($ACTUAL)"
else
  echo "ERROR: SHA-256 mismatch!" >&2
  echo "  expected: $EXPECTED_SHA256" >&2
  echo "  actual:   $ACTUAL" >&2
  exit 1
fi
