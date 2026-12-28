# Gilla Hub

One Quest app that replaces the step-by-step tutorial. It carries every tool from the
Gilla Mods collection inside itself, installs the one you pick and opens it. The user
never moves APK files around by hand.

- Package: `com.gillahub.app`
- Min Android: 10 (API 29). Built for Meta Quest 2 / 3 / 3S / Pro.
- Output: `dist/GillaHub.apk` (about 227 MB, everything embedded).
- Ready-made build: download `GillaHub.apk` from the repository Releases page.

## Cards on the home screen

Cards are shown in the recommended order:

| Card | Bundled APK | Installs package | What it does |
| --- | --- | --- | --- |
| Gilla mod (no root) | `SpoomzLauncher_(1).apk` (SpoomzLauncher 1.5) | `com.spoomz.launcher` | Non-root Gilla mod launcher. It downloads the modded Gilla, installs it and launches it. Needs Wi-Fi. |
| Root your Quest | `CNE.apk` (C.N.E. 1.0.0) | `cne.root.app` | One-tap Quest root kit (Tiramisu / Fugu exploit with KernelSU). Needed only for the rooted mod. |
| Gilla mod (rooted) | `ZakoLauncher-1.0.7-515899 (1).apk` (Zako Launcher 1.0.7) | `com.gilla.launcher` | Rooted Gilla mod launcher. Installs the mod and arms the bypass; files go to `/data/adb/gilla`. |
| Unroot and clean up | `DeRootify-v1.0.2.apk` (DeRootify 1.0.2) | `com.derootify.app` | Removes root manager apps and leftover root files. |
| Lightning Launcher+ | `LightningLauncher.apk` (10.0.1) | `com.threethan.launcher` | Optional Quest app launcher by threethan, GPL-3.0. |
| Gilla game | none | `com.gilla.play` / `com.playgilla.gilla` | Shows whether Gilla is installed and opens it. |

`CrimsonRoot` from the collection is not bundled: it is the same root kit as C.N.E.
with another package name, so keeping both would install two root tools.

## How it works

- Every APK is stored uncompressed in `assets/apks/` of the hub.
- Tapping **Install & open** copies the asset into a `PackageInstaller` session and
  commits it. The headset shows its normal install dialog; the hub opens the app after
  the install succeeds and shows the reason on the card if it fails.
- The first install opens the "install unknown apps" settings page once. When the user
  comes back with the switch on, the pending install continues by itself.
- Installed cards show **Open** and **Uninstall**. The original APKs keep their own
  package names and signatures, so every tool still works exactly as it does alone.
- No internet permission is used by the hub itself.

## Build

Needs on the build machine:

- JDK 17 or newer (`javac`, `jar`, `keytool` on PATH)
- Python 3 (`python` on PATH)
- Android SDK with `platforms/android-34` and `build-tools/36.0.0`
  (`sdkmanager "platforms;android-34" "build-tools;36.0.0"`)
  Build-tools 36 is required: D8 from 34.0.0 crashes on class files from JDK 21.

Commands (run from this `hub/` folder):

```bat
build.bat
```

```sh
sh build.sh
```

When building inside the Gilla-Mods repository, the build reads the five APKs from
`../apks/` (`CNE.apk`, `DeRootify-v1.0.2.apk`, `LightningLauncher.apk`,
`SpoomzLauncher_(1).apk`, `ZakoLauncher-1.0.7-515899 (1).apk`). Assemble `CNE.apk` first:

```sh
sh apks/CNE/reassemble.sh
sh hub/build.sh
```

Standalone copies under `hub/apks/` (`cne.apk`, `spoomz.apk`, `zako.apk`,
`derootify.apk`, `lightning.apk`) are used if present. `APKS_DIR` overrides the search.
Set `ANDROID_SDK` (or `ANDROID_HOME`) if the SDK is not in the default location.

The build runs `aapt2 compile/link`, `javac`, `d8`, `tools/apkpack.py`, `zipalign`,
and `apksigner`, and ends with `dist/GillaHub.apk`. Build steps: compile resources, link
the base APK with assets stored uncompressed (`-0 apk`), compile Java (`--release 11`),
dex with d8 (min API 29), add a stored `classes.dex`, align, sign, verify.

### Signing

`keystore/gilla-hub.jks` is created on the first build (alias `gillahub`, password
`android`, self-signed). Keep this file: updates must be signed with the same key, or the
headset will refuse to install the new hub over the old one. The keystore is ignored by
git on purpose.

## Install on the headset

With a Quest in developer mode and USB connected:

```sh
adb install -r dist/GillaHub.apk
```

Or copy the APK to the headset and open it in the Files app.

## Rename it to your own name

- App name and tagline: `app/res/values/strings.xml` (`app_name`, `tagline`).
- Icon: replace the five `app/res/mipmap-*/ic_launcher.png` files.
- Card titles, tags, descriptions and credits: `app/java/com/gillahub/app/Catalog.java`.
- Package name: change `package="com.gillahub.app"` in `app/AndroidManifest.xml` and the
  `com.gillahub.app` package in the three Java files (rename the folder to match).
- Footer text comes from `app_name` and the APK version; bump `versionCode` /
  `versionName` in the manifest for each release.

## Update a bundled tool

1. Replace the APK (in `../apks/` for the repo layout, or in `apks/` standalone).
2. If its package name changed, update `Catalog.TOOLS` in `Catalog.java`.
3. Update `SHA256SUMS.txt` in the collection.
4. Rebuild. The hub card shows the installed version read from the headset.

## Notes and limits

- The hub orchestrates; it does not change the bundled apps. Each app belongs to its
  author: SpoomzLauncher (signed SPOOMZ), Zako Launcher (signed KAI), C.N.E. root kit
  (signed ANDROIDD), DeRootify (github.com/RandomShitTest/DeRootify), Lightning
  Launcher+ (threethan, GPL-3.0). See the Credits card and the collection README.
- SpoomzLauncher looks for modded Gilla builds in `SpoomzVR/Gillamodlauncher` releases and
  falls back to a Google Drive link. That GitHub repo returned 404 when this project was
  built, so only the Drive fallback is known to exist. The hub does not change that.
- Zako Launcher needs root from C.N.E. and keeps its scripts in `/data/adb/gilla`.
- Rooting touches the headset OS. The bundled root kit carries per-build device targets
  (Quest 2 / 3 / 3S / Pro); use it only on a supported build.
- The APK was built and checked on the build machine only; the install flow and auto-open
  still need a check on a real headset.
