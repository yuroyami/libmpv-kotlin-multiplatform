#!/usr/bin/env bash
# Runs the linked Kotlin/Native test programs on one iOS or tvOS simulator.
#
# `./kotlin test` starts and stops a simulator for each module, and does not wait until the start is complete. The first
# video decode is then slow enough to fail a test. This script starts one simulator, waits, and runs every program on it.
#
#   ./kotlin build -m libmpv-kmp-native -m libmpv-kmp -p iosSimulatorArm64
#   scripts/run-simulator-tests.sh ios libmpv-kmp-native libmpv-kmp
set -euo pipefail
cd "$(dirname "$0")/.."

system="${1:-}"
case "$system" in
    ios) runtime=iOS; name=iPhone; target=IosSimulatorArm64 ;;
    tvos) runtime=tvOS; name="Apple TV"; target=TvosSimulatorArm64 ;;
    *) echo "usage: $0 ios|tvos <module>..." >&2; exit 2 ;;
esac
shift
[ $# -gt 0 ] || { echo "name at least one module" >&2; exit 2; }

for module in "$@"; do
    program="build/tasks/_${module}_link${target}TestDebug/${module}_test.kexe"
    [ -f "$program" ] || { echo "$program is missing: build $module for $system first" >&2; exit 1; }
done

# The first matching device of the newest runtime. A runtime for one device model has a longer id, and is left out.
device="$(xcrun simctl list devices available --json | jq -r --arg runtime "$runtime" --arg name "$name" '
    [.devices | to_entries[]
        | {version: (.key | capture("SimRuntime\\." + $runtime + "-(?<v>[0-9]+(-[0-9]+)*)$").v | split("-") | map(tonumber)), device: .value[]}
        | select(.device.name | startswith($name))]
    | (map(.version) | max) as $newest | map(select(.version == $newest)) | .[0].device.udid // empty')"
[ -n "$device" ] || { echo "this machine has no $runtime simulator" >&2; exit 1; }

# Shut down only a simulator that this script started.
if ! xcrun simctl list devices booted | grep "$device" > /dev/null; then
    trap 'xcrun simctl shutdown "$device" || true' EXIT
fi
xcrun simctl bootstatus "$device" -b

# Every program runs, so one run shows every failure.
failed=""
for module in "$@"; do
    echo "== $module on $runtime"
    xcrun simctl spawn "$device" "$PWD/build/tasks/_${module}_link${target}TestDebug/${module}_test.kexe" || failed="$failed $module"
done
[ -z "$failed" ] || { echo "failed:$failed" >&2; exit 1; }
