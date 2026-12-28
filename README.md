# Gilla Mods

APK collection containing six Android packages, plus two apps built by **Fr0gz** for the no-root Gilla mod:

- **Fr0gz Hub** — small installer app (218 KB). Fr0gz Mods is inside it; one tap installs and opens it.
- **Fr0gz Mods** — no-root Gilla mod launcher (rebranded build of SpoomzLauncher 1.5).

No root is needed.

## Fr0gz Hub + Fr0gz Mods (no root)

Download from Releases:
- **[Fr0gzHub.apk](https://github.com/GreatJack12/Gilla-Mods/releases/latest)** — recommended. Small; the launcher is inside.
- **[Fr0gzMods.apk](https://github.com/GreatJack12/Gilla-Mods/releases/latest)** — the launcher alone, without the hub.

### What to do, in order (the same guide is at the top inside Fr0gz Hub)

**No root needed:** you do not need to root your Quest and you do not need any root tool. Fr0gz Mods works on a normal headset.

**First time:** open Fr0gz Hub and tap Install & open on the Fr0gz Mods card. If the headset opens a settings page, turn on "Allow from this source" for Fr0gz Hub, then go back. The install continues by itself.

1. **Install Fr0gz Mods:** Fr0gz Mods opens by itself. If the headset asks, allow installs from Fr0gz Mods too.
2. **Install the Gilla mod:** in Fr0gz Mods tap INSTALL NEW GILLA. It downloads the mod and installs it. Needs Wi-Fi; keep about 3 GB free. When the headset pop-up shows, tap Install.
3. **Play:** back in Fr0gz Mods tap LAUNCH GILLA. Turn on the private-room toggle first if you want a private room.
4. **After that:** to update, open Fr0gz Mods and tap UPDATE GILLA.

Fr0gz Hub also shows whether Gilla is installed and has an **Open Gilla** button.

### Fr0gz Mods

Fr0gz Mods is SpoomzLauncher 1.5 rebuilt: new name, icon, in-app logo, tagline, button labels and a new signature (Fr0gz key, `CN=Fr0gz Hub`). The package name stays `com.spoomz.launcher` and the Gilla mod still comes from the SpoomzVR/Gillamodlauncher releases (Google Drive fallback), so the launcher keeps working.

If the original SpoomzLauncher is installed on the headset, uninstall it first: the signature is different. Fr0gz Hub tells you this and its Uninstall button removes the old copy.

| App | Package | Size | SHA-256 |
| --- | --- | --- | --- |
| Fr0gz Hub 2.0.0 | `com.fr0gz.hub` | 217,959 bytes | `5025eadefd2f81c0a36c0fb79fe24cc046e294ac14fd8b9a70a19608f9340249` |
| Fr0gz Mods (SpoomzLauncher 1.5 rebuild) | `com.spoomz.launcher` | 152,516 bytes | `70a01146534209a02f019f7be822fb8fd1bfbef79ef5a96e6081ab4f2ea6df9d` |

Android 10+ (Quest 2 / 3 / 3S / Pro). Source and build steps are in [`hub/`](hub/); the Fr0gz Mods build is in [`hub/apks/spoomz.apk`](hub/apks/spoomz.apk).

```sh
sh hub/build.sh
```

## Root tools (optional)

The collection also carries the older tools unchanged as separate downloads: `CNE.apk` (C.N.E. 1.0.0 root kit), `CrimsonRoot (1).apk`, `DeRootify-v1.0.2.apk`, `ZakoLauncher-1.0.7-515899 (1).apk` (rooted Gilla mod launcher) and `LightningLauncher.apk`. Fr0gz Hub and Fr0gz Mods do not use them and do not need root.

## Files

| File | Size | SHA-256 | Location |
| --- | --- | --- | --- |
| `CNE.apk` | 173.9 MB (`182,318,793` bytes) | `fbea9a2345454749c4066e5a05e318e553baa3e82c0dda2f96134b77a8cefbab` | [`apks/CNE/`](apks/CNE/) (4 split parts) |
| `CrimsonRoot (1).apk` | 175.3 MB (`183,813,833` bytes) | `552ac597f426b33306cee8295e87a2e15f03b7e7161f2694a9c91d5a74c880c3` | [`apks/CrimsonRoot/`](apks/CrimsonRoot/) (4 split parts) |
| `DeRootify-v1.0.2.apk` | 32.6 KB (`33,389` bytes) | `3482dedfb2b296ae2d9f1163bc497a6b5e7d9aa2c8870b7a2d3659b7cd26837d` | [`apks/DeRootify-v1.0.2.apk`](apks/DeRootify-v1.0.2.apk) |
| `LightningLauncher.apk` | 2.7 MB (`2,814,577` bytes) | `0435357049f1e1a4f6e72203718a1d42456f8b411537327e6d510a68cf41cb56` | [`apks/LightningLauncher.apk`](apks/LightningLauncher.apk) |
| `SpoomzLauncher_(1).apk` | 537.0 KB (`549,870` bytes) | `63aa81d3e588ecfdaf1e8b9e99bee74a297f5ca99e2835a60517643db4847386` | [`apks/SpoomzLauncher_(1).apk`](apks/SpoomzLauncher_(1).apk) (original, by SPOOMZ) |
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
