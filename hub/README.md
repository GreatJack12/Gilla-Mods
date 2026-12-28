# Fr0gz Hub

One small Quest app for the no-root Gilla mod. It carries **Fr0gz Mods** inside itself,
installs it with one tap and opens it. No root, no root tools, no manual file moving.

- Package: `com.fr0gz.hub`
- Min Android: 10 (API 29). Built for Meta Quest 2 / 3 / 3S / Pro.
- Output: `dist/Fr0gzHub.apk` (under 1 MB; the launcher is embedded).
- Ready-made build: download `Fr0gzHub.apk` from the repository Releases page.
- Bundled launcher: **Fr0gz Mods** (`apks/spoomz.apk`, 152 KB) — also published alone as
  `Fr0gzMods.apk` in the same release.

## Screen layout, top to bottom

1. Title "Fr0gz Hub" and the tagline.
2. **How to use — in order**: the written guide. No root needed, the one-time "Allow from
   this source" setting, install Fr0gz Mods, install the Gilla mod, play, update. The text
   lives in `Catalog.GUIDE`.
3. **Fr0gz Mods** card: Install & open → Open after install, plus Uninstall.
4. **Gilla game**: shows whether Gilla is installed and opens it.
5. **Credits**.

### Guide steps (same text as in the APK)

**No root needed:** you do not need to root your Quest and you do not need any root tool.
Fr0gz Mods works on a normal headset.

**First time:** tap Install & open on the Fr0gz Mods card. If the headset opens a settings
page, turn on "Allow from this source" for Fr0gz Hub, then go back. The install continues
by itself.

1. **Install Fr0gz Mods:** tap Install & open on the card. Fr0gz Mods opens by itself. If
   the headset asks, allow installs from Fr0gz Mods too.
2. **Install the Gilla mod:** in Fr0gz Mods tap INSTALL NEW GILLA. It downloads the mod
   and installs it. Needs Wi-Fi; keep about 3 GB free. When the headset pop-up shows, tap
   Install.
3. **Play:** back in Fr0gz Mods tap LAUNCH GILLA. Turn on the private-room toggle first if
   you want a private room.
4. **After that:** to update, open Fr0gz Mods and tap UPDATE GILLA.

## Fr0gz Mods (the rebranded launcher)

`apks/spoomz.apk` is the SpoomzLauncher 1.5 APK rebuilt as Fr0gz Mods:

| What | Before | After |
| --- | --- | --- |
| App name (launcher label) | `SpoomzLauncher` | `Fr0gz Mods` |
| Icon + adaptive foreground | Spoomz logo | dark tile, green circle, bold **F** |
| Header image in the app | Spoomz logo | `FR0GZ` / `MODS` wordmark |
| Tagline | "A non-root working Gilla mod" | "A no-root Gilla mod by Fr0gz" |
| Buttons / labels | `JOIN SPOOMZ MODDING`, `SPOOMZ PAID` | `JOIN FR0GZ MODDING`, `FR0GZ PAID` |
| Bug-report header, user agent | `SpoomzLauncher` | `Fr0gz Mods` / `Fr0gzMods` |
| Signature | SPOOMZ key | Fr0gz key (`CN=Fr0gz Hub`, same key as the hub) |

Kept on purpose so the launcher still works: package `com.spoomz.launcher`, version
1.5 (code 6), the Gilla download sources (`SpoomzVR/Gillamodlauncher` GitHub releases and
the Google Drive fallback), the `com.spoomz.launcher.paid` check, and the intent extras.

Because the signature changed, a headset that still has the original SpoomzLauncher
installed must uninstall it first; the hub shows "A different copy of this app is
installed. Remove it first, then install again." and the card's Uninstall button does
that.

How it was made: decode with apktool 3.0.3, edit `res/values/strings.xml`, the visible
`const-string` literals in `smali/com/spoomz/launcher/{Config,Downloader,Installer,Scene}.smali`,
and the four PNGs (`ic_fg`, `logo`, `ic_launcher` xhdpi/xxxhdpi), rebuild, zipalign, sign
with `keystore/fr0gz-hub.jks` (alias `fr0gz`).

## How the hub works

- Fr0gz Mods is stored uncompressed in `assets/apks/spoomz.apk` of the hub.
- Tapping **Install & open** copies the asset into a `PackageInstaller` session and
  commits it. The headset shows its normal install dialog; the hub opens Fr0gz Mods after
  the install succeeds and shows the reason on the card if it fails.
- The first install opens the "install unknown apps" settings page once. When the user
  comes back with the switch on, the pending install continues by itself.
- Installed card shows **Open** and **Uninstall**.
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

The build reads the bundled launcher from, in order: `./apks/spoomz.apk`, `$APKS_DIR`,
`../apks/spoomz.apk` (repo `hub/apks/`), then `../apks/SpoomzLauncher_(1).apk` (original).
Standalone checkouts keep the Fr0gz Mods APK in `apks/spoomz.apk`; the Gilla-Mods repo
keeps it in `hub/apks/spoomz.apk`. Set `ANDROID_SDK` (or `ANDROID_HOME`) if the SDK is not
in the default location.

The build runs `aapt2 compile/link`, `javac`, `d8`, `tools/apkpack.py`, `zipalign`, and
`apksigner`, and ends with `dist/Fr0gzHub.apk`. Build steps: compile resources, link the
base APK with the asset stored uncompressed (`-0 apk`), compile Java (`--release 11`), dex
with d8 (min API 29), add a stored `classes.dex`, align, sign, verify.

### Signing

`keystore/fr0gz-hub.jks` is created on the first build (alias `fr0gz`, password
`android`, self-signed, `CN=Fr0gz Hub`). The same key signs the hub and Fr0gz Mods. Keep
this file: updates must be signed with the same key, or the headset refuses to install
over the old copy. The keystore is ignored by git on purpose.

## Install on the headset

With a Quest in developer mode and USB connected:

```sh
adb install -r dist/Fr0gzHub.apk
```

Or copy the APK to the headset and open it in the Files app. Fr0gz Mods alone:
`adb install -r dist/Fr0gzMods.apk`.

## Change the branding or texts

- Hub name and tagline: `app/res/values/strings.xml` (`app_name`, `tagline`).
- Hub icon: replace the five `app/res/mipmap-*/ic_launcher.png` files.
- Guide text: `Catalog.GUIDE` in `app/java/com/fr0gz/hub/Catalog.java`.
- Card titles, tags, descriptions and credits: `Catalog.TOOLS` and `Catalog.CREDITS`.
- Bump `versionCode` / `versionName` in the manifest for each release.

## Update the bundled launcher

1. Replace `apks/spoomz.apk` (standalone) or `hub/apks/spoomz.apk` (repo).
2. If its package name changed, update `Catalog.TOOLS` in `Catalog.java`.
3. Update `apks/SHA256SUMS.txt`.
4. Rebuild. The card shows the installed version read from the headset.

## Notes and limits

- No root is used or needed. Root tools are not bundled.
- Fr0gz Mods is a rebuilt SpoomzLauncher. The base launcher is by SPOOMZ (signed SPOOMZ);
  the Gilla mod itself is not included: Fr0gz Mods downloads it from the
  `SpoomzVR/Gillamodlauncher` releases and falls back to a Google Drive link.
- The launcher and the hub were built and checked on the build machine only. The install
  flow, the auto-open and the branded screens still need a check on a real headset.
