package io.github.yuroyami.libmpv.view

import io.github.yuroyami.libmpv.InternalLibmpvKmpApi
import io.github.yuroyami.libmpv.Mpv
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification

/** Turns the video track of [mpv] off while the app is in the background, and the same track on again after it. */
@InternalLibmpvKmpApi
public class VideoTrackInBackground(private val mpv: Mpv) : AutoCloseable {
    private val center = NSNotificationCenter.defaultCenter

    /** The `vid` to restore, or null while the track is not turned off here. */
    private var track: String? = null

    private val observers = listOf(
        center.addObserverForName(UIApplicationDidEnterBackgroundNotification, null, NSOperationQueue.mainQueue) { _ -> turnOff() },
        center.addObserverForName(UIApplicationWillEnterForegroundNotification, null, NSOperationQueue.mainQueue) { _ -> turnOn() },
    )

    private fun turnOff() {
        if (mpv.isClosed || track != null) return
        val current = mpv.getString("vid") ?: return
        if (current == "no") return
        track = current
        mpv.setString("vid", "no")
    }

    private fun turnOn() {
        val before = track ?: return
        track = null
        // An app that chose a track meanwhile keeps its choice.
        if (!mpv.isClosed && mpv.getString("vid") == "no") mpv.setString("vid", before)
    }

    /** Stops the rule, and turns on a track that it turned off. */
    override fun close() {
        observers.forEach { center.removeObserver(it) }
        turnOn()
    }
}
