# Gilla Mods

APK collection containing four Android packages.

## Files

| File | Size | SHA-256 | Location |
| --- | --- | --- | --- |
| `CNE.apk` | 173.9 MB (`182,318,793` bytes) | `fbea9a2345454749c4066e5a05e318e553baa3e82c0dda2f96134b77a8cefbab` | [`apks/CNE/`](apks/CNE/) (4 split parts) |
| `DeRootify-v1.0.2.apk` | 32.6 KB (`33,389` bytes) | `3482dedfb2b296ae2d9f1163bc497a6b5e7d9aa2c8870b7a2d3659b7cd26837d` | [`apks/DeRootify-v1.0.2.apk`](apks/DeRootify-v1.0.2.apk) |
| `LightningLauncher.apk` | 2.7 MB (`2,814,577` bytes) | `0435357049f1e1a4f6e72203718a1d42456f8b411537327e6d510a68cf41cb56` | [`apks/LightningLauncher.apk`](apks/LightningLauncher.apk) |
| `SpoomzLauncher_(1).apk` | 537.0 KB (`549,870` bytes) | `63aa81d3e588ecfdaf1e8b9e99bee74a297f5ca99e2835a60517643db4847386` | [`apks/SpoomzLauncher_(1).apk`](apks/SpoomzLauncher_(1).apk) |

Full checksums are also listed in [`SHA256SUMS.txt`](SHA256SUMS.txt).

## Reassembling `CNE.apk`

Because GitHub enforces a 100 MB per-file limit for regular Git commits, `CNE.apk` (173.9 MB) is stored as four split parts under [`apks/CNE/`](apks/CNE/):

- `CNE.apk.part00` (45 MB)
- `CNE.apk.part01` (45 MB)
- `CNE.apk.part02` (45 MB)
- `CNE.apk.part03` (39 MB)

### macOS / Linux / Git Bash

```sh
sh apks/CNE/reassemble.sh
```

Or manually:

```sh
cat apks/CNE/CNE.apk.part0* > apks/CNE.apk
```

### Windows (Command Prompt)

```bat
apks\CNE\reassemble.bat
```

Or manually:

```bat
copy /b apks\CNE\CNE.apk.part00+apks\CNE\CNE.apk.part01+apks\CNE\CNE.apk.part02+apks\CNE\CNE.apk.part03 apks\CNE.apk
```

Both scripts automatically verify the SHA-256 checksum of the reconstructed `apks/CNE.apk`.
