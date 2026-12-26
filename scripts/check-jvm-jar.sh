#!/usr/bin/env bash
# Fails when a JVM jar holds a native library. The desktop libraries belong to the natives artifacts alone.
#
#   scripts/check-jvm-jar.sh path/to/libmpv-kmp-native-jvm.jar
set -euo pipefail

jar="${1:?the jar}"
[ -f "$jar" ] || { echo "No jar at $jar" >&2; exit 1; }
libraries="$(unzip -Z1 "$jar" | grep -E '\.(so|dylib|dll)$' || true)"
if [ -n "$libraries" ]; then
  printf '%s holds native libraries:\n%s\n' "$jar" "$libraries" >&2
  exit 1
fi
echo "$jar holds no native library"
