package io.github.yuroyami.libmpv.buildplugins.androidnatives

import org.jetbrains.amper.plugins.Configurable
import java.nio.file.Path

@Configurable
interface AndroidNativesSettings {
    /** The folder with one subfolder per ABI, relative to the project root. buildscripts/ and fetch-natives.sh write it. */
    val nativeLibsDir: String

    /** The file names that every ABI folder must hold. */
    val files: List<String>

    /** The minSdk of the AAR that loads the libraries. A library linked for a higher API fails the check. */
    val minApi: Int

    /** The file in [files] that must export the JNI functions of [jniSources], or null for no such check. */
    val jniLib: String? get() = null

    /**
     * Kotlin files, relative to the module, whose `external fun` declarations [jniLib] must export. A
     * renamed package or class, or a function that the C side lacks, then fails the check instead of a device.
     */
    val jniSources: List<Path> get() = emptyList()

    /** A text that libc++_shared.so must contain, or null for no such check. */
    val libcxxMarker: String?

    /** `LGPL` or `GPL`: the licence that FFmpeg and mpv must be built under. Null for a module that holds neither. */
    val licence: String? get() = null
}
