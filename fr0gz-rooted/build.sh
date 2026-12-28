#!/usr/bin/env sh
# Builds dist/Fr0gzRooted.apk: one native Rust app (no Java, no Gradle).
# Needs: Rust (rustup target add aarch64-linux-android), Android SDK with platform android-34
# and build-tools 36.0.0, and the Android NDK (r27+).
# Set ANDROID_SDK and ANDROID_NDK_HOME if they are not found automatically.
#
# Input (not in git, too large): the original Zako Launcher APK. Only assets/payload.dat is copied.
#   ./apks/zako.apk, ../apks/zako.apk or ../apks/ZakoLauncher-1.0.7-515899 (1).apk
set -eu

ROOT="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
cd "$ROOT"

find_sdk() {
  if [ -n "${ANDROID_SDK:-}" ]; then echo "$ANDROID_SDK"; return; fi
  if [ -n "${ANDROID_HOME:-}" ]; then echo "$ANDROID_HOME"; return; fi
  for c in "$LOCALAPPDATA/Android/Sdk" "$HOME/Android/Sdk" "$HOME/Library/Android/sdk" "/c/Android/Sdk"; do
    if [ -f "$c/platforms/android-34/android.jar" ]; then echo "$c"; return; fi
  done
  echo ""
}
SDK="$(find_sdk)"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
BT="$SDK/build-tools/36.0.0"
if [ -z "$SDK" ] || [ ! -f "$ANDROID_JAR" ]; then
  echo "ERROR: Android SDK platform 34 not found. Set ANDROID_SDK." >&2
  exit 1
fi
if [ ! -f "$BT/lib/apksigner.jar" ]; then
  echo "ERROR: build-tools 36.0.0 not found under $SDK/build-tools." >&2
  exit 1
fi

find_ndk() {
  if [ -n "${ANDROID_NDK_HOME:-}" ] && [ -d "$ANDROID_NDK_HOME" ]; then echo "$ANDROID_NDK_HOME"; return; fi
  if [ -n "${NDK_HOME:-}" ] && [ -d "$NDK_HOME" ]; then echo "$NDK_HOME"; return; fi
  for c in "$SDK/ndk/"*; do
    if [ -d "$c/toolchains/llvm/prebuilt" ]; then echo "$c"; return; fi
  done
  echo ""
}
NDK="$(find_ndk)"
if [ -z "$NDK" ]; then
  echo "ERROR: Android NDK not found. Install it with: sdkmanager \"ndk;27.2.12479018\"" >&2
  exit 1
fi

TC="$NDK/toolchains/llvm/prebuilt/windows-x86_64/bin"
if [ ! -d "$TC" ]; then TC="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"; fi
if [ ! -d "$TC" ]; then TC="$NDK/toolchains/llvm/prebuilt/darwin-x86_64/bin"; fi
if [ -f "$TC/aarch64-linux-android29-clang.cmd" ]; then
  CLANG="$TC/aarch64-linux-android29-clang.cmd"
else
  CLANG="$TC/aarch64-linux-android29-clang"
fi
AR="$TC/llvm-ar"
if [ -f "$AR.exe" ]; then AR="$AR.exe"; fi
if [ ! -f "$AR" ]; then AR="$TC/llvm-ar"; fi
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$CLANG"
export CC_aarch64_linux_android="$CLANG"
export AR_aarch64_linux_android="$AR"

tool() {
  if [ -f "$1.exe" ]; then echo "$1.exe"; else echo "$1"; fi
}
AAPT2="$(tool "$BT/aapt2")"
ZIPALIGN="$(tool "$BT/zipalign")"

pick() {
  for c in "$@"; do
    if [ -f "$c" ]; then echo "$c"; return 0; fi
  done
  echo "ERROR: missing file, tried: $*" >&2
  return 1
}
ZAKO_APK="$(pick "$ROOT/apks/zako.apk" "$ROOT/../apks/zako.apk" "$ROOT/../apks/ZakoLauncher-1.0.7-515899 (1).apk")"

rm -rf build dist
mkdir -p build dist

echo "[1/6] assets + payload"
cargo run --quiet --release -p xtask -- prepare "$ZAKO_APK" build/assets

echo "[2/6] cargo build (aarch64-linux-android, release)"
cargo build --release --target aarch64-linux-android --lib
LIB="target/aarch64-linux-android/release/libfr0gz.so"
if [ ! -f "$LIB" ]; then
  echo "ERROR: Rust library was not built: $LIB" >&2
  exit 1
fi

echo "[3/6] aapt2"
"$AAPT2" compile --dir app/res -o build/res.zip
"$AAPT2" link -o build/base.apk -I "$ANDROID_JAR" --manifest app/AndroidManifest.xml \
  -R build/res.zip -A build/assets -0 dat --auto-add-overlay

echo "[4/6] pack"
cargo run --quiet --release -p xtask -- pack build/base.apk "$LIB" build/unsigned.apk

echo "[5/6] zipalign"
"$ZIPALIGN" -f -p 4 build/unsigned.apk build/aligned.apk

echo "[6/6] sign + verify"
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
java -cp "$BT/lib/apksigner.jar" com.android.apksigner.ApkSignerTool verify --print-certs dist/Fr0gzRooted.apk | head -4
rm -f dist/*.idsig
ls -l dist/Fr0gzRooted.apk
echo "Built dist/Fr0gzRooted.apk"
