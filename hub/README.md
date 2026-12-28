# Fr0gz Hub

One Quest app that replaces the step-by-step tutorial. It carries every tool from the
Gilla Mods collection inside itself, installs the one you pick and opens it. The user
never moves APK files around by hand.

- Package: `com.fr0gz.hub`
- Min Android: 10 (API 29). Built for Meta Quest 2 / 3 / 3S / Pro.
- Output: `dist/Fr0gzHub.apk` (about 227 MB, everything embedded).
- Ready-made build: download `Fr0gzHub.apk` from the repository Releases page.

## Screen layout, top to bottom

1. Title "Fr0gz Hub" and the tagline.
2. **How to use — in order**: the written guide. It covers the one-time "Allow from this
   source" setting, Path A (no-root Gilla mod), Path B (rooted Gilla mod), undo root, and
   how the cards behave. The text lives in `Catalog.GUIDE`.
3. One card per tool, in the order the guide uses them.
4. **Gilla game**: shows whether Gilla is installed and opens it.
5. **Credits**: Fr0gz Hub and the author of each bundled app.

### Guide steps (same text as in the APK)

**First time:** tap Install & open on any card. The headset opens a settings page once:
turn on "Allow from this source" for Fr0gz Hub, then go back. The install continues by itself.

**Path A — Gilla mod, no root (easiest)**
1. Tap "Gilla mod (no root)" → Install & open. SpoomzLauncher opens.
2. In SpoomzLauncher tap INSTALL NEW GILLA. It downloads and installs the mod. Needs Wi-Fi; keep about 3 GB free.
3. Tap LAUNCH GILLA. Turn on the private-room toggle first if you want a private room.

**Path B — Gilla mod, rooted**
1. Tap "Root your Quest" → Install & open. Follow the steps inside C.N.E. until it finishes. If the headset restarts, open Fr0gz Hub again.
2. Tap "Gilla mod (rooted)" → Install & open. Zako opens.
3. In Zako tap INSTALL / UPDATE MOD and allow root. Then tap ARM BYPASS, then LAUNCH GILLA.

**Undo root:** tap "Unroot and clean up" → Install & open, then use DeRootify.

## Cards

| Card tag | Card | Bundled APK | Installs package |
| --- | --- | --- | --- |
| PATH A · STEP 1 · NO ROOT | Gilla mod (no root) | `SpoomzLauncher_(1).apk` (SpoomzLauncher 1.5) | `com.spoomz.launcher` |
| PATH B · STEP 1 · ROOT | Root your Quest | `CNE.apk` (C.N.E. 1.0.0) | `cne.root.app` |
| PATH B · STEP 2 · AFTER ROOT | Gilla mod (rooted) | `ZakoLauncher-1.0.7-515899 (1).apk` (Zako Launcher 1.0.7) | `com.gilla.launcher` |
| UNDO ROOT · CLEANUP | Unroot and clean up | `DeRootify-v1.0.2.apk` (DeRootify 1.0.2) | `com.derootify.app` |
| OPTIONAL · EXTRA | Lightning Launcher+ | `LightningLauncher.apk` (10.0.1, GPL-3.0) | `com.threethan.launcher` |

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
and `apksigner`, and ends with `dist/Fr0gzHub.apk`. Build steps: compile resources, link
the base APK with assets stored uncompressed (`-0 apk`), compile Java (`--release 11`),
dex with d8 (min API 29), add a stored `classes.dex`, align, sign, verify.

### Signing

`keystore/fr0gz-hub.jks` is created on the first build (alias `fr0gz`, password
`android`, self-signed). Keep this file: updates must be signed with the same key, or the
headset will refuse to install the new hub over the old one. The keystore is ignored by
git on purpose.

## Install on the headset

With a Quest in developer mode and USB connected:

```sh
adb install -r dist/Fr0gzHub.apk
```

Or copy the APK to the headset and open it in the Files app.

## Change the branding or texts

- App name and tagline: `app/res/values/strings.xml` (`app_name`, `tagline`).
- Icon: replace the five `app/res/mipmap-*/ic_launcher.png` files.
- Guide text: `Catalog.GUIDE` in `app/java/com/fr0gz/hub/Catalog.java`.
- Card titles, tags, descriptions and credits: `Catalog.TOOLS` and `Catalog.CREDITS`.
- Package name: change `package="com.fr0gz.hub"` in `app/AndroidManifest.xml`, the
  `com.fr0gz.hub` package in the three Java files, the `ACTION_RESULT` string in
  `ApkInstaller.java`, and the folder `app/java/com/fr0gz/hub`.
- Bump `versionCode` / `versionName` in the manifest for each release.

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
