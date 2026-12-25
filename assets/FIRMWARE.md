# Managed firmware archives

These packages are used by Omnidroid's managed firmware installer, following the Sega CD asset installation lifecycle.

- `saturn.zip`: YabaSanshiro Saturn BIOS.
- `pc-engine-cd.zip`: Geargrafx Super CD-ROM² System Card 3.0 (`syscard3.pce`).
- `colecovision.zip`: Gearcoleco ColecoVision BIOS.
- `msx.zip`: shared fMSX firmware for MSX/MSX2, disk support and the supported sound/font expansions.
- `fds.zip`: FCEUmm Famicom Disk System BIOS (`disksys.rom`).
- `neo-geo.zip`: a placeholder `neogeo.zip` for FBNeo. It holds only a text file, has no SNK code or data, and does not start Neo Geo games. The app never replaces a player's own `neogeo.zip` with it.

`firmware-sources.json` records the exact upstream source revisions, download URLs, MD5 values, SHA-256 values and sizes. Entries with a `localPath` come from this repository instead of a download. Package entries use the filenames expected by the cores.

The root `firmware-packages.json` is the generation specification. Run `python package_firmware.py` from OmnidroidCores to regenerate the ZIPs, or `python package_firmware.py --verify` to validate checked-in archives without network access. Downloads and archive entries must match the declared checksums. Tests also reject missing, extra, duplicate and malformed entries.

Omnidroid downloads these ZIPs from `assets/` at the core version used by the app. The Android build also includes `pc-engine-cd.zip` from this directory so either PC Engine core can install it offline. Publish the archives in the matching OmnidroidCores tag before releasing an app that downloads them. Once installed, the app can repair missing or corrupt firmware from its verified local cache.

Atari 5200, Atari800 and Opera already provide built-in replacement boot firmware in the selected cores. The configured VICE x64, AppleWin and Virtual Jaguar machines require no external firmware package.
