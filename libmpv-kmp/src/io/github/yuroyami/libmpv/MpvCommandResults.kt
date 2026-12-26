package io.github.yuroyami.libmpv

/**
 * What `loadlist` answers: the entries it added to the playlist. [firstEntryId] is null when the list was empty.
 *
 * @property firstEntryId The id of the first new entry, as in [MpvPlaylistEntry.id].
 * @property entryCount The number of new entries.
 */
public data class MpvLoadedList(val firstEntryId: Long?, val entryCount: Int) {
    /** Reads the answer of mpv. */
    public object Codec : MpvDecoder<MpvLoadedList> {
        override fun decode(node: MpvNode): MpvLoadedList {
            val m = node.asMap() ?: mismatch("a loadlist result", node)
            return MpvLoadedList(m["playlist_entry_id"]?.asLong(), m["num_entries"]?.asLong()?.toInt() ?: 0)
        }
    }
}

/**
 * What `osd-overlay` answers with `computeBounds`: the box around the text, in the units of `resX` and `resY`.
 *
 * @property left The left side.
 * @property top The top side.
 * @property right The right side.
 * @property bottom The bottom side.
 */
public data class MpvOverlayBounds(val left: Double, val top: Double, val right: Double, val bottom: Double) {
    /** Decodes to null when mpv sends no box: the text is empty, or `computeBounds` was off. */
    public object Codec : MpvDecoder<MpvOverlayBounds?> {
        override fun decode(node: MpvNode): MpvOverlayBounds? {
            val m = node.asMap() ?: mismatch("an osd-overlay result", node)
            if (m.isEmpty()) return null
            fun side(key: String) = m[key]?.asDouble() ?: mismatch("a box with $key", node)
            return MpvOverlayBounds(side("x0"), side("y0"), side("x1"), side("y1"))
        }
    }
}

/**
 * What `screenshot-raw` answers: [height] rows of [stride] bytes in [data], which is not copied.
 * [Mpv.screenshotPixels] wraps the same image in a KiteCanvas `PixelBuffer`.
 */
public class MpvRawImage(
    /** The width in pixels. */
    public val width: Int,
    /** The height in pixels. */
    public val height: Int,
    /** The bytes from one row to the next. */
    public val stride: Int,
    /** The order of the colour bytes. */
    public val format: ScreenshotRawFormat,
    /** The pixels. */
    public val data: ByteArray,
) {
    /** A short text for logs. */
    override fun toString(): String = "MpvRawImage(${width}x$height, stride $stride, ${format.mpvName}, ${data.size} bytes)"

    /** Reads the answer of mpv. */
    public object Codec : MpvDecoder<MpvRawImage> {
        override fun decode(node: MpvNode): MpvRawImage {
            val m = node.asMap() ?: mismatch("a screenshot-raw image", node)
            fun int(key: String) = m[key]?.asLong()?.toInt() ?: mismatch("an image with $key", node)
            val format = m["format"]?.asString()
            return MpvRawImage(
                width = int("w"),
                height = int("h"),
                stride = int("stride"),
                format = ScreenshotRawFormat.entries.firstOrNull { it.mpvName == format } ?: mismatch("an image with a known format", node),
                data = m["data"]?.asBytes() ?: mismatch("an image with data", node),
            )
        }
    }
}

/** For a command that answers nothing. Whatever mpv sends is ignored, so a later mpv may add a result. */
internal val NoResult: MpvDecoder<Unit> = MpvDecoder { }

/** One field of a result map, such as the `playlist_entry_id` of `loadfile`. */
internal fun <T> resultField(key: String, codec: MpvDecoder<T>): MpvDecoder<T> = MpvDecoder { node ->
    codec.decode(node.asMap()?.get(key) ?: mismatch("a map with $key", node))
}

/** The `filename` of `screenshot`, or null when the call only stopped the screenshots of each frame. */
internal val ScreenshotFile: MpvDecoder<String?> = MpvDecoder { node ->
    if (node == MpvNode.None) null else resultField("filename", MpvCodecs.Str).decode(node)
}
