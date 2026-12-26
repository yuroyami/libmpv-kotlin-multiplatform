package io.github.yuroyami.libmpv

import kotlinx.cinterop.UShortVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.wcstr
import platform.posix._waccess
import platform.posix._wfopen
import platform.posix._wremove
import platform.posix._wrename
import platform.posix.fclose
import platform.posix.fwrite
import platform.posix.getpid
import platform.windows.GetTempPathW
import platform.windows.MAX_PATH

/** The temporary folder of the user, inside the user's profile, with a backslash at the end. */
internal fun temporaryFolder(): String? = memScoped {
    val buffer = allocArray<UShortVar>(MAX_PATH + 1)
    if (GetTempPathW((MAX_PATH + 1).toUInt(), buffer) == 0u) null else buffer.toKString()
}

/**
 * Mozilla's CA list in the temporary folder of the user, which no other user can write to. Null when the file cannot be
 * written; the core then fails every certificate check.
 */
internal actual val caFile: String? by lazy {
    val folder = temporaryFolder() ?: return@lazy null
    val path = folder + "libmpv-kmp-ca-" + MozillaCaBundle.DATE.filter { it.isLetterOrDigit() } + ".pem"
    if (_waccess(path.wcstr, 0) == 0) return@lazy path
    // Another process can write the same file at the same time, so a rename finishes it.
    val partial = "$path.${getpid()}.partial"
    val bytes = MozillaCaBundle.PEM.encodeToByteArray()
    val file = _wfopen(partial.wcstr, "wb".wcstr)
    if (file == null) {
        logError("cannot write $partial", IllegalStateException("no CA file for https"))
        return@lazy null
    }
    val written = bytes.usePinned { fwrite(it.addressOf(0), 1u, bytes.size.toULong(), file) }
    fclose(file)
    if (written != bytes.size.toULong() || _wrename(partial.wcstr, path.wcstr) != 0) {
        _wremove(partial.wcstr)
        if (_waccess(path.wcstr, 0) != 0) {
            logError("cannot write $path", IllegalStateException("no CA file for https"))
            return@lazy null
        }
    }
    path
}
