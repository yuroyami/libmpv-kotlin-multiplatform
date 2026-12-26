package io.github.yuroyami.libmpv.buildplugins.mpvnatives

import io.github.yuroyami.libmpv.buildtools.mpvHeaderDifferences
import org.jetbrains.amper.plugins.ExecutionAvoidance
import org.jetbrains.amper.plugins.Input
import org.jetbrains.amper.plugins.TaskAction
import java.nio.file.Path

private fun log(message: String) = println("[libmpv-kotlin-multiplatform] $message")

/** Fails when the vendored mpv headers differ from the mpv checkout. Passes without a checkout. */
@TaskAction(ExecutionAvoidance.Disabled)
fun checkMpvHeaders(@Input vendored: Path, @Input(inferTaskDependency = false) checkout: Path) {
    if (!checkout.toFile().isDirectory) {
        log("no mpv checkout at $checkout, so the vendored headers are not compared")
        return
    }
    val different = mpvHeaderDifferences(vendored.toFile(), checkout.toFile())
    check(different.isEmpty()) { "These vendored mpv headers differ from $checkout: ${different.joinToString()}. Copy them again." }
    log("the vendored mpv headers match $checkout")
}
