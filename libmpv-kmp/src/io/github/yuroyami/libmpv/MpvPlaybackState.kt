package io.github.yuroyami.libmpv

/**
 * What the player is doing, in one value. [Mpv.playback] keeps it current from the properties
 * mpv observes; the reduction itself is a pure function, so the status table is a unit test.
 *
 * @property status The state to show.
 * @property path The path or the URL of the file, or null when none is open.
 * @property positionSeconds The position in seconds.
 * @property durationSeconds The length of the file in seconds, or null for a live stream.
 * @property seeking True while a seek runs.
 * @property bufferingPercent How far the cache has filled before playback goes on, from 0 to 100.
 * @property seekable True when the file can seek.
 * @property speed The playback speed. 1.0 is normal.
 */
public data class MpvPlaybackState(
    val status: Status,
    val path: String?,
    val positionSeconds: Double?,
    val durationSeconds: Double?,
    val seeking: Boolean,
    val bufferingPercent: Int?,
    val seekable: Boolean,
    val speed: Double,
) {
    /** The six states a player screen has to tell apart. */
    public enum class Status { Idle, Loading, Playing, Paused, Buffering, Ended }
}
