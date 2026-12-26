#!/bin/bash
# Prints the BUILD-INFO.txt of one platform. Run it from the root of the repository, with depinfo.sh loaded.
write_build_info () {
  local platform=$1 deps dep ver_key commit triple
  echo "libmpv-kmp=$(sed -n 's/^    version:[[:space:]]*//p' library.module-template.yaml | tr -d '[:space:]')"
  echo "platform=$platform"
  echo "licence=LGPL-3.0-or-later"
  deps=(mpv ffmpeg libass libplacebo dav1d mbedtls harfbuzz freetype2 fribidi unibreak lua libxml2)
  [[ "$platform" == linux-* ]] && deps+=(fontconfig alsa)
  [ "$platform" == windows-x64 ] && deps+=(zlib)
  for dep in "${deps[@]}"; do
    ver_key="v_${dep/freetype2/freetype}"
    commit="$(cat "buildscripts/deps/$dep/.libmpv-kmp-commit" 2>/dev/null || echo unknown)"
    echo "$dep=${!ver_key} $commit"
  done
  # alsa-lib reads its configuration and plugins from these system folders at run time.
  if [[ "$platform" == linux-* ]]; then
    triple=$([ "$platform" == linux-x64 ] && echo x86_64-linux-gnu || echo aarch64-linux-gnu)
    echo "alsa-configdir=/usr/share/alsa"
    echo "alsa-plugindir=/usr/lib/$triple/alsa-lib"
  fi
}
