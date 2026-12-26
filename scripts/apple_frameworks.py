#!/usr/bin/env python3
"""Link LibmpvKmp.framework, the typed Kotlin API and MpvView for Swift, from the klibs that the Kotlin Toolchain writes.

The Kotlin Toolchain compiles a library to klibs, but it links no Apple framework. This script runs the Kotlin/Native
compiler of the toolchain on those klibs, as the Kotlin Gradle plugin does. The framework holds libmpv-kmp-view and mpv, and
exports libmpv-kmp and the KiteCanvas types that the two modules use. An app links this framework or Libmpv.xcframework,
never both. It is written to build/typed/<platform>/LibmpvKmp.framework.

Compile the Debug or Release klibs of each platform first, for example:
  ./kotlin build -m libmpv-kmp-view -p macosArm64

Usage: python3 scripts/apple_frameworks.py [--platforms all] [--build-type release|debug] [--xcframework]
With --xcframework it also packs the frameworks of those platforms into dist/LibmpvKmp.xcframework.zip.
"""
import argparse
import hashlib
from pathlib import Path
import re
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
CACHE = Path.home() / ("Library/Caches/JetBrains/Kotlin" if sys.platform == "darwin" else ".cache/JetBrains/Kotlin")

NAME = "LibmpvKmp"
MODULE = "libmpv-kmp-view"
EXPORT = ["libmpv-kmp", "kitecanvas-pixels", "kitecanvas-surface-pixels"]
# Toolchain platform -> Kotlin/Native target. These are the Apple platforms of libmpv-kmp-view.
PLATFORMS = {
    "iosArm64": "ios_arm64",
    "iosSimulatorArm64": "ios_simulator_arm64",
    "iosX64": "ios_x64",
    "tvosArm64": "tvos_arm64",
    "tvosSimulatorArm64": "tvos_simulator_arm64",
    "macosArm64": "macos_arm64",
}


def run(*args, capture=False):
    print("Running " + " ".join(str(a) for a in args[:4]) + (" ..." if len(args) > 4 else ""), flush=True)
    return subprocess.run([str(a) for a in args], cwd=ROOT, check=True, text=True,
                          stdout=subprocess.PIPE if capture else None).stdout


def kotlin_version():
    text = (ROOT / "libmpv-kmp.module-template.yaml").read_text()
    return re.search(r"(?m)^\s+version:\s*([0-9][^\s#]*)", text.split("kotlin:", 1)[1]).group(1)


def konanc(version):
    found = sorted(d for d in (CACHE / "extract.cache").glob(f"*kotlin-native-prebuilt-{version}-macos-*") if d.is_dir())
    if not found:
        raise RuntimeError(f"No Kotlin/Native {version} in {CACHE}/extract.cache. Compile one Apple klib first.")
    return found[-1] / "bin/konanc"


def module_klib(module, platform):
    """The Debug or the Release klib of [module]. Both hold the same code."""
    task = platform[0].upper() + platform[1:]
    for build_type in ("Debug", "Release"):
        klib = ROOT / f"build/tasks/_{module}_compile{task}{build_type}/{module}.klib"
        if klib.exists():
            return klib
    raise RuntimeError(f"No klib of {module} for {platform}. Run `./kotlin task :{module}:compile{task}Debug` first.")


def dependency_klibs(module, platform):
    """The klibs of the dependencies of [module] on one platform, as `./kotlin show dependencies` resolves them."""
    tree = run("./kotlin", "show", "dependencies", "-m", module, "-p", platform, capture=True)
    klibs = {}
    for name in re.findall(r"─── Module (\S+)", tree):
        if name != module:
            klibs[name] = module_klib(name, platform)
            # The C binding of a module is a klib of its own. The one of libmpv-kmp-native holds mpv.
            for klib in sorted((ROOT / f"build/generated/{name}/{platform}/cinterop").glob("*.klib")):
                klibs[klib.stem] = klib
    suffix = platform.lower()
    # "a -> b" means that the build resolved version b. A folder can hold cinterop klibs next to the main one.
    pattern = rf"([\w.\-]+):([\w.\-]+)-{suffix}:([\w.\-]+)(?: -> ([\w.\-]+))?"
    for group, artifact, declared, resolved in re.findall(pattern, tree):
        version = resolved or declared
        folder = CACHE / ".m2.cache" / group.replace(".", "/") / f"{artifact}-{suffix}" / version
        files = sorted(folder.glob("*.klib"))
        if not files:
            raise RuntimeError(f"No klib for {group}:{artifact}-{suffix}:{version} in {folder}")
        for klib in files:
            name = klib.name.removesuffix(".klib").removeprefix(f"{artifact}-{suffix}-{version}")
            klibs[artifact + name] = klib
    return klibs


# Toolchain platform -> the mpv tree that its klib holds.
TREES = {
    "iosArm64": "ios-arm64",
    "iosSimulatorArm64": "ios-simulator-arm64",
    "iosX64": "ios-simulator-x64",
    "tvosArm64": "tvos-arm64",
    "tvosSimulatorArm64": "tvos-simulator-arm64",
    "macosArm64": "macos-arm64",
}


def add_licences(framework, platform, build_type):
    """Copies the licences and BUILD-INFO.txt that buildscripts/package-shared.sh wrote for the same tree."""
    resources = Path("Versions/A/Resources") if platform.startswith("macos") else Path(".")
    source = ROOT / "build/apple" / TREES[platform] / "Libmpv.framework" / resources
    if not (source / "licenses").is_dir():
        if build_type == "debug":
            return
        raise RuntimeError(f"No licences in {source}. Run buildscripts/package-shared.sh {TREES[platform]} first.")
    (framework / resources).mkdir(parents=True, exist_ok=True)
    shutil.copytree(source / "licenses", framework / resources / "licenses", dirs_exist_ok=True)
    shutil.copy(source / "BUILD-INFO.txt", framework / resources)


def link(platform, build_type, compiler):
    out_dir = ROOT / f"build/typed/{platform}"
    shutil.rmtree(out_dir / f"{NAME}.framework", ignore_errors=True)
    out_dir.mkdir(parents=True, exist_ok=True)
    deps = dependency_klibs(MODULE, platform)
    missing = [e for e in EXPORT if e not in deps]
    if missing:
        raise RuntimeError(f"{NAME} exports {missing}, which {MODULE} does not depend on for {platform}")
    args = [compiler, "-produce", "framework", "-target", PLATFORMS[platform], "-o", out_dir / NAME,
            f"-Xinclude={module_klib(MODULE, platform)}", "-Xexport-kdoc",
            # Without this, a klib that is missing here turns into a crash at the first call.
            "-Xpartial-linkage-loglevel=ERROR"]
    for library in deps.values():
        args += ["-library", library]
    args += [f"-Xexport-library={deps[e]}" for e in EXPORT]
    args += ["-g"] if build_type == "debug" else ["-opt"]
    run(*args)
    framework = out_dir / f"{NAME}.framework"
    add_licences(framework, platform, build_type)
    print(f"Wrote {framework.relative_to(ROOT)}", flush=True)
    return framework


def pack(platforms):
    """Packs the frameworks into dist/LibmpvKmp.xcframework.zip, with its checksum."""
    typed = ROOT / "build/typed"
    slices = {p: typed / p / f"{NAME}.framework" for p in platforms}
    # An XCFramework holds one framework for the iOS simulator, so that one has both architectures.
    if "iosX64" in slices and "iosSimulatorArm64" in slices:
        fat = typed / "iosSimulator" / f"{NAME}.framework"
        shutil.rmtree(fat.parent, ignore_errors=True)
        shutil.copytree(slices["iosSimulatorArm64"], fat, symlinks=True)
        run("lipo", "-create", slices["iosSimulatorArm64"] / NAME, slices["iosX64"] / NAME, "-output", fat / NAME)
        slices["iosSimulatorArm64"] = fat
        del slices["iosX64"]
    out = typed / f"{NAME}.xcframework"
    shutil.rmtree(out, ignore_errors=True)
    args = []
    for framework in slices.values():
        run("codesign", "--force", "--sign", "-", framework)
        args += ["-framework", framework]
    run("xcodebuild", "-create-xcframework", *args, "-output", out)
    dist = ROOT / "dist"
    dist.mkdir(exist_ok=True)
    archive = dist / f"{NAME}.xcframework.zip"
    archive.unlink(missing_ok=True)
    # -y keeps the links of the macOS framework.
    subprocess.run(["zip", "-q", "-X", "-y", "-r", str(archive), out.name], cwd=typed, check=True)
    digest = hashlib.sha256(archive.read_bytes()).hexdigest()
    (dist / f"{archive.name}.sha256").write_text(f"{digest}  {archive.name}\n")
    print(f"Wrote {archive.relative_to(ROOT)}", flush=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--platforms", default="macosArm64", help="comma-separated toolchain platforms, or all")
    parser.add_argument("--build-type", choices=("debug", "release"), default="release")
    parser.add_argument("--xcframework", action="store_true", help=f"also pack dist/{NAME}.xcframework.zip")
    args = parser.parse_args()
    platforms = list(PLATFORMS) if args.platforms == "all" else [p for p in args.platforms.split(",") if p]
    unknown = [p for p in platforms if p not in PLATFORMS]
    if unknown:
        raise RuntimeError(f"Unknown platforms {unknown}. Known: {list(PLATFORMS)}")
    compiler = konanc(kotlin_version())
    # One link at a time: each one starts a compiler that can use 3 GB of memory.
    for platform in platforms:
        link(platform, args.build_type, compiler)
    if args.xcframework:
        pack(platforms)


if __name__ == "__main__":
    try:
        main()
    except (subprocess.CalledProcessError, RuntimeError, OSError) as error:
        print(str(error), file=sys.stderr)
        sys.exit(1)
