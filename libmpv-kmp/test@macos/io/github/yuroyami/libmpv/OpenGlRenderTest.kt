package io.github.yuroyami.libmpv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.TimeSource
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.allocPointerTo
import kotlinx.cinterop.cValuesOf
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.OpenGLCommon.CGLChoosePixelFormat
import platform.OpenGLCommon.CGLContextObj
import platform.OpenGLCommon.CGLContextObjVar
import platform.OpenGLCommon.CGLCreateContext
import platform.OpenGLCommon.CGLDestroyContext
import platform.OpenGLCommon.CGLDestroyPixelFormat
import platform.OpenGLCommon.CGLPixelFormatObjVar
import platform.OpenGLCommon.CGLSetCurrentContext
import platform.OpenGL3.GL_COLOR_ATTACHMENT0
import platform.OpenGL3.GL_FRAMEBUFFER
import platform.OpenGL3.GL_RENDERBUFFER
import platform.OpenGL3.GL_RGBA
import platform.OpenGL3.GL_RGBA8
import platform.OpenGL3.GL_UNSIGNED_BYTE
import platform.OpenGL3.glBindFramebuffer
import platform.OpenGL3.glBindRenderbuffer
import platform.OpenGL3.glFramebufferRenderbuffer
import platform.OpenGL3.glGenFramebuffers
import platform.OpenGL3.glGenRenderbuffers
import platform.OpenGL3.glIsFramebuffer
import platform.OpenGL3.glReadPixels
import platform.OpenGL3.glRenderbufferStorage

/** A real core draws a colour clip into a framebuffer of an OpenGL context that has no window. */
class OpenGlRenderTest {
    /** Null on a virtual machine without OpenGL, such as the macOS runner of CI can be. */
    private fun newContext(): CGLContextObj? = memScoped {
        val format = alloc<CGLPixelFormatObjVar>()
        // 99 is kCGLPFAOpenGLProfile, 0x3200 the 3.2 core profile.
        CGLChoosePixelFormat(cValuesOf(99u, 0x3200u, 0u), format.ptr, alloc<IntVar>().ptr)
        val context = alloc<CGLContextObjVar>()
        val pixelFormat = format.value ?: return@memScoped null
        CGLCreateContext(pixelFormat, null, context.ptr)
        CGLDestroyPixelFormat(pixelFormat)
        context.value
    }

    private fun newFramebuffer(): Int = memScoped {
        val names = alloc<UIntVar>()
        glGenRenderbuffers(1, names.ptr)
        val colour = names.value
        glBindRenderbuffer(GL_RENDERBUFFER.toUInt(), colour)
        glRenderbufferStorage(GL_RENDERBUFFER.toUInt(), GL_RGBA8.toUInt(), 64, 48)
        glGenFramebuffers(1, names.ptr)
        glBindFramebuffer(GL_FRAMEBUFFER.toUInt(), names.value)
        glFramebufferRenderbuffer(GL_FRAMEBUFFER.toUInt(), GL_COLOR_ATTACHMENT0.toUInt(), GL_RENDERBUFFER.toUInt(), colour)
        names.value.toInt()
    }

    private fun centre(framebuffer: Int): Int = memScoped {
        val rgba = allocArray<UByteVar>(4)
        glBindFramebuffer(GL_FRAMEBUFFER.toUInt(), framebuffer.toUInt())
        glReadPixels(32, 24, 1, 1, GL_RGBA.toUInt(), GL_UNSIGNED_BYTE.toUInt(), rgba)
        (0xFF shl 24) or (rgba[0].toInt() shl 16) or (rgba[1].toInt() shl 8) or rgba[2].toInt()
    }

    private fun renderTheColour(context: MpvRenderContext, framebuffer: Int) {
        val start = TimeSource.Monotonic.markNow()
        var last = 0
        while (start.elapsedNow().inWholeSeconds < 20) {
            if (!context.waitForFrame(timeoutMillis = 100)) continue
            context.renderToFramebuffer(framebuffer, 64, 48).getOrThrow()
            context.reportSwap()
            last = centre(framebuffer)
            if (ColourClip.near(ColourClip.ARGB, last)) return
        }
        fail("no frame of the clip's colour; the last centre pixel was ${last.toUInt().toString(16)}")
    }

    private fun start(): Mpv = createTestCore().apply {
        setOption("ao", "null").getOrThrow()
        setOption("loop-file", "inf").getOrThrow()
        initialize().getOrThrow()
        command(MpvCommand.of("loadfile", writeTestFile("colour-gl.y4m", ColourClip.bytes(frames = 10, fps = 25)))).getOrThrow()
    }

    @Test
    fun aFrameArrivesInAFramebufferAndASecondContextStillGetsVideo() {
        val gl = newContext() ?: return println("skipped: no OpenGL on this Mac")
        CGLSetCurrentContext(gl)
        val mpv = start()
        try {
            val framebuffer = newFramebuffer()
            repeat(2) {
                MpvRenderContext.createOpenGl(mpv).use { context -> renderTheColour(context, framebuffer) }
                assertEquals("null", mpv.getString("vo"))
                assertNotNull(mpv[MpvProperties.CurrentTrackVideo].getOrNull(), "closing the render context dropped the video track")
            }
        } finally {
            mpv.close()
            CGLSetCurrentContext(null)
            CGLDestroyContext(gl)
        }
    }

    @Test
    fun withoutTheContextNothingDrawsAndACloseTouchesNoOtherContext() {
        val gl = newContext() ?: return println("skipped: no OpenGL on this Mac")
        val other = assertNotNull(newContext())
        val mpv = start()
        CGLSetCurrentContext(null)
        assertEquals(MpvError.UNSUPPORTED, assertFailsWith<MpvException> { MpvRenderContext.createOpenGl(mpv) }.error)

        CGLSetCurrentContext(gl)
        val context = MpvRenderContext.createOpenGl(mpv)
        renderTheColour(context, newFramebuffer())

        CGLSetCurrentContext(other)
        val framebuffers = List(20) { newFramebuffer() }
        assertEquals(MpvError.UNSUPPORTED, (context.renderToFramebuffer(framebuffers.first(), 64, 48) as MpvResult.Fail).error)
        // The core closes the render context while the context of another renderer is current.
        mpv.close()
        assertTrue(context.isClosed)
        assertTrue(framebuffers.all { glIsFramebuffer(it.toUInt()).toInt() != 0 }, "the close deleted a framebuffer of another context")

        CGLSetCurrentContext(null)
        CGLDestroyContext(other)
        CGLDestroyContext(gl)
    }
}
