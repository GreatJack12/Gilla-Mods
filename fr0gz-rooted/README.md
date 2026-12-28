# Fr0gz Rooted

Rooted Gilla mod for the real Gilla app (`com.playgilla.gilla`), with the C.N.E. root kit
inside the same APK. New app id `com.fr0gz.rooted`, so it installs next to Zako instead of
updating it; Zako can be removed.

- Package: `com.fr0gz.rooted` · version 1.1.0 (code 2)
- Min Android: 10 (API 29). Built for Meta Quest 2 / 3 / 3S / Pro.
- Output: `dist/Fr0gzRooted.apk` (222,991,822 bytes: C.N.E. root kit 182 MB + mod payload 40 MB + art).
- Ready-made build: download `Fr0gzRooted.apk` from Releases.

## Screen (one page, top to bottom)

- Background: dark pattern (`art/bg.webp`). The page stays in one centered column, up to 640 dp wide.
- Hero banner (`art/banner.webp`, rounded, 236 dp tall): frog in a hoodie on a circuit grid.
- Title row `FR0GZ` / `ROOTED` with the app icon (`art/icon.webp`) on the right, the tagline, and
  three status chips: ROOT · MOD · GILLA.
- **1 · Root your Quest** — card icon `art/step1.webp`. The C.N.E. root kit is bundled (`assets/apks/cne.apk`, installed
  with a normal PackageInstaller session). Button changes from "Install C.N.E. & open" to
  "Open C.N.E. root kit"; "Check root" probes `su`. After C.N.E. installs it opens by
  itself, and the app checks root again when you come back.
- **2 · Install the menu** — card icon `art/step2.webp`. Decrypts `assets/payload.dat` (AES-256-GCM, same format as
  Zako), unzips it to `files/payload`, runs `sh <stage>/deploy.sh <stage> 1.0.7` as root
  (240 s timeout), then re-runs Zako's READY check.
- **3 · Arm bypass & play** — card icon `art/step3.webp`. "Launch Gilla (bypass on)" runs `sh /data/adb/gilla/watch.sh auto`;
  "Arm bypass" runs `watch.sh start`; "Stop bypass" runs `watch.sh stop`; "Refresh status"
  runs `watch.sh status`; "Read log" runs `tail -n 40 /data/adb/gilla/watch.log`. Shows the
  Gilla build check (works with build 515899 only).
- **Identity tools** — card icon `art/id.webp`. `sh /data/adb/gilla/zako_bypass.sh status|new|unban|reset`. These
  reset local data and local ids only; a server ban cannot be cleared from the device.
- **Log** and **About** — the About card has the app icon and the GitHub button
  (`https://github.com/GreatJack12/Gilla-Mods`). Zako's Discord link is gone.

## What is inside

| Part | Source | Notes |
| --- | --- | --- |
| `assets/apks/cne.apk` | original C.N.E. 1.0.0 from `apks/CNE/` | 182,318,793 bytes, SHA-256 `fbea9a23…`, unchanged |
| `assets/payload.dat` | original Zako Launcher payload | 40,318,351 bytes, SHA-256 `3b98cf87…`, unchanged; decrypted at runtime |
| `MainActivity.java` | this project | own layout and texts (not Zako's screen) |
| `RootShell.java` | this project | runs one command through su (KernelSU/SukiSU, Magisk, APatch paths) |
| `Payload.java` | this project | AES-GCM decrypt + unzip of the payload to `files/payload` |
| `ApkInstaller.java` | this project | installs the bundled C.N.E. APK |
| `art/*.webp` → `app/res/drawable-nodpi/*`, `app/res/mipmap-*` | images by Fr0gz | banner, background, step icons, identity icon, app icon |
| `tools/make_art.py` | this project | crops the art tiles and builds the launcher icons (needs Pillow) |

Decrypted payload files: `frida-inject`, `menu.js`, `appsafety.js`, `root_hide.js`,
`watch.sh`, `deploy.sh`, `zako_bypass.sh`, `zako_bypass_spoofer.js`, `busybox`,
`aps_hide_inner.sh`, `boot.sh`, `libgillamenu-*.so`, menu sounds.

## What to do, in order (same as on screen)

1. **Root your Quest** — card 1: "Install C.N.E. & open". Allow installs from Fr0gz Rooted
   when the headset asks. Follow C.N.E.'s steps. Come back: the app checks root by itself
   (tap "Check root" if needed). Allow root for Fr0gz Rooted in SukiSU/Magisk; if commands
   still fail, set its mount namespace to Global and retry.
2. **Install the menu** — card 2: "Install / update mod". Needs real Gilla build 515899.
3. **Arm bypass & play** — card 3: "Launch Gilla (bypass on)" (or "Arm bypass", then start
   Gilla yourself). Open the mod menu inside Gilla.

## Build

Needs on the build machine:

- JDK 17 or newer (`javac`, `jar`, `keytool` on PATH)
- Python 3 (`python` on PATH); Pillow only if you change the art (`python tools/make_art.py`)
- Android SDK with `platforms/android-34` and `build-tools/36.0.0`
  (`sdkmanager "platforms;android-34" "build-tools;36.0.0"`)

Inputs (not in git, too large):

- `apks/cne.apk` — the C.N.E. root kit. In the repo layout run `sh apks/CNE/reassemble.sh`
  first; `../apks/CNE.apk` is found automatically.
- `apks/zako.apk` — the original Zako Launcher; only `assets/payload.dat` is copied out of
  it. In the repo layout `../apks/ZakoLauncher-1.0.7-515899 (1).apk` is found automatically.

Commands (run from this `fr0gz-rooted/` folder):

```sh
sh build.sh
```

```bat
build.bat
```

The build runs `aapt2 compile/link` (assets `apk` and `dat` stored uncompressed), `javac`,
`d8`, `tools/apkpack.py`, `zipalign`, `apksigner`, and ends with `dist/Fr0gzRooted.apk`.
`KEYSTORE` overrides the key path; the default `keystore/fr0gz-hub.jks` is created on the
first build (alias `fr0gz`, password `android`, `CN=Fr0gz Hub`) — the same key as the other
Fr0gz apps. Keep it: updates must be signed with the same key.

## Notes and limits

- The payload is Zako's payload, byte-identical. The in-game menu therefore still shows
  Zako's own menu text; only the launcher around it is new.
- C.N.E. is bundled unchanged; its rooting flow stays in its own app screen.
- The MP3 soundboard importer from Zako's launcher is not part of this app yet. The menu's
  Soundboard tab itself is still there.
- Gilla checks the client at sign-in and about every 30 seconds. Play Gilla bans modded
  accounts and headsets (300+ banned on December 20). A server ban is enforced by Gilla
  sign-in and cannot be cleared from the device; it expires on its own.
- Art (banner, background, icons, app icon) made by Fr0gz. Source images are in `art/`; `tools/make_art.py` turns them into the app resources.
- Built and checked on the build machine only. Root grants, C.N.E. install, payload deploy,
  bypass and menu injection still need a test on a rooted headset running Gilla 515899.
