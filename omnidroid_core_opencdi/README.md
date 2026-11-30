# OpenCDi core package

Philips CD-i (Beta), using the unmodified ARM64 and ARMv7 binaries from
[OpenCDi v0.4.3](https://github.com/sigsantilio/opencdi/releases/tag/v0.4.3).
The source revision and release archive/binary checksums are in `PROVENANCE.json`.
The packaged libraries only add Android's required `lib` filename prefix.

From the cores repository, reproduce the package with:

```sh
python update_cores.py --cores opencdi
```

The updater verifies the pinned archive SHA-256 and each ELF architecture before
replacing an installed core. x86 and x86_64 files are empty packaging placeholders;
the app only offers this core on ARM64/ARMv7 devices. The upstream build command is
`cargo ndk -t arm64-v8a -o ./android_libs build --release -p opencdi-libretro`
(and `-t armeabi-v7a` for ARMv7).

A user-provided Mono-I system BIOS is required (`cdi220b.rom` recommended, or
`cdi200.rom`). Digital Video titles also need `vmpega.rom`. No firmware or games
are included. The app uses per-game NVRAM so normal saves and backups apply.
The core reports no disk-control interface, so playlists/disc swapping are not enabled.

Validation: Android ABI/export checks and ARM64 16 KiB ELF alignment; native
v0.4.3 host smoke with a synthetic BIOS, frame/audio callbacks, 8 KiB SRAM and
save-state roundtrip. No Android device was available for an in-app gameplay test.
