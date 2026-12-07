package io.github.yuroyami.libmpv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Each catalog key carries only the capabilities mpv gives it (#85). */
class MpvKeyKindsTest {

    @Test
    fun aReadOnlyKeyCannotBeWritten() {
        val key: Any = MpvProperties.TrackList
        assertTrue(key is MpvReadable<*>)
        assertFalse(key is MpvWritable<*>)
    }

    @Test
    fun aRuntimePropertyIsWritableButNotAnOption() {
        val key: Any = MpvProperties.TimePos
        assertTrue(key is MpvReadable<*> && key is MpvWritable<*>)
        assertFalse(key is MpvOption<*>)
    }

    @Test
    fun aWriteOnlyOptionCannotBeRead() {
        val key: Any = MpvProperties.Profile
        assertTrue(key is MpvOption<*>)
        assertFalse(key is MpvReadable<*>)
    }

    @Test
    fun anOptionIsReadableWritableAndAnOption() {
        val key: Any = MpvProperties.Pause
        assertTrue(key is MpvReadable<*> && key is MpvOption<*>)
    }

    @Test
    fun theCatalogHasEveryKind() {
        val kinds = MpvProperties.all.groupingBy { it::class.simpleName!!.let { n -> if (it is MpvProperty<*>) "MpvProperty" else n } }.eachCount()
        assertEquals(setOf("MpvProperty", "MpvReadOnlyProperty", "MpvRuntimeProperty", "MpvWriteOnlyProperty"), kinds.keys)
        assertEquals(1, kinds["MpvWriteOnlyProperty"])
    }

    @Test
    fun aFormatErrorNamesTheKey() {
        val e = runCatching { MpvProperties.Duration.decode(MpvNode.Str("x")) }.exceptionOrNull()
        assertTrue(e is IllegalArgumentException && e.message!!.startsWith("duration: expected Double"), "$e")
    }
}
