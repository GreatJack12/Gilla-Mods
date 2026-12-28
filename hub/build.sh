#!/usr/bin/env sh
# Builds dist/GillaHub.apk with the Android SDK tools only (no Gradle).
# Needs: JDK 17+, Python 3, Android SDK with platform android-34 and build-tools 36.0.0.
# Source APKs are read from (in order): $APKS_DIR, ./apks, ../apks (repo layout).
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

# Standalone layout (./apks/cne.apk, ...) or Gilla-Mods repo layout (../apks/CNE.apk, ...).
if [ -z "${APKS_DIR:-}" ]; then
  if [ -f "$ROOT/apks/cne.apk" ]; then
    APKS_DIR="$ROOT/apks"
  elif [ -f "$ROOT/../apks/CNE.apk" ]; then
    APKS_DIR="$(CDPATH= cd -- "$ROOT/../apks" && pwd)"
  else
    APKS_DIR="$ROOT/apks"
  fi
fi

pick() {
  for candidate in "$@"; do
    if [ -f "$candidate" ]; then
      echo "$candidate"
      return 0
    fi
  done
  echo "ERROR: missing APK, tried: $*" >&2
  return 1
}

CNE_APK="$(pick "$APKS_DIR/cne.apk" "$APKS_DIR/CNE.apk")" || {
  echo "       In the repo, run 'sh apks/CNE/reassemble.sh' first." >&2; exit 1; }
DEROOTIFY_APK="$(pick "$APKS_DIR/derootify.apk" "$APKS_DIR/DeRootify-v1.0.2.apk")"
LIGHTNING_APK="$(pick "$APKS_DIR/lightning.apk" "$APKS_DIR/LightningLauncher.apk")"
SPOOMZ_APK="$(pick "$APKS_DIR/spoomz.apk" "$APKS_DIR/SpoomzLauncher_(1).apk")"
ZAKO_APK="$(pick "$APKS_DIR/zako.apk" "$APKS_DIR/ZakoLauncher-1.0.7-515899 (1).apk")"

tool() {
  if [ -f "$1.exe" ]; then echo "$1.exe"; else echo "$1"; fi
}
AAPT2="$(tool "$BT/aapt2")"
ZIPALIGN="$(tool "$BT/zipalign")"

rm -rf build dist
mkdir -p build/gen build/classes build/dex build/assets/apks dist
cp "$CNE_APK" build/assets/apks/cne.apk
cp "$DEROOTIFY_APK" build/assets/apks/derootify.apk
cp "$LIGHTNING_APK" build/assets/apks/lightning.apk
cp "$SPOOMZ_APK" build/assets/apks/spoomz.apk
cp "$ZAKO_APK" build/assets/apks/zako.apk

echo "[1/7] resources"
"$AAPT2" compile --dir app/res -o build/res.zip
"$AAPT2" link -o build/base.apk -I "$ANDROID_JAR" --manifest app/AndroidManifest.xml \
  -R build/res.zip -A build/assets --java build/gen -0 apk --auto-add-overlay

echo "[2/7] javac"
javac --release 11 -encoding UTF-8 -classpath "$ANDROID_JAR" -d build/classes \
  app/java/com/gillahub/app/ApkInstaller.java \
  app/java/com/gillahub/app/Catalog.java \
  app/java/com/gillahub/app/MainActivity.java \
  build/gen/com/gillahub/app/R.java

echo "[3/7] d8"
jar cf build/classes.jar -C build/classes .
java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 29 \
  --lib "$ANDROID_JAR" --output build/dex build/classes.jar

echo "[4/7] pack"
python tools/apkpack.py build/base.apk build/dex/classes.dex build/unsigned.apk

echo "[5/7] zipalign"
"$ZIPALIGN" -f -p 4 build/unsigned.apk build/aligned.apk

echo "[6/7] sign"
KEYSTORE="${KEYSTORE:-$ROOT/keystore/gilla-hub.jks}"
if [ ! -f "$KEYSTORE" ]; then
  mkdir -p "$(dirname "$KEYSTORE")"
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias gillahub -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Gilla Hub, O=Gilla Hub, C=US"
fi
java -cp "$BT/lib/apksigner.jar" com.android.apksigner.ApkSignerTool sign \
  --ks "$KEYSTORE" --ks-key-alias gillahub --ks-pass pass:android --key-pass pass:android \
  --out dist/GillaHub.apk build/aligned.apk

echo "[7/7] verify"
java -cp "$BT/lib/apksigner.jar" com.android.apksigner.ApkSignerTool verify --print-certs dist/GillaHub.apk | head -4
ls -l dist/GillaHub.apk
echo "Built dist/GillaHub.apk"
