package io.github.yuroyami.libmpv

import kotlin.jvm.JvmInline

internal fun mismatch(expected: String, node: MpvNode): Nothing =
    throw IllegalArgumentException("expected $expected, mpv answered ${node::class.simpleName}($node)")

/** mpv's string lists: an array of strings, or one comma-separated string. */
public object StringListCodec : MpvCodec<List<String>> {
    override fun encode(value: List<String>): MpvNode = MpvNode.Arr(value.map { MpvNode.Str(it) })
    override fun decode(node: MpvNode): List<String> = when (node) {
        is MpvNode.Arr -> node.values.map { it.asString() ?: mismatch("a list of strings", node) }
        is MpvNode.Str -> if (node.value.isEmpty()) emptyList() else node.value.split(',')
        MpvNode.None -> emptyList()
        else -> mismatch("a list of strings", node)
    }
}

/** mpv's key-value lists: a map of strings, or one `k=v,k=v` string. */
public object StringMapCodec : MpvCodec<Map<String, String>> {
    override fun encode(value: Map<String, String>): MpvNode = MpvNode.Dict(value.mapValues { MpvNode.Str(it.value) })
    override fun decode(node: MpvNode): Map<String, String> = when (node) {
        is MpvNode.Dict -> node.values.mapValues { (k, v) -> v.asString() ?: mismatch("string values in $k", node) }
        is MpvNode.Str -> if (node.value.isEmpty()) emptyMap() else node.value.split(',').associate { it.substringBefore('=') to it.substringAfter('=', "") }
        MpvNode.None -> emptyMap()
        else -> mismatch("a map of strings", node)
    }
}

/**
 * The names in an object settings list, which is how mpv sends vo, ao, af, vf, gpu-api and
 * gpu-context: an array of maps with a `name`. A list of strings or one comma-separated string
 * reads the same way. Null for any other shape.
 */
internal fun settingsNames(node: MpvNode): List<String>? = when (node) {
    is MpvNode.Arr -> node.values.map { entry -> entry.asMap()?.get("name")?.asString() ?: entry.asString() ?: return null }
    is MpvNode.Str -> if (node.value.isEmpty()) emptyList() else node.value.split(',')
    MpvNode.None -> emptyList()
    else -> null
}

/** A settings list as its names, comma-separated, which is also how it is written. Parameters are not kept. */
public object SettingsNamesCodec : MpvCodec<String> {
    override fun encode(value: String): MpvNode = MpvNode.Str(value)
    override fun decode(node: MpvNode): String = settingsNames(node)?.joinToString(",") ?: mismatch("a list of names", node)
}

/** `gpu-api`, a settings list, read as its first entry. An empty list is [GpuApi.Auto]. */
internal object GpuApiCodec : MpvCodec<GpuApi> {
    override fun encode(value: GpuApi): MpvNode = MpvNode.Str(value.mpvName)
    override fun decode(node: MpvNode): GpuApi {
        val name = (settingsNames(node) ?: mismatch("a gpu-api name", node)).firstOrNull() ?: return GpuApi.Auto
        return GpuApi.entries.firstOrNull { it.mpvName == name } ?: mismatch("a gpu-api name", node)
    }
}

/**
 * `cscale` and `dscale`: a [Scaler], or null for "the same as `scale`". mpv takes that as the empty
 * string but reads it back as the number 0, because `choice_get` in m_option.c parses "" as a number.
 */
internal object InheritableScalerCodec : MpvCodec<Scaler?> {
    override fun encode(value: Scaler?): MpvNode = MpvNode.Str(value?.mpvName.orEmpty())
    override fun decode(node: MpvNode): Scaler? {
        if (node is MpvNode.Int64 && node.value == 0L) return null
        val name = node.asString() ?: mismatch("a scaler name", node)
        if (name.isEmpty()) return null
        return Scaler.entries.firstOrNull { it.mpvName == name } ?: mismatch("a scaler name", node)
    }
}

/** A float option that can be `default` (NaN inside mpv), such as `tone-mapping-param`. Null means `default`. */
internal object DefaultableDoubleCodec : MpvCodec<Double?> {
    override fun encode(value: Double?): MpvNode = if (value == null) MpvNode.Str("default") else MpvNode.Dbl(value)
    override fun decode(node: MpvNode): Double? =
        if ((node as? MpvNode.Str)?.value == "default") null else node.asDouble() ?: mismatch("a number or default", node)
}

/** `aid`, `vid`, `sid`, `secondary-sid`: a track id, `no`, or `auto`. */
public sealed interface TrackSelection {
    /**
     * The track with this [id]. Ids start at 1 for each kind of track.
     *
     * @property id The id of the track, as in [MpvTrack.id].
     */
    public data class Id(val id: Int) : TrackSelection
    /** No track. */
    public data object No : TrackSelection
    /** The track that mpv picks. */
    public data object Auto : TrackSelection

    /** Converts to and from the value of mpv. */
    public object Codec : MpvCodec<TrackSelection> {
        override fun encode(value: TrackSelection): MpvNode = when (value) {
            is Id -> MpvNode.Int64(value.id.toLong())
            No -> MpvNode.Str("no")
            Auto -> MpvNode.Str("auto")
        }
        override fun decode(node: MpvNode): TrackSelection = when {
            node is MpvNode.Int64 -> Id(node.value.toInt())
            node is MpvNode.Flag && !node.value -> No
            node.asString() == "no" -> No
            node.asString() == "auto" -> Auto
            node.asString()?.toIntOrNull() != null -> Id(node.asString()!!.toInt())
            else -> mismatch("a track id, no, or auto", node)
        }
    }
}

/** `loop-file`, `loop-playlist`, `ab-loop-count`: `no`, `inf`, `force`, or a count. */
public sealed interface LoopCount {
    /** No loop. */
    public data object No : LoopCount
    /** Loops without end. */
    public data object Inf : LoopCount
    /** `loop-playlist` only: mpv's `force`. */
    public data object Force : LoopCount
    /**
     * Loops [count] times.
     *
     * @property count How many times to loop.
     */
    public data class Times(val count: Int) : LoopCount

    /** Converts to and from the value of mpv. */
    public object Codec : MpvCodec<LoopCount> {
        override fun encode(value: LoopCount): MpvNode = when (value) {
            No -> MpvNode.Str("no")
            Inf -> MpvNode.Str("inf")
            Force -> MpvNode.Str("force")
            is Times -> MpvNode.Int64(value.count.toLong())
        }
        override fun decode(node: MpvNode): LoopCount = when {
            node is MpvNode.Int64 -> Times(node.value.toInt())
            node is MpvNode.Flag -> if (node.value) Inf else No
            node.asString() == "no" -> No
            node.asString() == "inf" || node.asString() == "yes" -> Inf
            node.asString() == "force" -> Force
            node.asString()?.toIntOrNull() != null -> Times(node.asString()!!.toInt())
            else -> mismatch("no, inf, force, or a count", node)
        }
    }

    /** `ab-loop-count` takes `inf` or a count and has no `no`, so [No] is sent as zero loops. */
    public object AbLoopCodec : MpvCodec<LoopCount> {
        override fun encode(value: LoopCount): MpvNode = when (value) {
            No -> MpvNode.Int64(0)
            Force -> throw IllegalArgumentException("ab-loop-count has no force")
            else -> Codec.encode(value)
        }
        override fun decode(node: MpvNode): LoopCount = if (node.asLong() == 0L) No else Codec.decode(node)
    }
}

/**
 * `track-list` entries. Unknown keys are ignored; missing keys are null or false.
 *
 * @property id The id that `vid`, `aid` and `sid` take. It is unique among the tracks of the same [type].
 * @property type Video, audio or subtitles.
 * @property srcId The id of the track inside the file, when the format has one.
 * @property title The title in the file.
 * @property lang The language in the file.
 * @property isImage True for a video track that is a single picture.
 * @property isAlbumArt True for a picture inside an audio file, and for external cover art.
 * @property isDefault True when the file marks the track as default.
 * @property isForced True when the file marks the track as forced.
 * @property isDependent True when the file marks the track as dependent.
 * @property isVisualImpaired True when the file marks the track for people with a visual impairment.
 * @property isHearingImpaired True when the file marks the track for people with a hearing impairment.
 * @property isExternal True when the track comes from a file of its own, such as a subtitle file.
 * @property externalFilename The name of that file.
 * @property selected True while mpv decodes the track.
 * @property mainSelection The place of the track among the selected ones of its type: for subtitles, 0 is `sid` and 1 is `secondary-sid`. Null when it is not selected.
 * @property codec The codec, for example `h264`.
 * @property codecDesc The name of the codec for a reader.
 * @property codecProfile The profile of the codec, known once the track was decoded.
 * @property ffIndex The index of the stream in the FFmpeg tools. It can be wrong when mpv does not use the demuxer of FFmpeg.
 * @property decoder The short name of the decoder in use.
 * @property decoderDesc The name of the decoder in use, for a reader.
 * @property demuxWidth The video width that the container states. It can differ from the decoded one.
 * @property demuxHeight The video height that the container states. It can differ from the decoded one.
 * @property demuxChannelCount The number of audio channels that the container states.
 * @property demuxChannels The channel layout that the container states.
 * @property demuxSamplerate The sample rate that the container states, in Hz.
 * @property demuxFps The frame rate that the container states.
 * @property demuxBitrate The average bit rate, in bits per second.
 * @property demuxRotation The clockwise rotation that the container states, in degrees.
 * @property demuxPar The pixel aspect ratio.
 * @property formatName The pixel format of a video track, or the sample format of an audio track.
 * @property hlsBitrate The bit rate of the HLS stream.
 * @property programId The first program that the stream belongs to.
 * @property metadata The tags of the track.
 */
public data class MpvTrack(
    val id: Int, val type: TrackType, val srcId: Int?, val title: String?, val lang: String?,
    val isImage: Boolean, val isAlbumArt: Boolean, val isDefault: Boolean, val isForced: Boolean, val isDependent: Boolean,
    val isVisualImpaired: Boolean, val isHearingImpaired: Boolean, val isExternal: Boolean, val externalFilename: String?,
    val selected: Boolean, val mainSelection: Int?, val codec: String?, val codecDesc: String?, val codecProfile: String?,
    val ffIndex: Int?, val decoder: String?, val decoderDesc: String?, val demuxWidth: Int?, val demuxHeight: Int?,
    val demuxChannelCount: Int?, val demuxChannels: String?, val demuxSamplerate: Int?, val demuxFps: Double?,
    val demuxBitrate: Long?, val demuxRotation: Int?, val demuxPar: Double?, val formatName: String?,
    val hlsBitrate: Long?, val programId: Int?, val metadata: Map<String, String>,
) {
    /** Reads one entry of `track-list`. */
    public object Codec : MpvDecoder<MpvTrack> {
        override fun decode(node: MpvNode): MpvTrack {
            val m = node.asMap() ?: mismatch("a track map", node)
            fun s(k: String) = m[k]?.asString()
            fun i(k: String) = m[k]?.asLong()?.toInt()
            fun l(k: String) = m[k]?.asLong()
            fun d(k: String) = m[k]?.asDouble()
            fun b(k: String) = m[k]?.asBoolean() ?: false
            return MpvTrack(
                id = i("id") ?: mismatch("a track with an id", node),
                type = TrackType.entries.firstOrNull { it.mpvName == s("type") } ?: mismatch("a track type", node),
                srcId = i("src-id"), title = s("title"), lang = s("lang"),
                isImage = b("image"), isAlbumArt = b("albumart"), isDefault = b("default"), isForced = b("forced"), isDependent = b("dependent"),
                isVisualImpaired = b("visual-impaired"), isHearingImpaired = b("hearing-impaired"), isExternal = b("external"), externalFilename = s("external-filename"),
                selected = b("selected"), mainSelection = i("main-selection"), codec = s("codec"), codecDesc = s("codec-desc"), codecProfile = s("codec-profile"),
                ffIndex = i("ff-index"), decoder = s("decoder"), decoderDesc = s("decoder-desc"), demuxWidth = i("demux-w"), demuxHeight = i("demux-h"),
                demuxChannelCount = i("demux-channel-count"), demuxChannels = s("demux-channels"), demuxSamplerate = i("demux-samplerate"), demuxFps = d("demux-fps"),
                demuxBitrate = l("demux-bitrate"), demuxRotation = i("demux-rotation"), demuxPar = d("demux-par"), formatName = s("format-name"),
                hlsBitrate = l("hls-bitrate"), programId = i("program-id"),
                metadata = m["metadata"]?.let { StringMapCodec.decode(it) }.orEmpty(),
            )
        }
    }

    /** Reads the whole `track-list`. */
    public object ListCodec : MpvDecoder<List<MpvTrack>> {
        override fun decode(node: MpvNode): List<MpvTrack> = (node.asList() ?: mismatch("a track list", node)).map(Codec::decode)
    }
}

/** Which edition of a file to play. */
public sealed interface EditionSelection {
    /**
     * The edition with this [index], from 0.
     *
     * @property index The number of the edition. The first one is 0.
     */
    public data class Index(val index: Int) : EditionSelection
    /** The edition that mpv picks. */
    public data object Auto : EditionSelection

    /** Converts to and from the value of mpv. */
    public object Codec : MpvCodec<EditionSelection> {
        override fun encode(value: EditionSelection): MpvNode = when (value) {
            is Index -> MpvNode.Int64(value.index.toLong())
            Auto -> MpvNode.Str("auto")
        }

        override fun decode(node: MpvNode): EditionSelection = when {
            node.asString() == "auto" -> Auto
            node.asLong() != null -> Index(node.asLong()!!.toInt())
            else -> mismatch("an edition index or auto", node)
        }
    }
}

/** One end of the A-B loop: a position, or off. */
public sealed interface AbLoopPoint {
    /** No loop point. */
    public data object No : AbLoopPoint
    /**
     * The loop point at [seconds].
     *
     * @property seconds The position in seconds.
     */
    public data class At(val seconds: Double) : AbLoopPoint

    /** Converts to and from the value of mpv. */
    public object Codec : MpvCodec<AbLoopPoint> {
        override fun encode(value: AbLoopPoint): MpvNode = when (value) {
            No -> MpvNode.Str("no")
            is At -> MpvNode.Dbl(value.seconds)
        }

        override fun decode(node: MpvNode): AbLoopPoint = when {
            node.asString() == "no" -> No
            node.asDouble() != null -> At(node.asDouble()!!)
            else -> mismatch("a loop point or no", node)
        }
    }
}

/**
 * What `video-aspect-override` holds: the file's own ratio (`no`), a number, or a written ratio such
 * as `16:9`. To ignore the aspect ratio, set `video-aspect-method` to [AspectMethod.Ignore].
 */
public sealed interface AspectOverride {
    /** The ratio of the file. */
    public data object Original : AspectOverride

    /** Square pixels, mpv's deprecated `0`. */
    @Deprecated("mpv 0.41 deprecates video-aspect-override=0. Set MpvProperties.VideoAspectMethod to AspectMethod.Ignore.")
    public data object Disabled : AspectOverride
    /**
     * A ratio as a number, such as 1.78.
     *
     * @property value Width divided by height.
     */
    public data class Ratio(val value: Double) : AspectOverride
    /**
     * A ratio as it is written, such as `16:9`.
     *
     * @property text The ratio as mpv writes it, for example `16:9`.
     */
    public data class Named(val text: String) : AspectOverride

    /** Converts to and from the value of mpv. */
    @Suppress("DEPRECATION")
    public object Codec : MpvCodec<AspectOverride> {
        override fun encode(value: AspectOverride): MpvNode = when (value) {
            Original -> MpvNode.Str("no")
            Disabled -> MpvNode.Dbl(0.0)
            is Ratio -> MpvNode.Dbl(value.value)
            is Named -> MpvNode.Str(value.text)
        }

        override fun decode(node: MpvNode): AspectOverride {
            if ((node as? MpvNode.Str)?.value == "no") return Original
            node.asDouble()?.let { d ->
                return when {
                    d < 0.0 -> Original
                    d == 0.0 -> Disabled
                    else -> Ratio(d)
                }
            }
            return Named(node.asString() ?: mismatch("an aspect override", node))
        }
    }
}

/** `video-rotate`: a clockwise angle, or `no` for no rotation at all. */
public sealed interface VideoRotation {
    /**
     * Turns the video by [value] degrees, on top of the rotation that the file asks for.
     *
     * @property value The clockwise angle, from 0 to 359.
     */
    public data class Degrees(val value: Int) : VideoRotation
    /** No rotation, also when the file asks for one. */
    public data object No : VideoRotation

    /** Converts to and from the value of mpv. */
    public object Codec : MpvCodec<VideoRotation> {
        override fun encode(value: VideoRotation): MpvNode = when (value) {
            is Degrees -> MpvNode.Int64(value.value.toLong())
            No -> MpvNode.Str("no")
        }

        override fun decode(node: MpvNode): VideoRotation {
            // mpv answers "no" as a flag, which would also read as the number 0.
            if (node.asString() == "no") return No
            val v = node.asLong() ?: mismatch("a rotation or no", node)
            return if (v < 0) No else Degrees(v.toInt())
        }
    }
}

/**
 * The `hwdec` value. Any string mpv accepts is allowed, so a new decoder needs no library
 * release; the constants are the ones that matter on Android.
 *
 * @property value The text that mpv takes.
 */
@JvmInline
public value class HwdecMode(public val value: String) {
    /** The common values. */
    public companion object {
        /** Decodes on the CPU. */
        public val No: HwdecMode = HwdecMode("no")
        /** Tries every hardware decoder that mpv trusts. */
        public val Auto: HwdecMode = HwdecMode("auto")
        /** The same as [Auto] in current mpv versions. */
        public val AutoSafe: HwdecMode = HwdecMode("auto-safe")
        /** As [Auto], but only decoders that copy each frame back into system memory. */
        public val AutoCopy: HwdecMode = HwdecMode("auto-copy")
        /** Android's MediaCodec, with frames that stay on the GPU. */
        public val Mediacodec: HwdecMode = HwdecMode("mediacodec")
        /** Android's MediaCodec, with each frame copied into system memory. */
        public val MediacodecCopy: HwdecMode = HwdecMode("mediacodec-copy")
    }

    /** mpv sends `hwdec` as a list of names; they read back comma-separated, the way they are written. */
    public object Codec : MpvCodec<HwdecMode> {
        override fun encode(value: HwdecMode): MpvNode = MpvNode.Str(value.value)
        override fun decode(node: MpvNode): HwdecMode =
            HwdecMode(settingsNames(node)?.joinToString(",") ?: mismatch("a hwdec name", node))
    }
}

/**
 * The `vo` value. Open for the same reason as [HwdecMode].
 *
 * @property value The text that mpv takes.
 */
@JvmInline
public value class VideoOutput(public val value: String) {
    /** The outputs that this library uses. */
    public companion object {
        /** The GPU renderer. */
        public val Gpu: VideoOutput = VideoOutput("gpu")
        /** The newer GPU renderer, built on libplacebo. */
        public val GpuNext: VideoOutput = VideoOutput("gpu-next")
        /** Draws through the render API into something the app owns. `MpvRenderContext` and `MpvCanvas` set it. */
        public val Libmpv: VideoOutput = VideoOutput("libmpv")
        /** Shows no video. */
        public val Null: VideoOutput = VideoOutput("null")
        /** Lets Android's MediaCodec draw straight into the surface, with no subtitles and no filters. */
        public val MediacodecEmbed: VideoOutput = VideoOutput("mediacodec_embed")
    }

    /** mpv sends `vo` as a settings list; the names read back comma-separated, the way they are written. */
    public object Codec : MpvCodec<VideoOutput> {
        override fun encode(value: VideoOutput): MpvNode = MpvNode.Str(value.value)
        override fun decode(node: MpvNode): VideoOutput =
            VideoOutput(settingsNames(node)?.joinToString(",") ?: mismatch("a vo name", node))
    }
}

/** A position in the playlist, or one of mpv's two words for one. */
public sealed interface PlaylistIndex {
    /**
     * The entry at this [index], from 0.
     *
     * @property index The place in the playlist. The first entry is 0.
     */
    public data class At(val index: Int) : PlaylistIndex
    /** The entry that plays. */
    public data object Current : PlaylistIndex
    /** No entry. */
    public data object None : PlaylistIndex

    /** Converts to and from the value of mpv. */
    public object Codec : MpvCodec<PlaylistIndex> {
        override fun encode(value: PlaylistIndex): MpvNode = when (value) {
            is At -> MpvNode.Int64(value.index.toLong())
            Current -> MpvNode.Str("current")
            None -> MpvNode.Str("none")
        }

        override fun decode(node: MpvNode): PlaylistIndex = when (node.asString()) {
            "current" -> Current
            "none" -> None
            else -> At((node.asLong() ?: mismatch("a playlist index", node)).toInt())
        }
    }
}

/**
 * One entry of `chapter-list`.
 *
 * @property title The title, when the file has one.
 * @property timeSeconds The start of the chapter, in seconds.
 */
public data class MpvChapter(val title: String?, val timeSeconds: Double) {
    /** Converts one entry of `chapter-list`. */
    public object Codec : MpvCodec<MpvChapter> {
        override fun encode(value: MpvChapter): MpvNode = MpvNode.Dict(
            buildMap {
                value.title?.let { put("title", MpvNode.Str(it)) }
                put("time", MpvNode.Dbl(value.timeSeconds))
            },
        )

        override fun decode(node: MpvNode): MpvChapter {
            val m = node.asMap() ?: mismatch("a chapter", node)
            return MpvChapter(m["title"]?.asString(), m["time"]?.asDouble() ?: 0.0)
        }
    }

    /** Converts the whole `chapter-list`. */
    public object ListCodec : MpvCodec<List<MpvChapter>> {
        override fun encode(value: List<MpvChapter>): MpvNode = MpvNode.Arr(value.map(Codec::encode))
        override fun decode(node: MpvNode): List<MpvChapter> =
            (node.asList() ?: mismatch("a chapter list", node)).map(Codec::decode)
    }
}

/**
 * One entry of `playlist`.
 *
 * @property filename The path or the URL.
 * @property title The title, when mpv knows one.
 * @property id The id of the entry, which stays the same for the life of the core. [MpvEvent.StartFile] and [MpvEvent.EndFile] carry it.
 * @property current True for the entry that mpv has selected.
 * @property playing True for the entry that is playing.
 * @property playlistPath The playlist that this entry came from.
 */
public data class MpvPlaylistEntry(
    val filename: String,
    val title: String?,
    val id: Long,
    val current: Boolean,
    val playing: Boolean,
    val playlistPath: String?,
) {
    /** Converts one entry of `playlist`. */
    public object Codec : MpvCodec<MpvPlaylistEntry> {
        override fun encode(value: MpvPlaylistEntry): MpvNode =
            MpvNode.Dict(mapOf("filename" to MpvNode.Str(value.filename)))

        override fun decode(node: MpvNode): MpvPlaylistEntry {
            val m = node.asMap() ?: mismatch("a playlist entry", node)
            return MpvPlaylistEntry(
                filename = m["filename"]?.asString() ?: mismatch("a playlist entry with a filename", node),
                title = m["title"]?.asString(),
                id = m["id"]?.asLong() ?: 0L,
                current = m["current"]?.asBoolean() ?: false,
                playing = m["playing"]?.asBoolean() ?: false,
                playlistPath = m["playlist-path"]?.asString(),
            )
        }
    }

    /** Converts the whole `playlist`. */
    public object ListCodec : MpvCodec<List<MpvPlaylistEntry>> {
        override fun encode(value: List<MpvPlaylistEntry>): MpvNode = MpvNode.Arr(value.map(Codec::encode))
        override fun decode(node: MpvNode): List<MpvPlaylistEntry> =
            (node.asList() ?: mismatch("a playlist", node)).map(Codec::decode)
    }
}

/**
 * One entry of `audio-device-list`.
 *
 * @property name The value that `audio-device` takes.
 * @property description The name of the device for a reader.
 */
public data class MpvAudioDevice(val name: String, val description: String) {
    /** Converts one entry of `audio-device-list`. */
    public object Codec : MpvCodec<MpvAudioDevice> {
        override fun encode(value: MpvAudioDevice): MpvNode =
            MpvNode.Dict(mapOf("name" to MpvNode.Str(value.name), "description" to MpvNode.Str(value.description)))

        override fun decode(node: MpvNode): MpvAudioDevice {
            val m = node.asMap() ?: mismatch("an audio device", node)
            return MpvAudioDevice(m["name"]?.asString().orEmpty(), m["description"]?.asString().orEmpty())
        }
    }

    /** Converts the whole `audio-device-list`. */
    public object ListCodec : MpvCodec<List<MpvAudioDevice>> {
        override fun encode(value: List<MpvAudioDevice>): MpvNode = MpvNode.Arr(value.map(Codec::encode))
        override fun decode(node: MpvNode): List<MpvAudioDevice> =
            (node.asList() ?: mismatch("an audio device list", node)).map(Codec::decode)
    }
}

/**
 * The `audio-params` map. Every field is absent until a file is playing.
 *
 * @property format The sample format.
 * @property samplerate The sample rate in Hz.
 * @property channels The channel layout.
 * @property hrChannels The channel layout for a reader.
 * @property channelCount The number of channels.
 */
public data class AudioParams(
    val format: String?,
    val samplerate: Int?,
    val channels: String?,
    val hrChannels: String?,
    val channelCount: Int?,
) {
    /** Reads the value of mpv. */
    public object Codec : MpvDecoder<AudioParams> {
        override fun decode(node: MpvNode): AudioParams {
            val m = node.asMap() ?: mismatch("audio parameters", node)
            return AudioParams(
                format = m["format"]?.asString(),
                samplerate = m["samplerate"]?.asLong()?.toInt(),
                channels = m["channels"]?.asString(),
                hrChannels = m["hr-channels"]?.asString(),
                channelCount = m["channel-count"]?.asLong()?.toInt(),
            )
        }
    }
}

/**
 * The `video-params` map. mpv's short keys (`w`, `dw`, `crop-x`, `crop-w`) are spelled out here.
 *
 * @property pixelformat The pixel format. With hardware decoding, it can name the hardware surface.
 * @property hwPixelformat The pixel format inside a hardware surface.
 * @property averageBpp The average number of bits per pixel.
 * @property width The width in pixels, with no aspect correction.
 * @property height The height in pixels, with no aspect correction.
 * @property displayWidth The width after the aspect correction.
 * @property displayHeight The height after the aspect correction.
 * @property aspect The aspect ratio of the picture on the display.
 * @property par The aspect ratio of one pixel.
 * @property colormatrix The colour matrix.
 * @property colorlevels The range of the colour levels.
 * @property primaries The colour primaries.
 * @property gamma The transfer function.
 * @property sigPeak The signal peak that the file states. mpv marks this field as deprecated.
 * @property light The type of light.
 * @property chromaLocation The place of the chroma samples.
 * @property rotate The clockwise rotation that the video asks for, in degrees.
 * @property stereoIn The stereo 3D mode of the file.
 * @property alpha `straight` or `premul`, or null when the format has no alpha.
 * @property cropLeft The columns that the crop removes on the left.
 * @property cropTop The rows that the crop removes at the top.
 * @property cropWidth The width after the crop.
 * @property cropHeight The height after the crop.
 */
public data class VideoParams(
    val pixelformat: String?,
    val hwPixelformat: String?,
    val averageBpp: Int?,
    val width: Int?,
    val height: Int?,
    val displayWidth: Int?,
    val displayHeight: Int?,
    val aspect: Double?,
    val par: Double?,
    val colormatrix: String?,
    val colorlevels: String?,
    val primaries: String?,
    val gamma: String?,
    val sigPeak: Double?,
    val light: String?,
    val chromaLocation: String?,
    val rotate: Int?,
    val stereoIn: String?,
    val alpha: String?,
    val cropLeft: Int?,
    val cropTop: Int?,
    val cropWidth: Int?,
    val cropHeight: Int?,
) {
    /** Reads the value of mpv. */
    public object Codec : MpvDecoder<VideoParams> {
        override fun decode(node: MpvNode): VideoParams {
            val m = node.asMap() ?: mismatch("video parameters", node)
            fun s(k: String) = m[k]?.asString()
            fun i(k: String) = m[k]?.asLong()?.toInt()
            fun d(k: String) = m[k]?.asDouble()
            return VideoParams(
                pixelformat = s("pixelformat"), hwPixelformat = s("hw-pixelformat"), averageBpp = i("average-bpp"),
                width = i("w"), height = i("h"), displayWidth = i("dw"), displayHeight = i("dh"),
                aspect = d("aspect"), par = d("par"), colormatrix = s("colormatrix"), colorlevels = s("colorlevels"),
                primaries = s("primaries"), gamma = s("gamma"), sigPeak = d("sig-peak"), light = s("light"),
                chromaLocation = s("chroma-location"), rotate = i("rotate"), stereoIn = s("stereo-in"), alpha = s("alpha"),
                cropLeft = i("crop-x"), cropTop = i("crop-y"), cropWidth = i("crop-w"), cropHeight = i("crop-h"),
            )
        }
    }
}

/**
 * The `video-frame-info` map.
 *
 * @property pictureType `I`, `P` or `B`.
 * @property interlaced True for an interlaced frame.
 * @property tff True when the top field of an interlaced frame comes first.
 * @property repeat True when the frame must be delayed during decoding.
 */
public data class VideoFrameInfo(
    val pictureType: String?,
    val interlaced: Boolean?,
    val tff: Boolean?,
    val repeat: Boolean?,
) {
    /** Reads the value of mpv. */
    public object Codec : MpvDecoder<VideoFrameInfo> {
        override fun decode(node: MpvNode): VideoFrameInfo {
            val m = node.asMap() ?: mismatch("frame information", node)
            return VideoFrameInfo(
                pictureType = m["picture-type"]?.asString(),
                interlaced = m["interlaced"]?.asBoolean(),
                tff = m["tff"]?.asBoolean(),
                repeat = m["repeat"]?.asBoolean(),
            )
        }
    }
}

/**
 * The `osd-dimensions` map: the size of the OSD surface and its margins, in pixels.
 *
 * @property width The width of the surface.
 * @property height The height of the surface.
 * @property par The aspect ratio of one pixel, 1 in most cases.
 * @property aspect The aspect ratio of the surface.
 * @property marginTop The space above the video.
 * @property marginBottom The space below the video.
 * @property marginLeft The space to the left of the video.
 * @property marginRight The space to the right of the video.
 */
public data class OsdDimensions(
    val width: Int,
    val height: Int,
    val par: Double,
    val aspect: Double,
    val marginTop: Int,
    val marginBottom: Int,
    val marginLeft: Int,
    val marginRight: Int,
) {
    /** Reads the value of mpv. */
    public object Codec : MpvDecoder<OsdDimensions> {
        override fun decode(node: MpvNode): OsdDimensions {
            val m = node.asMap() ?: mismatch("osd dimensions", node)
            fun i(k: String) = m[k]?.asLong()?.toInt() ?: 0
            return OsdDimensions(
                width = i("w"), height = i("h"),
                par = m["par"]?.asDouble() ?: 0.0, aspect = m["aspect"]?.asDouble() ?: 0.0,
                marginTop = i("mt"), marginBottom = i("mb"), marginLeft = i("ml"), marginRight = i("mr"),
            )
        }
    }
}

/**
 * One byte range the demuxer cache holds, in seconds of playback time.
 *
 * @property start The start of the range.
 * @property end The end of the range.
 */
public data class SeekableRange(val start: Double, val end: Double)

/**
 * The `demuxer-cache-state` map: what the demuxer has buffered and whether it is stalled.
 *
 * @property cacheEnd The time up to which the demuxer has read, in seconds.
 * @property readerPts The time at which the buffered range starts, in seconds. It is approximate.
 * @property cacheDuration The length of the buffered range, in seconds.
 * @property eof True when the reader reached the end of the file.
 * @property underrun True when a decoder had to wait for the reader.
 * @property idle True while the reader does not read.
 * @property totalBytes The bytes of all buffered packets.
 * @property fwBytes The bytes that are buffered after the decoding position. It is an estimate.
 * @property fileCacheBytes The bytes in the file cache. Null without `cache-on-disk`.
 * @property rawInputRate The input rate in bytes per second. It is an estimate.
 * @property seekableRanges The ranges that a seek can reach without reading again, in no order.
 * @property bofCache True when the first range starts at the beginning of the stream.
 * @property eofCache True when the last range ends at the end of the stream.
 */
public data class DemuxerCacheState(
    val cacheEnd: Double?,
    val readerPts: Double?,
    val cacheDuration: Double?,
    val eof: Boolean,
    val underrun: Boolean,
    val idle: Boolean,
    val totalBytes: Long?,
    val fwBytes: Long?,
    val fileCacheBytes: Long?,
    val rawInputRate: Long?,
    val seekableRanges: List<SeekableRange>,
    val bofCache: Boolean,
    val eofCache: Boolean,
) {
    /** Reads the value of mpv. */
    public object Codec : MpvDecoder<DemuxerCacheState> {
        override fun decode(node: MpvNode): DemuxerCacheState {
            val m = node.asMap() ?: mismatch("a demuxer cache state", node)
            fun d(k: String) = m[k]?.asDouble()
            fun l(k: String) = m[k]?.asLong()
            fun b(k: String) = m[k]?.asBoolean() ?: false
            val ranges = m["seekable-ranges"]?.asList().orEmpty().mapNotNull { r ->
                val rm = r.asMap() ?: return@mapNotNull null
                SeekableRange(rm["start"]?.asDouble() ?: return@mapNotNull null, rm["end"]?.asDouble() ?: return@mapNotNull null)
            }
            return DemuxerCacheState(
                cacheEnd = d("cache-end"), readerPts = d("reader-pts"), cacheDuration = d("cache-duration"),
                eof = b("eof"), underrun = b("underrun"), idle = b("idle"),
                totalBytes = l("total-bytes"), fwBytes = l("fw-bytes"), fileCacheBytes = l("file-cache-bytes"),
                rawInputRate = l("raw-input-rate"), seekableRanges = ranges,
                bofCache = b("bof-cached"), eofCache = b("eof-cached"),
            )
        }
    }
}

/**
 * One argument of a command, as `command-list` describes it.
 *
 * @property name The name of the argument.
 * @property type The type, as mpv names it.
 * @property optional True when the argument can be left out.
 */
public data class MpvCommandArg(val name: String, val type: String, val optional: Boolean)

/**
 * One entry of `command-list`: what mpv itself says a command takes.
 *
 * @property name The name of the command.
 * @property args The arguments, in order.
 * @property varargs True when the last argument can be repeated.
 */
public data class MpvCommandInfo(val name: String, val args: List<MpvCommandArg>, val varargs: Boolean) {
    /** Reads one entry of `command-list`. */
    public object Codec : MpvDecoder<MpvCommandInfo> {
        override fun decode(node: MpvNode): MpvCommandInfo {
            val m = node.asMap() ?: mismatch("a command description", node)
            val args = m["args"]?.asList().orEmpty().mapNotNull { a ->
                val am = a.asMap() ?: return@mapNotNull null
                MpvCommandArg(
                    am["name"]?.asString().orEmpty(),
                    am["type"]?.asString().orEmpty(),
                    am["optional"]?.asBoolean() ?: false,
                )
            }
            return MpvCommandInfo(
                name = m["name"]?.asString() ?: mismatch("a command with a name", node),
                args = args,
                varargs = m["vararg"]?.asBoolean() ?: false,
            )
        }
    }

    /** Reads the whole `command-list`. */
    public object ListCodec : MpvDecoder<List<MpvCommandInfo>> {
        override fun decode(node: MpvNode): List<MpvCommandInfo> =
            (node.asList() ?: mismatch("a command list", node)).map(Codec::decode)
    }
}

/** A track that may be absent, as `current-tracks/<type>` is when nothing is selected. */
public object NullableTrackCodec : MpvDecoder<MpvTrack?> {
    override fun decode(node: MpvNode): MpvTrack? = if (node == MpvNode.None) null else MpvTrack.Codec.decode(node)
}
