package io.github.yuroyami.libmpv.buildplugins.desktopnatives

import org.jetbrains.amper.plugins.Configurable

@Configurable
interface DesktopNativesSettings {
    /** The platform of the library: `macos-arm64`, `linux-x64`, `linux-arm64` or `windows-x64`. */
    val platform: String

    /** Where Homebrew lives. On macOS without a static tree, the JNI library links Homebrew's mpv (dev mode). */
    val homebrewPrefix: String get() = "/opt/homebrew"

    /** The Kotlin/Native version whose clang and sysroots the Linux links use. Keep it equal to `settings.kotlin.version`. */
    val kotlinVersion: String get() = "2.5.0"
}
