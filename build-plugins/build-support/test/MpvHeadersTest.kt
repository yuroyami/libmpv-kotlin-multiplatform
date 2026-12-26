package io.github.yuroyami.libmpv.buildtools

import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class MpvHeadersTest {
    private val names = listOf("client.h", "stream_cb.h", "render.h", "render_gl.h")

    @Test
    fun theRenderHeaderIsComparedWithTheCheckout() {
        val root = createTempDirectory().toFile()
        val vendored = root.resolve("include").apply { resolve("mpv").mkdirs() }
        val checkout = root.resolve("checkout").apply { mkdirs() }
        names.forEach { name ->
            vendored.resolve("mpv/$name").writeText("same $name")
            checkout.resolve(name).writeText("same $name")
        }
        assertEquals(emptyList(), mpvHeaderDifferences(vendored, checkout))

        checkout.resolve("render.h").writeText("a newer render.h")
        assertEquals(listOf("render.h"), mpvHeaderDifferences(vendored, checkout))

        vendored.resolve("mpv/render.h").delete()
        assertEquals(listOf("render.h"), mpvHeaderDifferences(vendored, checkout))
    }
}
