#!/usr/bin/env bash
#
# Builds three projects against the staged artifacts of this checkout, as an app outside this repository would:
# a plain JVM app and a Kotlin Multiplatform library with Gradle, and a Kotlin Toolchain app. Each one that can run on
# this machine plays a clip. Gradle starts with an empty dependency cache, so a cached file cannot hide a missing one.
#
#   scripts/check-consumers.sh            every project; the Apple targets need a Mac
#   scripts/check-consumers.sh --no-stage use what build/verification-maven holds
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
case "$(uname -s)-$(uname -m)" in
    Darwin-arm64) natives=macos-arm64 ;;
    Linux-x86_64) natives=linux-x64 ;;
    Linux-aarch64) natives=linux-arm64 ;;
    *) echo "No natives artifact for $(uname -sm)" >&2; exit 2 ;;
esac
version="$(sed -n 's/^    version:[[:space:]]*//p' "$ROOT/library.module-template.yaml")"
if [ "${1:-}" != "--no-stage" ]; then
    "$ROOT/scripts/stage-verification-maven.sh" libmpv-kmp libmpv-kmp-native libmpv-kmp-android-natives libmpv-kmp-view "libmpv-kmp-$natives-natives"
fi

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
export GRADLE_USER_HOME="$work/gradle"
gradle() {
    local project="$1"; shift
    "$ROOT/verification/gradlew" -p "$ROOT/verification/consumers/$project" --no-daemon --console=plain \
        "-PlibmpvKmpVersion=$version" "$@"
}

gradle gradle-jvm "-Pnatives=$natives" run
if gradle gradle-jvm -Pnatives=none run > "$work/without.log" 2>&1; then
    echo "The app without a natives artifact started. It must fail." >&2; exit 1
fi
grep -q "Add io.github.yuroyami:libmpv-kmp-$natives-natives" "$work/without.log" \
    || { cat "$work/without.log" >&2; echo "The error does not name the missing artifact" >&2; exit 1; }

tasks=(jvmTest compileAndroidMain)
if [ "$natives" = macos-arm64 ]; then tasks+=(macosArm64Test linkDebugFrameworkIosArm64 linkDebugTestIosSimulatorArm64); fi
gradle gradle-kmp "-Pnatives=$natives" "${tasks[@]}"

# The toolchain takes a repository from the disk only as Maven Local, so this run gets the staged folder as its Maven Local.
# The project runs in a copy with the version filled in.
cp -R "$ROOT/verification/consumers/kotlin-toolchain" "$work/toolchain"
cp "$ROOT/kotlin" "$work/toolchain/"
sed -e "s|@VERSION@|$version|g" -e "s|@NATIVES@|$natives|" "$work/toolchain/module.template" > "$work/toolchain/module.yaml"
(cd "$work/toolchain" && KOTLIN_CLI_NO_WELCOME_BANNER=1 \
    KOTLIN_CLI_JAVA_OPTIONS="-Dmaven.repo.local=$ROOT/build/verification-maven" ./kotlin run)
echo "Every consumer works with $version"
