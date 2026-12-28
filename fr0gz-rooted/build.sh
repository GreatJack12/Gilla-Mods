#!/usr/bin/env sh
# Builds dist/Fr0gzRooted.apk with the Android SDK tools only (no Gradle).
# Needs: JDK 17+, Python 3, Android SDK with platform android-34 and build-tools 36.0.0.
#
# Inputs (not stored in git because of their size):
#   CNE.apk   the C.N.E. root kit, bundled as assets/apks/cne.apk (uncompressed).
#             Search: ./apks/cne.apk, $APKS_DIR/cne.apk, ../apks/CNE.apk, ../apks/cne.apk.
#             In the repo layout run 'sh apks/CNE/reassemble.sh' first.
#   Zako APK  the original Zako Launcher; only its assets/payload.dat is copied into the build.
#             Search: ./apks/zako.apk, $APKS_DIR/zako.apk, ../apks/zako.apk,
#             ../apks/ZakoLauncher-1.0.7-515899 (1).apk.
set -eu

ROOT="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
cd "$ROOT"

find_sdk() {
  if [ -n "${ANDROID_SDK:-}" ]; then echo "$ANDROID_SDK"; return; fi
  if [ -n "${ANDROID_HOME:-}" ]; then echo "$ANDROID_HOME"; return; fi
  for candidate in "$LOCALAPPDATA/Android/Sdk" "$HOME/Android/Sdk" "$HOME/Library/Android/sdk" "/c/Android/Sdk"; do
    if [ -f "$candidate/platforms/android-34/android.jar" ]; then echo "$candidate"; return; fi
  done
  echo ""
}

SDK="$(find_sdk)"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
BT="$SDK/build-tools/36.0.0"

if [ -z "$SDK" ] || [ ! -f "$ANDROID_JAR" ]; then
  echo "ERROR: Android SDK platform 34 not found. Set ANDROID_SDK to your SDK folder." >&2
  exit 1
fi
if [ ! -f "$BT/lib/d8.jar" ]; then
  echo "ERROR: build-tools 36.0.0 not found under $SDK/build-tools." >&2
  exit 1
fi

EXTRA="${APKS_DIR:-$ROOT/apks}"

pick() {
  for candidate in "$@"; do
    if [ -f "$candidate" ]; then
      echo "$candidate"
      return 0
    fi
  done
  echo "ERROR: missing file, tried: $*" >&2
  return 1
}

CNE_APK="$(pick "$ROOT/apks/cne.apk" "$EXTRA/cne.apk" "$ROOT/../apks/CNE.apk" \
  "$ROOT/../apks/cne.apk")" || {
  echo "       In the repo, run 'sh apks/CNE/reassemble.sh' first." >&2; exit 1; }
ZAKO_APK="$(pick "$ROOT/apks/zako.apk" "$EXTRA/zako.apk" "$ROOT/../apks/zako.apk" \
  "$ROOT/../apks/ZakoLauncher-1.0.7-515899 (1).apk")"

tool() {
  if [ -f "$1.exe" ]; then echo "$1.exe"; else echo "$1"; fi
}
AAPT2="$(tool "$BT/aapt2")"
ZIPALIGN="$(tool "$BT/zipalign")"

rm -rf build dist
mkdir -p build/gen build/classes build/dex build/assets/apks dist
cp "$CNE_APK" build/assets/apks/cne.apk
python tools/payload_extract.py "$ZAKO_APK" build/assets/payload.dat

echo "[1/7] resources"
"$AAPT2" compile --dir app/res -o build/res.zip
"$AAPT2" link -o build/base.apk -I "$ANDROID_JAR" --manifest app/AndroidManifest.xml \
  -R build/res.zip -A build/assets --java build/gen -0 apk -0 dat --auto-add-overlay

echo "[2/7] javac"
javac --release 11 -encoding UTF-8 -classpath "$ANDROID_JAR" -d build/classes \
  app/java/com/fr0gz/rooted/ApkInstaller.java \
  app/java/com/fr0gz/rooted/MainActivity.java \
  app/java/com/fr0gz/rooted/Payload.java \
  app/java/com/fr0gz/rooted/RootShell.java \
  build/gen/com/fr0gz/rooted/R.java

echo "[3/7] d8"
jar cf build/classes.jar -C build/classes .
java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 29 \
  --lib "$ANDROID_JAR" --output build/dex build/classes.jar

echo "[4/7] pack"
python tools/apkpack.py build/base.apk build/dex/classes.dex build/unsigned.apk

echo "[5/7] zipalign"
"$ZIPALIGN" -f -p 4 build/unsigned.apk build/aligned.apk

echo "[6/7] sign"
KEYSTORE="${KEYSTORE:-$ROOT/keystore/fr0gz-hub.jks}"
if [ ! -f "$KEYSTORE" ]; then
  mkdir -p "$(dirname "$KEYSTORE")"
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias fr0gz -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Fr0gz Hub, O=Fr0gz Hub, C=US"
fi
java -cp "$BT/lib/apksigner.jar" com.android.apksigner.ApkSignerTool sign \
  --ks "$KEYSTORE" --ks-key-alias fr0gz --ks-pass pass:android --key-pass pass:android \
  --out dist/Fr0gzRooted.apk build/aligned.apk

echo "[7/7] verify"
java -cp "$BT/lib/apksigner.jar" com.android.apksigner.ApkSignerTool verify --print-certs dist/Fr0gzRooted.apk | head -4
ls -l dist/Fr0gzRooted.apk
echo "Built dist/Fr0gzRooted.apk"
