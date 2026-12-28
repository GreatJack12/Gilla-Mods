#!/usr/bin/env sh
set -eu

SCRIPT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
OUT="${1:-$SCRIPT_DIR/../CrimsonRoot (1).apk}"
EXPECTED_SHA256="552ac597f426b33306cee8295e87a2e15f03b7e7161f2694a9c91d5a74c880c3"

echo "Reassembling CrimsonRoot (1).apk -> $OUT"
cat \
  "$SCRIPT_DIR/CrimsonRoot.apk.part00" \
  "$SCRIPT_DIR/CrimsonRoot.apk.part01" \
  "$SCRIPT_DIR/CrimsonRoot.apk.part02" \
  "$SCRIPT_DIR/CrimsonRoot.apk.part03" \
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
