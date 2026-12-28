# Gilla Mods

APK collection containing six Android packages, plus three apps built by **Fr0gz**:

- **Fr0gz Hub** — small installer app (218 KB). Fr0gz Mods is inside it; one tap installs and opens it.
- **Fr0gz Mods** — no-root Gilla mod launcher (rebranded build of SpoomzLauncher 1.5).
- **Fr0gz Rooted** — rooted Gilla mod for the real Gilla, on the real Gilla servers. Own app (`com.fr0gz.rooted`), own screen, with the C.N.E. root kit inside the same APK.

## Fr0gz Hub + Fr0gz Mods (no root)

Download from Releases:
- **[Fr0gzHub.apk](https://github.com/GreatJack12/Gilla-Mods/releases/latest)** — recommended for the no-root mod. Small; the launcher is inside.
- **[Fr0gzMods.apk](https://github.com/GreatJack12/Gilla-Mods/releases/latest)** — the launcher alone, without the hub.

### What to do, in order (the same guide is at the top inside Fr0gz Hub)

**No root needed:** you do not need to root your Quest and you do not need any root tool. Fr0gz Mods works on a normal headset.

**First time:** open Fr0gz Hub and tap Install & open on the Fr0gz Mods card. If the headset opens a settings page, turn on "Allow from this source" for Fr0gz Hub, then go back. The install continues by itself.

1. **Install Fr0gz Mods:** Fr0gz Mods opens by itself. If the headset asks, allow installs from Fr0gz Mods too.
2. **Install the Gilla mod:** in Fr0gz Mods tap INSTALL NEW GILLA. It downloads and installs the mod. Needs Wi-Fi; keep about 3 GB free. When the headset pop-up shows, tap Install.
3. **Play:** back in Fr0gz Mods tap LAUNCH GILLA. Turn on the private-room toggle first if you want a private room.
4. **After that:** to update, open Fr0gz Mods and tap UPDATE GILLA.

Fr0gz Hub also shows whether Gilla is installed and has an **Open Gilla** button.

### Fr0gz Mods

Fr0gz Mods is SpoomzLauncher 1.5 rebuilt: new name, icon, in-app logo, tagline, button labels and a new signature (Fr0gz key, `CN=Fr0gz Hub`). The package name stays `com.spoomz.launcher` and the modded Gilla build still comes from the SpoomzVR/Gillamodlauncher releases (Google Drive fallback). That build is a separate modded game with its own servers, not the official Gilla.

If the original SpoomzLauncher is installed on the headset, uninstall it first: the signature is different. Fr0gz Hub tells you this and its Uninstall button removes the old copy.

## Fr0gz Rooted (rooted Gilla mod, real Gilla servers)

Download **[Fr0gzRooted.apk](https://github.com/GreatJack12/Gilla-Mods/releases/latest)** from Releases (223 MB — the C.N.E. root kit is inside).

Fr0gz Rooted is a new app (`com.fr0gz.rooted`), not an update of Zako: it installs next to Zako and Zako can be removed. It has its own screen (not Zako's UI) with its own art (frog banner, step icons, background, app icon), a GitHub button instead of Zako's Discord link, and it bundles the C.N.E. root kit so one APK does root, mod, bypass and launch. It keeps the real Gilla (`com.playgilla.gilla`) untouched and injects the mod menu into the running game with root (Frida), with a bypass that hides the root and Frida traces. The mod payload is Zako's payload, byte-identical, so the in-game menu still shows its own menu text.

Needs: the real Gilla from the Meta store (build 515899 only) and Wi-Fi. Root is done in step 1; the root kit is bundled, so no separate root download is needed.

### What to do, in order

1. **Root your Quest** — card 1: tap **Install C.N.E. & open**. Allow installs from Fr0gz Rooted when the headset asks. Follow C.N.E.'s steps. When you come back the app checks root by itself; tap **Check root** if needed. Allow root for Fr0gz Rooted in SukiSU/Magisk; if commands fail, set its mount namespace to Global and retry.
2. **Install the menu** — card 2: tap **Install / update mod**. With root it unpacks the payload to `/data/adb/gilla` and Gilla's data folder and starts the watcher. It does not start Gilla.
3. **Arm bypass & play** — card 3: tap **Launch Gilla (bypass on)** (or **Arm bypass**, then start Gilla yourself). Open the mod menu inside Gilla.
4. **Tools** — card 3 also has Stop bypass, Refresh status and Read log. Card 4 has identity tools (status, new local ID, clear Gilla cache, restore stock ID): local data only.

Keep in mind:
- Gilla checks the client at sign-in and about every 30 seconds. Play Gilla bans modded accounts and headsets; a ban wave on December 20 banned 300+ modders. A server ban is enforced by Gilla sign-in and cannot be cleared from the device; it expires on its own.
- Fr0gz Rooted source and build steps are in [`fr0gz-rooted/`](fr0gz-rooted/). Its APK is 223 MB, over Git's 100 MB file limit, so it is published in Releases only.

| App | Package | Size | SHA-256 |
| --- | --- | --- | --- |
| Fr0gz Hub 2.0.0 | `com.fr0gz.hub` | 217,959 bytes | `5025eadefd2f81c0a36c0fb79fe24cc046e294ac14fd8b9a70a19608f9340249` |
| Fr0gz Mods (SpoomzLauncher 1.5 rebuild) | `com.spoomz.launcher` | 152,516 bytes | `70a01146534209a02f019f7be822fb8fd1bfbef79ef5a96e6081ab4f2ea6df9d` |
| Fr0gz Rooted 1.1.0 | `com.fr0gz.rooted` | 222,991,822 bytes | `67d23b9c338179e5fe1fdfa45e03ec2950929dde2d328e867af091993080854f` |

Android 10+ (Quest 2 / 3 / 3S / Pro). Hub source is in [`hub/`](hub/) with the Fr0gz Mods build in [`hub/apks/spoomz.apk`](hub/apks/spoomz.apk).

```sh
sh hub/build.sh
```

## Root tools and originals (separate downloads)

The collection also carries the originals unchanged: `CNE.apk` (C.N.E. 1.0.0 root kit), `CrimsonRoot (1).apk`, `DeRootify-v1.0.2.apk`, `ZakoLauncher-1.0.7-515899 (1).apk` (original Zako), `SpoomzLauncher_(1).apk` (original Spoomz) and `LightningLauncher.apk`. Fr0gz Hub and Fr0gz Mods do not use them. Fr0gz Rooted bundles the C.N.E. root kit (from `apks/CNE/`) inside its own APK.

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
