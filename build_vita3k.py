#!/usr/bin/env python3
"""Build Vita3K-Plus with Omnidroid's own Android host; no upstream app binary."""
from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

from build_eden import validate_library

CORES = Path(__file__).resolve().parent
ROOT = CORES.parent
SOURCE = ROOT / "modules/vita/upstream/vita3k-plus"
ENGINE = ROOT / "modules/vita/engine"
OUTPUT = CORES / "omnidroid_core_vita3k/src/main/jniLibs/arm64-v8a"
NDK_VERSION = "29.0.14206865"
API = 28
LIBRARY = "libomnidroid-vita3k.so"


def run(*args: str, **kwargs) -> str:
    print("+ " + subprocess.list2cmdline(list(args)), flush=True)
    return subprocess.run(args, check=True, text=True, **kwargs).stdout or ""


def build(source: Path = SOURCE, output: Path = OUTPUT, jobs: int = 2, build_root: Path | None = None) -> None:
    if os.name == "nt":
        raise RuntimeError("Build the Vita engine on Linux (modules/vita/engine/build-linux.sh in Docker).")
    commit = run("git", "-C", str(source), "rev-parse", "HEAD", capture_output=True).strip()
    if run("git", "-C", str(source), "status", "--porcelain", "--untracked-files=no", "--ignore-submodules=dirty", capture_output=True).strip():
        raise RuntimeError("Vita3K-Plus source has tracked changes; use a clean pinned checkout")
    sdk = Path(os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or "")
    ndk = sdk / "ndk" / NDK_VERSION
    if not (ndk / "build/cmake/android.toolchain.cmake").is_file():
        raise RuntimeError(f"Install NDK {NDK_VERSION} in ANDROID_HOME")
    vcpkg = Path(os.environ.get("VCPKG_ROOT", ""))
    if not (vcpkg / "scripts/buildsystems/vcpkg.cmake").is_file():
        raise RuntimeError("Set VCPKG_ROOT to a bootstrapped vcpkg checkout")
    cmake = shutil.which("cmake")
    if not cmake:
        raise RuntimeError("Install CMake 3.22 or newer")

    build_root = build_root or ROOT / "build/vita" / commit / "engine-v1"
    run("git", "-C", str(source), "submodule", "update", "--init", "--recursive", "--depth", "1")
    staged = build_root / "source"
    run("python3", str(ENGINE / "stage_project.py"), str(source), str(staged))

    core_build = build_root / "core"
    cache = core_build / "CMakeCache.txt"
    if cache.is_file() and "CMAKE_SYSTEM_NAME:UNINITIALIZED=Android" not in cache.read_text(errors="replace"):
        shutil.rmtree(core_build)  # A configure without the Android toolchain cannot be reused.
    env = dict(os.environ, ANDROID_NDK_HOME=str(ndk), VCPKG_ROOT=str(vcpkg))
    # Upstream chains vcpkg's and the NDK's toolchains (cmake/vcpkg_android.cmake) only when the
    # target system is already Android before project(), as Gradle's CMake integration sets it.
    run(cmake, "-G", "Ninja", "-S", str(staged), "-B", str(core_build),
        "-DCMAKE_SYSTEM_NAME=Android", f"-DCMAKE_SYSTEM_VERSION={API}",
        "-DANDROID_ABI=arm64-v8a", f"-DANDROID_PLATFORM=android-{API}", "-DANDROID_STL=c++_static",
        f"-DANDROID_NDK={ndk}", "-DCMAKE_BUILD_TYPE=Release", "-DOMNIDROID_ENGINE=ON",
        "-DSDL_SHARED=OFF", "-DSDL_STATIC=ON", "-DSDL_TEST_LIBRARY=OFF",
        f"-DVCPKG_INSTALLED_DIR={build_root / 'vcpkg_installed'}",
        "-DCMAKE_EXPORT_COMPILE_COMMANDS=ON", env=env)
    run(cmake, "--build", str(core_build), "--target", "omnidroid-vita-engine", "--parallel", str(jobs), env=env)
    library = next(core_build.rglob(LIBRARY))
    nm = next((ndk / "toolchains/llvm/prebuilt").glob("*/bin/llvm-nm"))
    run("python3", str(ROOT / "modules/host/tools/verify_boundary.py"), "--policy", str(ENGINE / "boundary.json"),
        "--compile-commands", str(core_build / "compile_commands.json"),
        "--library", str(library), "--nm", str(nm))
    stage_library(library, output, commit, ndk)
    licenses = ROOT / "omnidroid-app/src/main/assets/vita"
    licenses.mkdir(parents=True, exist_ok=True)
    shutil.copy2(source / "COPYING.txt" if (source / "COPYING.txt").is_file() else source / "LICENSE", licenses / "LICENSE")


def stage_library(engine: Path, output: Path, commit: str, ndk: Path) -> None:
    """Stage the merged engine/JNI library and its build provenance."""
    validate_library(engine)
    output.mkdir(parents=True, exist_ok=True)
    strip = next((ndk / "toolchains/llvm/prebuilt").glob("*/bin/llvm-strip"))
    with tempfile.TemporaryDirectory(dir=output.parent, prefix=".vita3k-") as temporary:
        staged = Path(temporary) / LIBRARY
        shutil.copy2(engine, staged)
        run(str(strip), "--strip-unneeded", str(staged))
        digest = hashlib.sha256(staged.read_bytes()).hexdigest()
        os.replace(staged, output / LIBRARY)
    patches = sorted(p.name for p in (ROOT / "modules/vita/patches").glob("*.patch"))
    metadata = {"repository": "https://github.com/Ahmed-Abousaif/Vita3K-Plus",
                "upstream": "https://github.com/nckstwrt/Vita3K-Plus", "commit": commit,
                "patches": patches, "ndk": NDK_VERSION, "android_api": API, "abi": "arm64-v8a",
                "library": LIBRARY, "sha256": digest, "profile": "omnidroid-engine-only",
                "host_abi_version": 1, "packaging": "single-library"}
    (output.parents[1] / "vita3k-build.json").write_text(json.dumps(metadata, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, default=SOURCE)
    parser.add_argument("--output", type=Path, default=OUTPUT)
    parser.add_argument("--jobs", type=int, default=2)
    parser.add_argument("--build-root", type=Path, help="Native Linux build directory, useful with Docker volumes")
    args = parser.parse_args()
    build(args.source.resolve(), args.output.resolve(), args.jobs,
          args.build_root.resolve() if args.build_root else None)
