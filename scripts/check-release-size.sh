#!/usr/bin/env bash
# Prints the size of every file of a local publication and of the whole deployment, and fails above the limit of
# the Central Portal.
#
#   scripts/check-release-size.sh ~/.m2/repository/io/github/yuroyami 0.4.0 libmpv-kmp-native libmpv-kmp ...
set -euo pipefail

# The Portal takes one archive of up to 1 GB per deployment:
# https://central.sonatype.org/publish/publish-portal-upload/
# It also counts the size, files and releases of each month per organisation. Those thresholds change, and only the
# Usage Center of the Portal shows them.
limit_bytes="${LIBMPV_KMP_RELEASE_LIMIT:-1000000000}"

repo="${1:?the folder of the group in a local Maven repository}"
version="${2:?the version}"
shift 2
[ $# -gt 0 ] || { echo "Name at least one module" >&2; exit 2; }

list="$(mktemp)"
trap 'rm -f "$list"' EXIT
for module in "$@"; do
  # The root module, and one folder per platform: libmpv-kmp, libmpv-kmp-jvm, libmpv-kmp-iosarm64.
  found=0
  for folder in "$repo/$module/$version" "$repo/$module"-{jvm,android,macosarm64,iosarm64,iossimulatorarm64}"/$version"; do
    [ -d "$folder" ] || continue
    found=1
    find "$folder" -type f ! -name 'maven-metadata*' -exec wc -c {} + | awk '$2 != "total"' >> "$list"
  done
  [ "$found" = 1 ] || { echo "$repo has no $module $version" >&2; exit 1; }
done

sort -u "$list" | sort -rn | awk -v limit="$limit_bytes" -v root="$repo/" '
  { size = $1; $1 = ""; sub(/^ /, ""); sub(root, ""); total += size; count++; printf "%9.2f MB  %s\n", size / 1e6, $0 }
  END {
    printf "%9.2f MB  in %d files, limit %.0f MB\n", total / 1e6, count, limit / 1e6
    if (total > limit) { print "The deployment is larger than the Central Portal takes." > "/dev/stderr"; exit 1 }
  }'
