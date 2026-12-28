# Fr0gz Rooted

Rooted Gilla mod app for Meta Quest, written in Rust. One branded app: own screen, own
buttons, own payload handling. It does not download APKs and it does not install other APKs.
Package `com.fr0gz.rooted`, version 2.0.1 (code 5).

- Min Android: 10 (API 29). Built for Meta Quest 2 / 3 / 3S / Pro.
- Output: `dist/Fr0gzRooted.apk` (43,132,438 bytes).
- Ready-made build: download `Fr0gzRooted.apk` from Releases.

## How it works

The whole app is one native Rust library (`lib/arm64-v8a/libfr0gz.so`, ~1 MB, no Java, no
dex, no Gradle). Android starts it as `android.app.NativeActivity`. It draws its own screen
into the window buffer and reads touch events directly.

- **Root**: the app runs its commands through `su` (KernelSU/SukiSU, Magisk, APatch paths).
- **Payload**: `assets/payload.dat` is inside this APK. The app decrypts it (AES-256-GCM,
  same format as Zako), unzips it to its private files folder, then runs
  `sh <stage>/deploy.sh <stage> 1.0.7` as root.
- **No other APK**: there is no bundled C.N.E. APK, no download, no app install code. The
  app does not install other apps. The only external apps it opens are Quest Settings
  ("Open Quest settings" button) and the real Gilla through the payload's `watch.sh`.
- **Window**: each frame goes into the window buffer using the buffer's own width, height,
  stride and format (RGBA or BGRA). The app never resizes the buffer, skips zero-size
  buffers and retries with RGBA_8888 if the format is not 4 bytes per pixel.
- **Fonts**: DejaVu Sans from `app/assets/fonts/`. If a font file cannot be read, the app
  uses its built-in bitmap font (`src/pixelfont.rs`) and shows a notice card, so the
  screen never stays blank.

## Screen (one page, top to bottom)

- Background (`app/assets/bg.webp`), hero banner (`app/assets/banner.webp`), title row
  `FR0GZ` / `ROOTED` with the app icon, tagline, three status chips: ROOT · MOD · GILLA.
- **1 · Root check** — card 1 checks `su` (`id`) and has an **Open Quest settings**
  button. It opens the Quest Settings app the same way the GoToSettings APK does: launch
  intent for `com.android.settings`, with the app-details settings intent for
  `com.android.settings` as fallback, so Developer Mode can be turned on easily. Rooting
  itself is done once with the C.N.E. root kit (Tiramisu, by ANDROIDD) outside this app;
  then tap "Check root". Allow root for Fr0gz Rooted in SukiSU/Magisk; if commands fail,
  set its mount namespace to Global and retry.
- **2 · Install the menu** — "Install / update mod": decrypts and unzips `payload.dat`,
  runs Zako's `deploy.sh` as root (240 s timeout), then runs the READY check.
- **3 · Arm bypass & play** — "Launch Gilla (bypass on)" runs `sh /data/adb/gilla/watch.sh auto`;
  "Arm bypass" runs `watch.sh start`; "Stop bypass" runs `watch.sh stop`; "Refresh status"
  runs `watch.sh status`; "Read log" reads `/data/adb/gilla/watch.log`. Gilla build check:
  works with build 515899 only.
- **Identity tools** — `sh /data/adb/gilla/zako_bypass.sh status|new|unban|reset`. These
  reset local data and local ids only; a server ban cannot be cleared from the device.
- **Log** and **About** — About has the app icon and the GitHub button
  (`https://github.com/GreatJack12/Gilla-Mods`).

## What is inside

| Part | Source | Notes |
| --- | --- | --- |
| `src/lib.rs` | this project | app loop, root shell, payload decrypt/unzip, worker thread, JNI bridge |
| `src/ui.rs` | this project | page layout, actions, touch hit boxes |
| `src/render.rs` | this project | software renderer: canvas, rounded boxes, bitmaps, text |
| `src/pixelfont.rs` | this project | built-in bitmap font, used when a font file is missing |
| `app/assets/payload.dat` | original Zako Launcher payload | 40,318,351 bytes, SHA-256 `3b98cf87…`, unchanged; decrypted at runtime |
| `app/assets/*.webp` | images by Fr0gz (`art/`) | banner, background, icons, app icon |
| `app/assets/fonts/` | DejaVu Sans / DejaVu Sans Bold | text font, license included |
| `app/res/mipmap-*` | launcher icons | built from `art/icon.webp` |
| `xtask/` | this project | build helper: stage assets, extract `payload.dat`, add the `.so` to the APK |

Decrypted payload files: `frida-inject`, `menu.js`, `appsafety.js`, `root_hide.js`,
`watch.sh`, `deploy.sh`, `zako_bypass.sh`, `zako_bypass_spoofer.js`, `busybox`,
`aps_hide_inner.sh`, `boot.sh`, `libgillamenu-*.so`, menu sounds.

## What to do, in order (same as on screen)

1. **Root check** — root the Quest once with C.N.E., then tap "Check root". Allow root for
   Fr0gz Rooted in SukiSU/Magisk; if commands fail, set its mount namespace to Global.
2. **Install the menu** — "Install / update mod". Needs real Gilla build 515899.
3. **Arm bypass & play** — "Launch Gilla (bypass on)" (or "Arm bypass", then start Gilla
   yourself). Open the mod menu inside Gilla.

## Build

Needs on the build machine:

- Rust with the Android target: `rustup target add aarch64-linux-android` (no NDK build
  script is compiled; the NDK is used only as linker and archiver)
- Android SDK with `platforms/android-34` and `build-tools/36.0.0`
  (`sdkmanager "platforms;android-34" "build-tools;36.0.0"`)
- Android NDK r27 (`sdkmanager "ndk;27.2.12479018"`) — set `ANDROID_NDK_HOME` if it is not
  in `$ANDROID_SDK/ndk/`
- Java (only for `keytool` and `apksigner`)

Input (not in git, too large): the original Zako Launcher APK (`apks/zako.apk`, or
`../apks/ZakoLauncher-1.0.7-515899 (1).apk` in the repo layout). Only `assets/payload.dat`
is copied out of it.

Commands (run from this `fr0gz-rooted/` folder):

```sh
sh build.sh
```

```bat
build.bat
```

The build runs `xtask prepare` (assets + `payload.dat`), `cargo build --release --target
aarch64-linux-android --lib`, `aapt2 compile/link`, `xtask pack` (stored entries, adds
`lib/arm64-v8a/libfr0gz.so`), `zipalign`, `apksigner`, and ends with
`dist/Fr0gzRooted.apk`. `KEYSTORE` overrides the key path; the default
`keystore/fr0gz-hub.jks` is created on the first build (alias `fr0gz`, password `android`,
`CN=Fr0gz Hub`) — the same key as the other Fr0gz apps. Keep it: updates must be signed
with the same key.

## Notes and limits

- Rooting (the fugu kernel exploit, wireless ADB pairing and SukiSU setup from C.N.E.) is
  not inside this app yet. Card 1 only checks root. The exploit needs more work and a
  headset test before it can move into the Rust app.
- The payload is Zako's payload, byte-identical. The in-game menu therefore still shows
  Zako's own menu text; the launcher around it is new and fully Rust.
- The MP3 soundboard importer from Zako's launcher is not part of this app yet. The menu's
  Soundboard tab itself is still there.
- Gilla checks the client at sign-in and about every 30 seconds. Play Gilla bans modded
  accounts and headsets (300+ banned on December 20). A server ban is enforced by Gilla
  sign-in and cannot be cleared from the device; it expires on its own.
- Art (banner, background, icons, app icon) made by Fr0gz. Source images are in `art/`.
- Built and checked on the build machine (compile, APK structure and signature) and the
  same code is tested on an Android 11 emulator: the full screen renders, it scrolls and
  reacts to touch, the Open Quest settings button opens Settings, and the built-in font
  fallback shows the screen when the font files are removed. Version 2.0.1 was not yet
  tested on a Quest headset. Root grant, payload deploy, bypass and menu injection still
  need a test on a rooted headset running Gilla 515899.
