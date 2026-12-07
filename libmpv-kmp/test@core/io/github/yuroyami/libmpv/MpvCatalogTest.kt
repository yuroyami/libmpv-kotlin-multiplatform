package io.github.yuroyami.libmpv

import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/**
 * The catalog against the real mpv: every name exists, every choice value is one mpv accepts. The catalog
 * describes the pinned mpv, so against another version (Homebrew's, in dev mode) the tests skip themselves.
 */
class MpvCatalogTest {

    private fun start(): Mpv = createTestCore().apply {
        setOption("vo", "null").getOrThrow(); setOption("ao", "null").getOrThrow(); setOption("idle", "yes").getOrThrow()
        initialize().getOrThrow()
    }

    /** A started core when it is the pinned mpv, or null after it printed why the test skips. */
    private fun startPinned(): Mpv? {
        val mpv = start()
        val found = mpv.getString("mpv-version").orEmpty()
        if (BuildInfo.MPV in found) return mpv
        mpv.close()
        println("skipped: $found is not the pinned mpv ${BuildInfo.MPV}")
        return null
    }

    @Test
    fun everyPropertyExists() {
        val mpv = startPinned() ?: return
        try {
            val known = mpv[MpvProperties.PropertyList].getOrThrow().toSet()
            val expected = when {
                testRunsOnAndroid -> emptySet()
                testCoreHasLua -> CatalogAvailability.notInStaticTrees
                else -> CatalogAvailability.notInStaticTrees + CatalogAvailability.withoutLua
            }
            val missing = MpvProperties.all.map { it.name.substringBefore('/') }.filter { it !in known && it !in expected }
            assertTrue(missing.isEmpty(), "unknown to mpv ${mpv.getString("mpv-version")}: $missing")
        } finally { mpv.close() }
    }

    /**
     * A key is an option exactly when mpv has `option-info` for it, and only the write-only `profile` has no value
     * to read. mpv has no metadata that tells a writable runtime property from a read-only one; that split follows
     * the property handlers of mpv's `command.c`.
     */
    @Test
    fun everyKeyHasTheKindMpvGivesIt() {
        val mpv = startPinned() ?: return
        try {
            val known = mpv[MpvProperties.PropertyList].getOrThrow().toSet()
            val unavailable = CatalogAvailability.notInStaticTrees + CatalogAvailability.withoutLua
            val problems = MpvProperties.all.mapNotNull { key ->
                val base = key.name.substringBefore('/')
                if (base !in known && base in unavailable) return@mapNotNull null
                val isOption = mpv.getNode("option-info/$base") is MpvResult.Ok
                when {
                    isOption != (key is MpvOption<*>) -> "${key.name}: option-info ${if (isOption) "exists" else "is missing"}, the key is ${key::class.simpleName}"
                    (key is MpvReadable<*>) != (key.name != "profile") -> "${key.name}: readable is ${key is MpvReadable<*>}"
                    base !in known -> "${key.name}: not in property-list"
                    else -> null
                }
            }
            assertTrue(problems.isEmpty(), problems.joinToString("\n"))
        } finally { mpv.close() }
    }

    @Test
    fun everyCommandExists() {
        val mpv = startPinned() ?: return
        try {
            val known = mpv[MpvProperties.CommandList].getOrThrow().map { it.name }.toSet()
            val missing = MpvCommands.all.map { it.first }.filter { it !in known }
            assertTrue(missing.isEmpty(), "unknown commands: $missing")
        } finally { mpv.close() }
    }

    @Test
    fun everyChoiceValueIsAccepted() {
        val mpv = startPinned() ?: return
        try {
            val problems = mutableListOf<String>()
            var checked = 0
            for (property in MpvProperties.all.filterIsInstance<MpvProperty.Choice<*>>()) {
                val info = mpv[MpvProperties.optionInfo(property.name)].getOrNull()?.asMap() ?: continue
                val choices = info["choices"]?.asList()?.mapNotNull { it.asString() }?.toSet() ?: continue
                checked++
                for (value in property.values) if (value.mpvName !in choices) problems += "${property.name}: ${value.mpvName} not in $choices"
            }
            // cscale and dscale are typed Scaler? rather than Choice: they take every Scaler plus "" for inherit.
            for (name in listOf("cscale", "dscale")) {
                val info = mpv[MpvProperties.optionInfo(name)].getOrNull()?.asMap() ?: continue
                val choices = info["choices"]?.asList()?.mapNotNull { it.asString() }?.toSet() ?: continue
                checked++
                for (value in Scaler.entries.map { it.mpvName } + "") if (value !in choices) problems += "$name: '$value' not in $choices"
            }
            assertTrue(problems.isEmpty(), problems.joinToString("\n"))
            // Without this, an option-info that answers nothing would pass after checking nothing.
            assertTrue(checked >= 20, "only $checked choice properties could be checked")
        } finally { mpv.close() }
    }

    /** Every property reads back in the type the catalog gives it, with a file loaded. Unavailable is fine; a type mismatch is not. */
    @Test
    fun everyPropertyDecodesWhatMpvSends(): Unit = runBlocking {
        val mpv = startPinned() ?: return@runBlocking
        val wav = writeTestFile("catalog.wav", SilentWav.bytes(seconds = 2))
        try {
            val attached = CompletableDeferred<Unit>()
            val loaded = async { mpv.events.onSubscription { attached.complete(Unit) }.first { it == MpvEvent.FileLoaded } }
            attached.await()
            mpv.command(MpvCommands.loadFile(wav)).getOrThrow()
            withTimeout(20_000) { loaded.await() }
            val problems = MpvProperties.all.filterIsInstance<MpvReadable<*>>().mapNotNull { property ->
                val result = mpv[property]
                if (result is MpvResult.Fail && result.error == MpvError.PROPERTY_FORMAT) "${property.name}: ${result.detail}" else null
            }
            assertTrue(problems.isEmpty(), problems.joinToString("\n"))
        } finally { mpv.close() }
    }
}
