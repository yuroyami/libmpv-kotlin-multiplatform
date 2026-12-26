#!/usr/bin/env bash
# Prints what the GPL variant of the Android libraries has and the LGPL one lacks, read from COMPONENTS.txt of both zips in
# dist/. With --check it fails when docs/gpl-only-parts.txt says something else, or when the LGPL build has a part of its own.
#   scripts/gpl-only-parts.sh [--check] x86_64
set -euo pipefail
cd "$(dirname "$0")/.."

check=false
if [ "${1:-}" = --check ]; then check=true; shift; fi
abi="${1:?abi, e.g. x86_64}"
parts() { unzip -p "dist/libmpv-kmp-natives$1-$abi.zip" COMPONENTS.txt; }

only_lgpl="$(LC_ALL=C comm -23 <(parts "") <(parts -gpl))"
[ -z "$only_lgpl" ] || { echo "::error::only the LGPL build has: $only_lgpl" >&2; exit 1; }
only_gpl="$(LC_ALL=C comm -13 <(parts "") <(parts -gpl))"
[ -n "$only_gpl" ] || { echo "::error::the two builds have the same parts" >&2; exit 1; }
if [ "$check" = true ]; then
  diff docs/gpl-only-parts.txt <(printf '%s\n' "$only_gpl") || { echo "::error::docs/gpl-only-parts.txt is out of date" >&2; exit 1; }
  echo "docs/gpl-only-parts.txt matches the $abi builds"
else
  printf '%s\n' "$only_gpl"
fi
