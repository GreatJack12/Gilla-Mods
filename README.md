# Fr0gz Rooted

Rooted Gilla mod app for the real Gilla app on Meta Quest. One branded app, written in
Rust, with its own screen: it roots nothing else, downloads nothing and installs no other
APK. The mod payload lives inside this APK and the app installs it with root.

## Download

Download **[Fr0gzRooted.apk](https://github.com/GreatJack12/Gilla-Mods/releases/latest)** from Releases (43 MB, native Rust app).

- Package: `com.fr0gz.rooted` · version 2.0.1 (code 5)
- Needs: root on the Quest (SukiSU/Magisk), the real Gilla from the Meta store (build 515899 only) and Wi-Fi
- Android 10+ (Quest 2 / 3 / 3S / Pro)

Fr0gz Rooted keeps the real Gilla (`com.playgilla.gilla`) untouched and injects the mod menu into the running game with root (Frida), with a bypass that hides the root and Frida traces. The mod payload is Zako's payload, byte-identical, so the in-game menu still shows its own menu text. The launcher around it is new: one native Rust library (`libfr0gz.so`), no Java, no dex, no Gradle.

## What to do, in order

1. **Root check** - card 1: tap **Open Quest settings** to turn on Developer Mode (it opens Quest Settings the same way the GoToSettings APK does). Then root your Quest once with the C.N.E. root kit (Tiramisu, by ANDROIDD) outside this app and tap **Check root**. Allow root for Fr0gz Rooted in SukiSU/Magisk; if commands fail, set its mount namespace to Global and retry.
2. **Install the menu** - card 2: tap **Install / update mod**. With root it unpacks the payload from inside the APK to `/data/adb/gilla` and Gilla's data folder and starts the watcher. It does not start Gilla.
3. **Arm bypass & play** - card 3: tap **Launch Gilla (bypass on)** (or **Arm bypass**, then start Gilla yourself). Open the mod menu inside Gilla.
4. **Tools** - card 3 also has Stop bypass, Refresh status and Read log. Identity tools: status, new local ID, clear Gilla cache, restore stock ID: local data only.

Keep in mind:
- Rooting itself (the fugu kernel exploit, wireless ADB pairing and SukiSU setup from C.N.E.) is not inside this app yet; card 1 only checks root.
- Gilla checks the client at sign-in and about every 30 seconds. Play Gilla bans modded accounts and headsets; a ban wave on December 20 banned 300+ modders. A server ban is enforced by Gilla sign-in and cannot be cleared from the device; it expires on its own.
- Source and build steps are in [`fr0gz-rooted/`](fr0gz-rooted/). The APK is published in Releases only.
- Art (banner, background, icons, app icon) made by Fr0gz; source images are in `fr0gz-rooted/art/`.
- 2.0.1 fixes the blank reddish screen from 2.0.0: it removes the dark red fallback fill, draws into the window buffer's own size and format, reads assets safely, and falls back to a built-in bitmap font with an on-screen notice if fonts fail. It renders correctly on an Android 11 emulator.
- Not yet tested on a headset: root grant, payload deploy, bypass and menu injection still need a test on a rooted Quest running Gilla 515899.

```sh
cd fr0gz-rooted && sh build.sh
```

## Original root tools and APKs (separate downloads)

The collection also carries the originals unchanged: `CNE.apk` (C.N.E. 1.0.0 root kit), `CrimsonRoot (1).apk`, `DeRootify-v1.0.2.apk`, `ZakoLauncher-1.0.7-515899 (1).apk` (original Zako), `SpoomzLauncher_(1).apk` (original Spoomz) and `LightningLauncher.apk`.

## Files

| File | Size | SHA-256 | Location |
| --- | --- | --- | --- |
| `CNE.apk` | 173.9 MB (`182,318,793` bytes) | `fbea9a2345454749c4066e5a05e318e553baa3e82c0dda2f96134b77a8cefbab` | [`apks/CNE/`](apks/CNE/) (4 split parts) |
| `CrimsonRoot (1).apk` | 175.3 MB (`183,813,833` bytes) | `552ac597f426b33306cee8295e87a2e15f03b7e7161f2694a9c91d5a74c880c3` | [`apks/CrimsonRoot/`](apks/CrimsonRoot/) (4 split parts) |
| `DeRootify-v1.0.2.apk` | 32.6 KB (`33,389` bytes) | `3482dedfb2b296ae2d9f1163bc497a6b5e7d9aa2c8870b7a2d3659b7cd26837d` | [`apks/DeRootify-v1.0.2.apk`](apks/DeRootify-v1.0.2.apk) |
| `LightningLauncher.apk` | 2.7 MB (`2,814,577` bytes) | `0435357049f1e1a4f6e72203718a1d42456f8b411537327e6d510a68cf41cb56` | [`apks/LightningLauncher.apk`](apks/LightningLauncher.apk) |
| `SpoomzLauncher_(1).apk` | 537.0 KB (`549,870` bytes) | `63aa81d3e588ecfdaf1e8b9e99bee74a297f5ca99e2835a60517643db4847386` | [`apks/SpoomzLauncher_(1).apk`](apks/SpoomzLauncher_(1).apk) (original, by SPOOMZ) |
| `ZakoLauncher-1.0.7-515899 (1).apk` | 39.1 MB (`40,969,169` bytes) | `2fe6ad94ecd81d71c4f03272d00c776808f99ec70029b72e80d34763fd9ddc1b` | [`apks/ZakoLauncher-1.0.7-515899 (1).apk`](apks/ZakoLauncher-1.0.7-515899%20(1).apk) (original, by Zako) |

Full checksums are also listed in [`SHA256SUMS.txt`](SHA256SUMS.txt).

## Reassembling Split APKs

Because GitHub enforces a 100 MB per-file limit for regular Git commits, `CNE.apk` (173.9 MB) and `CrimsonRoot (1).apk` (175.3 MB) are each stored as four split parts (under 50 MB per file).

### `CNE.apk` — [`apks/CNE/`](apks/CNE/)

Parts: `CNE.apk.part00` (45 MB), `CNE.apk.part01` (45 MB), `CNE.apk.part02` (45 MB), `CNE.apk.part03` (39 MB)

- **macOS / Linux / Git Bash:**
  ```sh
  sh apks/CNE/reassemble.sh
  ```
- **Windows (Command Prompt):**
  ```batchfile
  apks\CNE\reassemble.bat
  ```

### `CrimsonRoot (1).apk` — [`apks/CrimsonRoot/`](apks/CrimsonRoot/)

Parts: `CrimsonRoot.apk.part00` (45 MB), `CrimsonRoot.apk.part01` (45 MB), `CrimsonRoot.apk.part02` (45 MB), `CrimsonRoot.apk.part03` (41 MB)

- **macOS / Linux / Git Bash:**
  ```sh
  sh apks/CrimsonRoot/reassemble.sh
  ```
- **Windows (Command Prompt):**
  ```batchfile
  apks\CrimsonRoot\reassemble.bat
  ```

Both scripts automatically verify the SHA-256 checksum of the reconstructed APK.
