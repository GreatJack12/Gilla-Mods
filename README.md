# Gilla Mods

APK collection containing six Android packages, plus **Fr0gz Hub**: one app built by Fr0gz that carries the tools inside itself and installs them with one tap.

## Fr0gz Hub (one app for everything)

Download **[Fr0gzHub.apk](https://github.com/GreatJack12/Gilla-Mods/releases/latest)** from Releases. One 227 MB app with every tool inside, so nothing has to be moved or installed by hand.

### What to do, in order (the same guide is at the top inside the app)

**First time:** tap Install & open on any card. The headset opens a settings page once: turn on "Allow from this source" for Fr0gz Hub, then go back. The install continues by itself.

**Path A — Gilla mod, no root (easiest)**

1. Tap "Gilla mod (no root)" → Install & open. SpoomzLauncher opens.
2. In SpoomzLauncher tap INSTALL NEW GILLA. It downloads and installs the mod. Needs Wi-Fi; keep about 3 GB free.
3. Tap LAUNCH GILLA. Turn on the private-room toggle first if you want a private room.

**Path B — Gilla mod, rooted**

1. Tap "Root your Quest" → Install & open. Follow the steps inside C.N.E. until it finishes. If the headset restarts, open Fr0gz Hub again.
2. Tap "Gilla mod (rooted)" → Install & open. Zako opens.
3. In Zako tap INSTALL / UPDATE MOD and allow root. Then tap ARM BYPASS, then LAUNCH GILLA.

**Undo root:** tap "Unroot and clean up" → Install & open, then use DeRootify.

### Cards

| Card | Tool | Installs package |
| --- | --- | --- |
| Gilla mod (no root) | SpoomzLauncher 1.5 | `com.spoomz.launcher` |
| Root your Quest | C.N.E. 1.0.0 (Tiramisu / Fugu root kit) | `cne.root.app` |
| Gilla mod (rooted) | Zako Launcher 1.0.7 | `com.gilla.launcher` |
| Unroot and clean up | DeRootify 1.0.2 | `com.derootify.app` |
| Lightning Launcher+ | Lightning Launcher+ 10.0.1 | `com.threethan.launcher` |
| Gilla game | status and launch | `com.gilla.play` / `com.playgilla.gilla` |

Package `com.fr0gz.hub` · Android 10+ (Quest 2 / 3 / 3S / Pro) · 226,751,608 bytes · SHA-256 `85520d7b396efa41a08c9de61a2f38a38e715ec9dc2b80ec99e5e3ad3c991fca`

`CrimsonRoot` is not inside the hub: it is the same root kit as `CNE.apk` with another package name, so the hub carries one root kit.

Source and build steps are in [`hub/`](hub/):

```sh
sh apks/CNE/reassemble.sh
sh hub/build.sh
```

## Files

| File | Size | SHA-256 | Location |
| --- | --- | --- | --- |
| `CNE.apk` | 173.9 MB (`182,318,793` bytes) | `fbea9a2345454749c4066e5a05e318e553baa3e82c0dda2f96134b77a8cefbab` | [`apks/CNE/`](apks/CNE/) (4 split parts) |
| `CrimsonRoot (1).apk` | 175.3 MB (`183,813,833` bytes) | `552ac597f426b33306cee8295e87a2e15f03b7e7161f2694a9c91d5a74c880c3` | [`apks/CrimsonRoot/`](apks/CrimsonRoot/) (4 split parts) |
| `DeRootify-v1.0.2.apk` | 32.6 KB (`33,389` bytes) | `3482dedfb2b296ae2d9f1163bc497a6b5e7d9aa2c8870b7a2d3659b7cd26837d` | [`apks/DeRootify-v1.0.2.apk`](apks/DeRootify-v1.0.2.apk) |
| `LightningLauncher.apk` | 2.7 MB (`2,814,577` bytes) | `0435357049f1e1a4f6e72203718a1d42456f8b411537327e6d510a68cf41cb56` | [`apks/LightningLauncher.apk`](apks/LightningLauncher.apk) |
| `SpoomzLauncher_(1).apk` | 537.0 KB (`549,870` bytes) | `63aa81d3e588ecfdaf1e8b9e99bee74a297f5ca99e2835a60517643db4847386` | [`apks/SpoomzLauncher_(1).apk`](apks/SpoomzLauncher_(1).apk) |
| `ZakoLauncher-1.0.7-515899 (1).apk` | 39.1 MB (`40,969,169` bytes) | `2fe6ad94ecd81d71c4f03272d00c776808f99ec70029b72e80d34763fd9ddc1b` | [`apks/ZakoLauncher-1.0.7-515899 (1).apk`](apks/ZakoLauncher-1.0.7-515899%20(1).apk) |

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
