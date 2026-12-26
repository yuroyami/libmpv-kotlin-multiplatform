package io.github.yuroyami.libmpv

/**
 * Every mpv property and option this library names, with the type mpv gives it.
 *
 * The class of a key says what it can do:
 * - An [MpvProperty] is an option: [Mpv.setOption] before [Mpv.initialize], [Mpv.set] after it.
 * - An [MpvRuntimeProperty] can be set only on a running core.
 * - An [MpvReadOnlyProperty] only reports.
 * - The one [MpvWriteOnlyProperty], [Profile], has no value to read.
 *
 * The manual of mpv has the details: [options](https://mpv.io/manual/stable/#options) and
 * [properties](https://mpv.io/manual/stable/#property-list).
 */
// MpvCatalogTest checks each name and each class against mpv's own property-list and option-info.
public object MpvProperties {

    // Playback and timing
    /** True while playback is paused. */
    public val Pause: MpvProperty<Boolean> = MpvProperty.Flag("pause")
    /** The playback position in seconds. Set it to seek. */
    public val TimePos: MpvRuntimeProperty<Double> = MpvRuntimeProperty("time-pos", MpvCodecs.Dbl)
    /** The same as [TimePos]. Older mpv versions told them apart. */
    public val PlaybackTime: MpvRuntimeProperty<Double> = MpvRuntimeProperty("playback-time", MpvCodecs.Dbl)
    /** The seconds left in the file at normal speed, as an estimate. */
    public val TimeRemaining: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("time-remaining", MpvCodecs.Dbl)
    /** The seconds left in the file at the current [Speed]. */
    public val PlaytimeRemaining: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("playtime-remaining", MpvCodecs.Dbl)
    /** The length of the file in seconds. It can be an estimate. */
    public val Duration: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("duration", MpvCodecs.Dbl)
    /** The playback position as a percentage, 0 to 100. Set it to seek. */
    public val PercentPos: MpvRuntimeProperty<Double> = MpvRuntimeProperty("percent-pos", MpvCodecs.Dbl)
    /** The playback speed. 1.0 is normal. */
    public val Speed: MpvProperty<Double> = MpvProperty.Dbl("speed")
    /** The factor that display sync applies to the audio speed. */
    public val AudioSpeedCorrection: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("audio-speed-correction", MpvCodecs.Dbl)
    /** The factor that display sync applies to the video speed. */
    public val VideoSpeedCorrection: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("video-speed-correction", MpvCodecs.Dbl)
    /** True while mpv times the video to the refresh rate of the display. */
    public val DisplaySyncActive: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("display-sync-active", MpvCodecs.Flag)
    /** True while mpv seeks or restarts playback. */
    public val Seeking: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("seeking", MpvCodecs.Flag)
    /** True when mpv can seek in the file. */
    public val Seekable: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("seekable", MpvCodecs.Flag)
    /** True when mpv can seek only inside its cache. */
    public val PartiallySeekable: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("partially-seekable", MpvCodecs.Flag)
    /** True when playback reached the end and [KeepOpen] keeps the file loaded. */
    public val EofReached: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("eof-reached", MpvCodecs.Flag)
    /** True while nothing plays, for example when paused, buffering or without a file. */
    public val CoreIdle: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("core-idle", MpvCodecs.Flag)
    /** True while mpv has no file and waits for one. */
    public val IdleActive: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("idle-active", MpvCodecs.Flag)
    /** True while playback waits for the cache to fill. */
    public val PausedForCache: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("paused-for-cache", MpvCodecs.Flag)
    /** How full the cache is, in percent, before playback goes on. */
    public val CacheBufferingState: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("cache-buffering-state", MpvCodecs.Int64)
    /** The seconds of media in the cache after the playback position, as an estimate. */
    public val DemuxerCacheDuration: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("demuxer-cache-duration", MpvCodecs.Dbl)
    /** The timestamp of the last packet in the cache, in seconds. */
    public val DemuxerCacheTime: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("demuxer-cache-time", MpvCodecs.Dbl)
    /** True when the cache is full to its limit and reads no more. */
    public val DemuxerCacheIdle: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("demuxer-cache-idle", MpvCodecs.Flag)
    /** The state of the cache: its ranges, its size and its read rate. */
    public val DemuxerCacheState: MpvReadOnlyProperty<DemuxerCacheState> = MpvReadOnlyProperty("demuxer-cache-state", io.github.yuroyami.libmpv.DemuxerCacheState.Codec)
    /** True when the main stream comes from the network. */
    public val DemuxerViaNetwork: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("demuxer-via-network", MpvCodecs.Flag)
    /** The start time that the container reports, in seconds. */
    public val DemuxerStartTime: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("demuxer-start-time", MpvCodecs.Dbl)
    /** The number of video frames in the file, as an estimate. */
    public val EstimatedFrameCount: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("estimated-frame-count", MpvCodecs.Int64)
    /** The number of the current video frame, as an estimate. */
    public val EstimatedFrameNumber: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("estimated-frame-number", MpvCodecs.Int64)
    /** The frames that the video output dropped, with [Framedrop] set to drop there. */
    public val FrameDropCount: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("frame-drop-count", MpvCodecs.Int64)
    /** The frames that display sync showed at the wrong time. */
    public val MistimedFrameCount: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("mistimed-frame-count", MpvCodecs.Int64)
    /** The display refreshes that each video frame stays on screen, on average. */
    public val VsyncRatio: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("vsync-ratio", MpvCodecs.Dbl)
    /** The frames that the video output showed late, as an estimate. */
    public val VoDelayedFrameCount: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("vo-delayed-frame-count", MpvCodecs.Int64)
    /** The last difference between audio and video, in seconds. */
    public val Avsync: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("avsync", MpvCodecs.Dbl)
    /** The sum of all corrections of [Avsync], in seconds. */
    public val TotalAvsyncChange: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("total-avsync-change", MpvCodecs.Dbl)
    /** When a seek goes to the exact position and not to a keyframe. */
    public val HrSeek: MpvProperty<HrSeekMode> = MpvProperty.Choice("hr-seek", HrSeekMode.entries)
    /** Drops the frames before the target of an exact seek, which makes the seek faster. */
    public val HrSeekFramedrop: MpvProperty<Boolean> = MpvProperty.Flag("hr-seek-framedrop")
    /** The seconds an exact seek starts reading before its target. */
    public val HrSeekDemuxerOffset: MpvProperty<Double> = MpvProperty.Dbl("hr-seek-demuxer-offset")
    /** Which frames mpv drops when the video is too slow. */
    public val Framedrop: MpvProperty<FramedropMode> = MpvProperty.Choice("framedrop", FramedropMode.entries)
    /** Whether the file stays loaded at its end, with the last frame on screen. */
    public val KeepOpen: MpvProperty<KeepOpenMode> = MpvProperty.Choice("keep-open", KeepOpenMode.entries)
    /** Pauses at the end when [KeepOpen] keeps the file loaded. */
    public val KeepOpenPause: MpvProperty<Boolean> = MpvProperty.Flag("keep-open-pause")
    /** Whether the core waits for a file and does not quit when nothing is left to play. */
    public val Idle: MpvProperty<IdleMode> = MpvProperty.Choice("idle", IdleMode.entries)
    /** Where playback starts: a time, a percentage or a chapter, as `10`, `50%` or `#2`. */
    public val Start: MpvProperty<String> = MpvProperty.Str("start")
    /** Where playback ends, in the form of [Start]. */
    public val End: MpvProperty<String> = MpvProperty.Str("end")
    /** How long mpv plays after the start, in the form of [Start]. */
    public val Length: MpvProperty<String> = MpvProperty.Str("length")
    /** The start of the A-B loop. */
    public val AbLoopA: MpvProperty<AbLoopPoint> = MpvProperty.Typed("ab-loop-a", AbLoopPoint.Codec)
    /** The end of the A-B loop. */
    public val AbLoopB: MpvProperty<AbLoopPoint> = MpvProperty.Typed("ab-loop-b", AbLoopPoint.Codec)
    /** How often the A-B loop runs before mpv ignores its points. */
    public val AbLoopCount: MpvProperty<LoopCount> = MpvProperty.Typed("ab-loop-count", LoopCount.AbLoopCodec)
    /** How often the current file repeats. */
    public val LoopFile: MpvProperty<LoopCount> = MpvProperty.Typed("loop-file", LoopCount.Codec)
    /** How often the playlist repeats. */
    public val LoopPlaylist: MpvProperty<LoopCount> = MpvProperty.Typed("loop-playlist", LoopCount.Codec)
    /** The seconds after which a step to the previous chapter goes to the start of the current one. */
    public val ChapterSeekThreshold: MpvProperty<Double> = MpvProperty.Dbl("chapter-seek-threshold")
    /** Continues a file where a saved watch-later entry left it. */
    public val ResumePlayback: MpvProperty<Boolean> = MpvProperty.Flag("resume-playback")
    /** Saves the position of the file when mpv quits. */
    public val SavePositionOnQuit: MpvProperty<Boolean> = MpvProperty.Flag("save-position-on-quit")

    // File, playlist, chapters, editions
    /** The name of the file without its folder. */
    public val Filename: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("filename", MpvCodecs.Str)
    /** The name of the file without its folder and its extension. */
    public val FilenameNoExt: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("filename/no-ext", MpvCodecs.Str)
    /** The size of the file in bytes. */
    public val FileSize: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("file-size", MpvCodecs.Int64)
    /** The path or URL of the file, as it was loaded. */
    public val Path: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("path", MpvCodecs.Str)
    /** The path or URL that mpv really opens. A hook can set it. */
    public val StreamOpenFilename: MpvRuntimeProperty<String> = MpvRuntimeProperty("stream-open-filename", MpvCodecs.Str)
    /** The title from the metadata, or the file name. */
    public val MediaTitle: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("media-title", MpvCodecs.Str)
    /** The names of the container format. */
    public val FileFormat: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("file-format", MpvCodecs.Str)
    /** The name of the demuxer that reads the file. */
    public val CurrentDemuxer: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("current-demuxer", MpvCodecs.Str)
    /** The path or URL of the stream below the demuxer. */
    public val StreamPath: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("stream-path", MpvCodecs.Str)
    /** The read position in the file, in bytes. */
    public val StreamPos: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("stream-pos", MpvCodecs.Int64)
    /** The end of the file, in bytes. */
    public val StreamEnd: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("stream-end", MpvCodecs.Int64)
    /** The tags of the file. */
    public val Metadata: MpvReadOnlyProperty<Map<String, String>> = MpvReadOnlyProperty("metadata", StringMapCodec)
    /** The tags of the file that mpv shows to the user. */
    public val FilteredMetadata: MpvReadOnlyProperty<Map<String, String>> = MpvReadOnlyProperty("filtered-metadata", StringMapCodec)
    /** The tags of the current chapter. */
    public val ChapterMetadata: MpvReadOnlyProperty<Map<String, String>> = MpvReadOnlyProperty("chapter-metadata", StringMapCodec)
    /** The index of the current chapter, from 0. Set it to seek to a chapter. */
    public val Chapter: MpvRuntimeProperty<Long> = MpvRuntimeProperty("chapter", MpvCodecs.Int64)
    /** The number of chapters. */
    public val Chapters: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("chapters", MpvCodecs.Int64)
    /** Every chapter with its title and start time. */
    public val ChapterList: MpvRuntimeProperty<List<MpvChapter>> = MpvRuntimeProperty("chapter-list", MpvChapter.ListCodec)
    /** The edition to play, from 0. An edition is an alternative version inside a Matroska file. */
    public val Edition: MpvProperty<EditionSelection> = MpvProperty.Typed("edition", EditionSelection.Codec)
    /** The index of the edition that plays, from 0. */
    public val CurrentEdition: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("current-edition", MpvCodecs.Int64)
    /** The number of editions. */
    public val Editions: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("editions", MpvCodecs.Int64)
    /** Every edition of the file. */
    public val EditionList: MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("edition-list", MpvCodecs.Node)
    /** The index of the current playlist entry, from 0. Set it to play another entry. */
    public val PlaylistPos: MpvRuntimeProperty<Long> = MpvRuntimeProperty("playlist-pos", MpvCodecs.Int64)
    /** The number of the current playlist entry, from 1. Set it to play another entry. */
    public val PlaylistPos1: MpvRuntimeProperty<Long> = MpvRuntimeProperty("playlist-pos-1", MpvCodecs.Int64)
    /** The index of the current entry. It reads the same as [PlaylistPos], and setting it does not start playback. */
    public val PlaylistCurrentPos: MpvRuntimeProperty<Long> = MpvRuntimeProperty("playlist-current-pos", MpvCodecs.Int64)
    /** The index of the entry that loads, plays or unloads. */
    public val PlaylistPlayingPos: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("playlist-playing-pos", MpvCodecs.Int64)
    /** The number of playlist entries. */
    public val PlaylistCount: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("playlist-count", MpvCodecs.Int64)
    /** Every playlist entry. */
    public val Playlist: MpvProperty<List<MpvPlaylistEntry>> = MpvProperty.Typed("playlist", MpvPlaylistEntry.ListCodec)
    /** The path of the playlist file that the current entry came from. */
    public val PlaylistPath: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("playlist-path", MpvCodecs.Str)
    /** Plays the playlist in random order. */
    public val Shuffle: MpvProperty<Boolean> = MpvProperty.Flag("shuffle")
    /** Plays all files of the command line as one file. */
    public val MergeFiles: MpvProperty<Boolean> = MpvProperty.Flag("merge-files")
    /** A file with chapters that replace those of the media. */
    public val ChaptersFile: MpvProperty<String> = MpvProperty.Str("chapters-file")
    /** Files whose tracks are added to the current file. */
    public val ExternalFiles: MpvProperty<List<String>> = MpvProperty.Typed("external-files", StringListCodec)
    /** Loads subtitle, audio and cover art files that lie next to the media. */
    public val AutoloadFiles: MpvProperty<Boolean> = MpvProperty.Flag("autoload-files")
    /** Which cover art files next to the media mpv loads. */
    public val CoverArtAuto: MpvProperty<AutoloadMode> = MpvProperty.Choice("cover-art-auto", AutoloadMode.entries)
    /** Image files that mpv adds as cover art. */
    public val CoverArtFiles: MpvProperty<List<String>> = MpvProperty.Typed("cover-art-files", StringListCodec)
    /** Whether an audio file shows its attached picture or a cover file first, or none. */
    public val AudioDisplay: MpvProperty<AudioDisplayMode> = MpvProperty.Choice("audio-display", AudioDisplayMode.entries)
    /** The seconds an image stays on screen. */
    public val ImageDisplayDuration: MpvProperty<String> = MpvProperty.Str("image-display-duration")

    // Audio
    /** The volume in percent. 100 is the original level. */
    public val Volume: MpvProperty<Double> = MpvProperty.Dbl("volume")
    /** The highest value that [Volume] accepts. */
    public val VolumeMax: MpvProperty<Double> = MpvProperty.Dbl("volume-max")
    /** A gain in decibels on top of [Volume]. */
    public val VolumeGain: MpvProperty<Double> = MpvProperty.Dbl("volume-gain")
    /** True while the sound is muted. */
    public val Mute: MpvProperty<Boolean> = MpvProperty.Flag("mute")
    /** The volume of the system or of the audio output, in percent. It exists while the audio output is open. */
    public val AoVolume: MpvRuntimeProperty<Double> = MpvRuntimeProperty("ao-volume", MpvCodecs.Dbl)
    /** True while the system or the audio output is muted. It exists while the audio output is open. */
    public val AoMute: MpvRuntimeProperty<Boolean> = MpvRuntimeProperty("ao-mute", MpvCodecs.Flag)
    /** The seconds that the audio plays later than the video. A negative value plays it earlier. */
    public val AudioDelay: MpvProperty<Double> = MpvProperty.Dbl("audio-delay")
    /** The audio track to play. */
    public val Aid: MpvProperty<TrackSelection> = MpvProperty.Typed("aid", TrackSelection.Codec)
    /** The preferred audio languages, best first. */
    public val Alang: MpvProperty<List<String>> = MpvProperty.Typed("alang", StringListCodec)
    /** The audio codec, as a description. */
    public val AudioCodec: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("audio-codec", MpvCodecs.Str)
    /** The audio codec, as a short name such as `aac`. */
    public val AudioCodecName: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("audio-codec-name", MpvCodecs.Str)
    /** The audio format that the decoder gives. */
    public val AudioParams: MpvReadOnlyProperty<AudioParams> = MpvReadOnlyProperty("audio-params", io.github.yuroyami.libmpv.AudioParams.Codec)
    /** The audio format that goes to the audio output. */
    public val AudioOutParams: MpvReadOnlyProperty<AudioParams> = MpvReadOnlyProperty("audio-out-params", io.github.yuroyami.libmpv.AudioParams.Codec)
    /** The bitrate of the audio track in bits per second, as an estimate. */
    public val AudioBitrate: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("audio-bitrate", MpvCodecs.Int64)
    /** The audio device to use, by its name in [AudioDeviceList]. */
    public val AudioDevice: MpvProperty<String> = MpvProperty.Str("audio-device")
    /** Every audio device that mpv found. */
    public val AudioDeviceList: MpvReadOnlyProperty<List<MpvAudioDevice>> = MpvReadOnlyProperty("audio-device-list", MpvAudioDevice.ListCodec)
    /** The name of the audio output in use. */
    public val CurrentAo: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("current-ao", MpvCodecs.Str)
    /** The audio outputs to try, in order. */
    public val Ao: MpvProperty<String> = MpvProperty.Typed("ao", SettingsNamesCodec)
    /** The channel layouts that mpv may send to the audio output. */
    public val AudioChannels: MpvProperty<String> = MpvProperty.Str("audio-channels")
    /** The sample rate of the output in Hz. 0 keeps the rate of the file. */
    public val AudioSamplerate: MpvProperty<Long> = MpvProperty.Int64("audio-samplerate")
    /** The sample format of the output. */
    public val AudioFormat: MpvProperty<String> = MpvProperty.Str("audio-format")
    /** Keeps the pitch when [Speed] is not 1.0. */
    public val AudioPitchCorrection: MpvProperty<Boolean> = MpvProperty.Flag("audio-pitch-correction")
    /** Asks the audio output for exclusive access to the device. */
    public val AudioExclusive: MpvProperty<Boolean> = MpvProperty.Flag("audio-exclusive")
    /** Lowers the volume of a downmix to stereo so it cannot clip. */
    public val AudioNormalizeDownmix: MpvProperty<Boolean> = MpvProperty.Flag("audio-normalize-downmix")
    /** The size of the audio device buffer, in seconds. */
    public val AudioBuffer: MpvProperty<Double> = MpvProperty.Dbl("audio-buffer")
    /** Sends silence while nothing plays, so an HDMI receiver does not cut the start of the sound. */
    public val AudioStreamSilence: MpvProperty<Boolean> = MpvProperty.Flag("audio-stream-silence")
    /** The seconds mpv waits after it opened the audio device, before it sends sound. */
    public val AudioWaitOpen: MpvProperty<Double> = MpvProperty.Dbl("audio-wait-open")
    /** Whether files follow each other without a gap in the sound. */
    public val GaplessAudio: MpvProperty<GaplessAudioMode> = MpvProperty.Choice("gapless-audio", GaplessAudioMode.entries)
    /** Whether mpv applies the ReplayGain tags of the track or of the album. */
    public val Replaygain: MpvProperty<ReplaygainMode> = MpvProperty.Choice("replaygain", ReplaygainMode.entries)
    /** A gain in decibels on top of the ReplayGain value. */
    public val ReplaygainPreamp: MpvProperty<Double> = MpvProperty.Dbl("replaygain-preamp")
    /** Lets ReplayGain clip. When false, mpv lowers the gain to prevent it. */
    public val ReplaygainClip: MpvProperty<Boolean> = MpvProperty.Flag("replaygain-clip")
    /** The gain in decibels for a file with no ReplayGain tags. */
    public val ReplaygainFallback: MpvProperty<Double> = MpvProperty.Dbl("replaygain-fallback")
    /** A filter list. Write a string such as `lavfi=[loudnorm]`; it reads back as a list of maps. */
    public val Af: MpvProperty<MpvNode> = MpvProperty.Node("af")
    /** Audio files whose tracks are added to the current file. */
    public val AudioFiles: MpvProperty<List<String>> = MpvProperty.Typed("audio-files", StringListCodec)
    /** Which audio files next to the media mpv loads. */
    public val AudioFileAuto: MpvProperty<AutoloadMode> = MpvProperty.Choice("audio-file-auto", AutoloadMode.entries)

    // Video
    /** The video track to play. */
    public val Vid: MpvProperty<TrackSelection> = MpvProperty.Typed("vid", TrackSelection.Codec)
    /** The preferred video languages, best first. */
    public val Vlang: MpvProperty<List<String>> = MpvProperty.Typed("vlang", StringListCodec)
    /** The video codec, as a description. */
    public val VideoCodec: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("video-codec", MpvCodecs.Str)
    /** The video codec, as a short name such as `h264`. */
    public val VideoFormat: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("video-format", MpvCodecs.Str)
    /** The video format that the decoder gives, with overrides such as the aspect ratio applied. */
    public val VideoParams: MpvReadOnlyProperty<VideoParams> = MpvReadOnlyProperty("video-params", io.github.yuroyami.libmpv.VideoParams.Codec)
    /** The video format that the decoder gives, with no overrides. */
    public val VideoDecParams: MpvReadOnlyProperty<VideoParams> = MpvReadOnlyProperty("video-dec-params", io.github.yuroyami.libmpv.VideoParams.Codec)
    /** The video format after the filters, as it goes to the video output. */
    public val VideoOutParams: MpvReadOnlyProperty<VideoParams> = MpvReadOnlyProperty("video-out-params", io.github.yuroyami.libmpv.VideoParams.Codec)
    /** Facts about the current frame, such as its picture type. */
    public val VideoFrameInfo: MpvReadOnlyProperty<VideoFrameInfo> = MpvReadOnlyProperty("video-frame-info", io.github.yuroyami.libmpv.VideoFrameInfo.Codec)
    /** The bitrate of the video track in bits per second, as an estimate. */
    public val VideoBitrate: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("video-bitrate", MpvCodecs.Int64)
    /** The width of the video in pixels, before filters and aspect ratio. */
    public val Width: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("width", MpvCodecs.Int64)
    /** The height of the video in pixels, before filters and aspect ratio. */
    public val Height: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("height", MpvCodecs.Int64)
    /** The display width of the video, after filters and aspect ratio. */
    public val Dwidth: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("dwidth", MpvCodecs.Int64)
    /** The display height of the video, after filters and aspect ratio. */
    public val Dheight: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("dheight", MpvCodecs.Int64)
    /** The frame rate that the container reports. */
    public val ContainerFps: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("container-fps", MpvCodecs.Dbl)
    /** The measured frame rate after the video filters. */
    public val EstimatedVfFps: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("estimated-vf-fps", MpvCodecs.Dbl)
    /** The name of the video output in use. */
    public val CurrentVo: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("current-vo", MpvCodecs.Str)
    /** The name of the GPU context in use. */
    public val CurrentGpuContext: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("current-gpu-context", MpvCodecs.Str)
    /** The video outputs to try, in order. */
    public val Vo: MpvProperty<VideoOutput> = MpvProperty.Typed("vo", VideoOutput.Codec)
    /** The GPU contexts to try, in order. */
    public val GpuContext: MpvProperty<String> = MpvProperty.Typed("gpu-context", SettingsNamesCodec)
    /** The graphics API of the GPU video outputs. */
    public val GpuApi: MpvProperty<GpuApi> = MpvProperty.Typed("gpu-api", GpuApiCodec)
    /** Whether mpv uses OpenGL ES, desktop OpenGL or either. */
    public val OpenglEs: MpvProperty<OpenglEsMode> = MpvProperty.Choice("opengl-es", OpenglEsMode.entries)
    /** The hardware decoding modes to try. */
    public val Hwdec: MpvProperty<HwdecMode> = MpvProperty.Typed("hwdec", HwdecMode.Codec)
    /** The hardware decoder in use, or `no`. */
    public val HwdecCurrent: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("hwdec-current", MpvCodecs.Str)
    /** The way hardware frames reach the GPU, once it is loaded. */
    public val HwdecInterop: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("hwdec-interop", MpvCodecs.Str)
    /** The codecs that may use hardware decoding. */
    public val HwdecCodecs: MpvProperty<String> = MpvProperty.Str("hwdec-codecs")
    /** A filter list. Write a string such as `format=yuv420p`; it reads back as a list of maps. */
    public val Vf: MpvProperty<MpvNode> = MpvProperty.Node("vf")
    /** Whether mpv deinterlaces the video. */
    public val Deinterlace: MpvProperty<DeinterlaceMode> = MpvProperty.Choice("deinterlace", DeinterlaceMode.entries)
    /** What the video is timed to: the audio clock or the display. */
    public val VideoSync: MpvProperty<VideoSyncMode> = MpvProperty.Choice("video-sync", VideoSyncMode.entries)
    /** The largest speed change of the video for display sync, in percent. */
    public val VideoSyncMaxVideoChange: MpvProperty<Double> = MpvProperty.Dbl("video-sync-max-video-change")
    /** The largest speed change of the audio for display sync, in percent. */
    public val VideoSyncMaxAudioChange: MpvProperty<Double> = MpvProperty.Dbl("video-sync-max-audio-change")
    /** Blends frames to hide judder. It needs a display mode of [VideoSync]. */
    public val Interpolation: MpvProperty<Boolean> = MpvProperty.Flag("interpolation")
    /** The filter that [Interpolation] uses between frames. */
    public val Tscale: MpvProperty<TemporalScaler> = MpvProperty.Choice("tscale", TemporalScaler.entries)
    /** The filter that enlarges the picture. */
    public val Scale: MpvProperty<Scaler> = MpvProperty.Choice("scale", Scaler.entries)
    /** Null means "the same as [Scale]", mpv's empty string. */
    public val Dscale: MpvProperty<Scaler?> = MpvProperty.Typed("dscale", InheritableScalerCodec)
    /** Null means "the same as [Scale]", which is mpv's default. */
    public val Cscale: MpvProperty<Scaler?> = MpvProperty.Typed("cscale", InheritableScalerCodec)
    /** The strength of the ringing reduction of [Scale], 0 to 1. */
    public val ScaleAntiring: MpvProperty<Double> = MpvProperty.Dbl("scale-antiring")
    /** Removes visible bands in smooth areas. */
    public val Deband: MpvProperty<Boolean> = MpvProperty.Flag("deband")
    /** The passes of the deband filter. More passes find more bands and cost more. */
    public val DebandIterations: MpvProperty<Long> = MpvProperty.Int64("deband-iterations")
    /** The cut-off of the deband filter. A higher value removes more bands and more detail. */
    public val DebandThreshold: MpvProperty<Double> = MpvProperty.Dbl("deband-threshold")
    /** The radius of the first deband pass. Each pass adds as much again. */
    public val DebandRange: MpvProperty<Double> = MpvProperty.Dbl("deband-range")
    /** The noise that covers what is left of the bands. */
    public val DebandGrain: MpvProperty<Double> = MpvProperty.Dbl("deband-grain")
    /** The dither algorithm. */
    public val Dither: MpvProperty<DitherMode> = MpvProperty.Choice("dither", DitherMode.entries)
    /** The colour depth in bits that dithering targets. */
    public val DitherDepth: MpvProperty<String> = MpvProperty.Str("dither-depth")
    /** Enlarges in a sigmoid colour space, which reduces ringing. */
    public val SigmoidUpscaling: MpvProperty<Boolean> = MpvProperty.Flag("sigmoid-upscaling")
    /** Shrinks in linear light. */
    public val LinearDownscaling: MpvProperty<Boolean> = MpvProperty.Flag("linear-downscaling")
    /** Widens the filter when it shrinks the picture, for a better result at more cost. */
    public val CorrectDownscaling: MpvProperty<Boolean> = MpvProperty.Flag("correct-downscaling")
    /** The curve that maps HDR brightness to the display. */
    public val ToneMapping: MpvProperty<ToneMapping> = MpvProperty.Choice("tone-mapping", io.github.yuroyami.libmpv.ToneMapping.entries)
    /** Null means `default`: each tone-mapping curve picks its own value. */
    public val ToneMappingParam: MpvProperty<Double?> = MpvProperty.Typed("tone-mapping-param", DefaultableDoubleCodec)
    /** Measures the peak brightness of each HDR frame. */
    public val HdrComputePeak: MpvProperty<AutoYesNo> = MpvProperty.Choice("hdr-compute-peak", AutoYesNo.entries)
    /** The peak brightness of the display in nits. */
    public val TargetPeak: MpvProperty<String> = MpvProperty.Str("target-peak")
    /** The transfer curve of the display. */
    public val TargetTrc: MpvProperty<TransferCharacteristic> = MpvProperty.Choice("target-trc", TransferCharacteristic.entries)
    /** The colour primaries of the display. */
    public val TargetPrim: MpvProperty<ColorPrimaries> = MpvProperty.Choice("target-prim", ColorPrimaries.entries)
    /** Whether mpv tells the display the colour space of the video, which can turn on HDR. */
    public val TargetColorspaceHint: MpvProperty<AutoYesNo> = MpvProperty.Choice("target-colorspace-hint", AutoYesNo.entries)
    /** The path of an ICC colour profile for the display. */
    public val IccProfile: MpvProperty<String> = MpvProperty.Str("icc-profile")
    /** Takes the ICC colour profile from the system. */
    public val IccProfileAuto: MpvProperty<Boolean> = MpvProperty.Flag("icc-profile-auto")
    /** The contrast, -100 to 100. */
    public val Contrast: MpvProperty<Double> = MpvProperty.Dbl("contrast")
    /** The brightness, -100 to 100. */
    public val Brightness: MpvProperty<Double> = MpvProperty.Dbl("brightness")
    /** The gamma, -100 to 100. */
    public val Gamma: MpvProperty<Double> = MpvProperty.Dbl("gamma")
    /** The colour saturation, -100 to 100. */
    public val Saturation: MpvProperty<Double> = MpvProperty.Dbl("saturation")
    /** The hue, -100 to 100. */
    public val Hue: MpvProperty<Double> = MpvProperty.Dbl("hue")
    /** The aspect ratio that replaces the one of the file. */
    public val VideoAspectOverride: MpvProperty<AspectOverride> = MpvProperty.Typed("video-aspect-override", AspectOverride.Codec)
    /** Whether the aspect ratio comes from the container or from the video stream. */
    public val VideoAspectMethod: MpvProperty<AspectMethod> = MpvProperty.Choice("video-aspect-method", AspectMethod.entries)
    /** The clockwise rotation of the video. */
    public val VideoRotate: MpvProperty<VideoRotation> = MpvProperty.Typed("video-rotate", VideoRotation.Codec)
    /** The zoom as a power of two. 0 is the normal size, 1 is twice the size. */
    public val VideoZoom: MpvProperty<Double> = MpvProperty.Dbl("video-zoom")
    /** Moves the video sideways, as a fraction of its scaled width. */
    public val VideoPanX: MpvProperty<Double> = MpvProperty.Dbl("video-pan-x")
    /** Moves the video up or down, as a fraction of its scaled height. */
    public val VideoPanY: MpvProperty<Double> = MpvProperty.Dbl("video-pan-y")
    /** The part that shows when the video is wider than the window, from -1 (left) to 1 (right). */
    public val VideoAlignX: MpvProperty<Double> = MpvProperty.Dbl("video-align-x")
    /** The part that shows when the video is higher than the window, from -1 (top) to 1 (bottom). */
    public val VideoAlignY: MpvProperty<Double> = MpvProperty.Dbl("video-align-y")
    /** A factor on the width of the video. */
    public val VideoScaleX: MpvProperty<Double> = MpvProperty.Dbl("video-scale-x")
    /** A factor on the height of the video. */
    public val VideoScaleY: MpvProperty<Double> = MpvProperty.Dbl("video-scale-y")
    /** The empty margin on the left, as a fraction of the window. */
    public val VideoMarginRatioLeft: MpvProperty<Double> = MpvProperty.Dbl("video-margin-ratio-left")
    /** The empty margin on the right, as a fraction of the window. */
    public val VideoMarginRatioRight: MpvProperty<Double> = MpvProperty.Dbl("video-margin-ratio-right")
    /** The empty margin at the top, as a fraction of the window. */
    public val VideoMarginRatioTop: MpvProperty<Double> = MpvProperty.Dbl("video-margin-ratio-top")
    /** The empty margin at the bottom, as a fraction of the window. */
    public val VideoMarginRatioBottom: MpvProperty<Double> = MpvProperty.Dbl("video-margin-ratio-bottom")
    /** The part of the video to show, as `WxH+X+Y`. */
    public val VideoCrop: MpvProperty<String> = MpvProperty.Str("video-crop")
    /** How much of the black bars to fill by cropping, 0 to 1. */
    public val Panscan: MpvProperty<Double> = MpvProperty.Dbl("panscan")
    /** Keeps the aspect ratio. When false, the video fills the window. */
    public val Keepaspect: MpvProperty<Boolean> = MpvProperty.Flag("keepaspect")
    /** Locks the window to the aspect ratio of the video, on systems with windows. */
    public val KeepaspectWindow: MpvProperty<Boolean> = MpvProperty.Flag("keepaspect-window")
    /** Whether the video keeps its own size and is not scaled to the window. */
    public val VideoUnscaled: MpvProperty<VideoUnscaledMode> = MpvProperty.Choice("video-unscaled", VideoUnscaledMode.entries)
    /** The size of the on-screen display and its margins around the video. */
    public val OsdDimensions: MpvReadOnlyProperty<OsdDimensions> = MpvReadOnlyProperty("osd-dimensions", io.github.yuroyami.libmpv.OsdDimensions.Codec)
    /** The width of the on-screen display, in pixels. */
    public val OsdWidth: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("osd-width", MpvCodecs.Int64)
    /** The height of the on-screen display, in pixels. */
    public val OsdHeight: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("osd-height", MpvCodecs.Int64)
    /** The pixel aspect ratio of the on-screen display. */
    public val OsdPar: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("osd-par", MpvCodecs.Dbl)
    /** The refresh rate of the display. */
    public val DisplayFps: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("display-fps", MpvCodecs.Dbl)
    /** The refresh rate that replaces the one the system reports. */
    public val DisplayFpsOverride: MpvProperty<Double> = MpvProperty.Dbl("display-fps-override")
    /** The measured refresh rate, while display sync is active. */
    public val EstimatedDisplayFps: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("estimated-display-fps", MpvCodecs.Dbl)
    /** How much the refresh times vary, as a fraction of one refresh. */
    public val VsyncJitter: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("vsync-jitter", MpvCodecs.Dbl)
    /** The width of the display in pixels. */
    public val DisplayWidth: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("display-width", MpvCodecs.Int64)
    /** The height of the display in pixels. */
    public val DisplayHeight: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("display-height", MpvCodecs.Int64)
    /** True once the video output is set up for a video. */
    public val VoConfigured: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("vo-configured", MpvCodecs.Flag)
    /** The time each render pass of the GPU video output takes. */
    public val VoPasses: MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("vo-passes", MpvCodecs.Node)
    /** Internal timing data of mpv, for its own statistics. */
    public val PerfInfo: MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("perf-info", MpvCodecs.Node)
    /** The threads of the software video decoder. 0 lets mpv choose. */
    public val VdLavcThreads: MpvProperty<Long> = MpvProperty.Int64("vd-lavc-threads")
    /** Lets the software decoder take shortcuts that break the specification. */
    public val VdLavcFast: MpvProperty<Boolean> = MpvProperty.Flag("vd-lavc-fast")
    /** Which frames the software decoder leaves without a loop filter, to save time. */
    public val VdLavcSkiploopfilter: MpvProperty<String> = MpvProperty.Str("vd-lavc-skiploopfilter")
    /** Which frames the software decoder may drop when it is late. */
    public val VdLavcFramedrop: MpvProperty<String> = MpvProperty.Str("vd-lavc-framedrop")
    /** Whether the software decoder writes straight into GPU memory. */
    public val VdLavcDr: MpvProperty<AutoYesNo> = MpvProperty.Choice("vd-lavc-dr", AutoYesNo.entries)
    /** The size of the Android surface, as `WxH`. The views of this library set it. */
    public val AndroidSurfaceSize: MpvProperty<String> = MpvProperty.Str("android-surface-size")
    /** The native window that mpv draws into. The views of this library set it. */
    public val Wid: MpvProperty<Long> = MpvProperty.Int64("wid")
    /** Whether mpv opens its video output with no video to show. */
    public val ForceWindow: MpvProperty<ForceWindowMode> = MpvProperty.Choice("force-window", ForceWindowMode.entries)
    /** The image format of a screenshot file. */
    public val ScreenshotFormat: MpvProperty<ScreenshotFormat> = MpvProperty.Choice("screenshot-format", io.github.yuroyami.libmpv.ScreenshotFormat.entries)
    /** The name pattern of screenshot files. */
    public val ScreenshotTemplate: MpvProperty<String> = MpvProperty.Str("screenshot-template")
    /** The folder for screenshot files. */
    public val ScreenshotDirectory: MpvProperty<String> = MpvProperty.Str("screenshot-directory")
    /** The JPEG quality of screenshots, 0 to 100. */
    public val ScreenshotJpegQuality: MpvProperty<Long> = MpvProperty.Int64("screenshot-jpeg-quality")
    /** The PNG compression level of screenshots, 0 to 9. */
    public val ScreenshotPngCompression: MpvProperty<Long> = MpvProperty.Int64("screenshot-png-compression")
    /** Writes the colour space into the screenshot file. */
    public val ScreenshotTagColorspace: MpvProperty<Boolean> = MpvProperty.Flag("screenshot-tag-colorspace")
    /** Saves screenshots with the bit depth of the video, where the format allows it. */
    public val ScreenshotHighBitDepth: MpvProperty<Boolean> = MpvProperty.Flag("screenshot-high-bit-depth")
    /** Makes screenshots with the software scaler and not with the video output. */
    public val ScreenshotSw: MpvProperty<Boolean> = MpvProperty.Flag("screenshot-sw")

    // Subtitles and OSD
    /** The subtitle track to show. */
    public val Sid: MpvProperty<TrackSelection> = MpvProperty.Typed("sid", TrackSelection.Codec)
    /** The second subtitle track, shown at the same time. */
    public val SecondarySid: MpvProperty<TrackSelection> = MpvProperty.Typed("secondary-sid", TrackSelection.Codec)
    /** The preferred subtitle languages, best first. */
    public val Slang: MpvProperty<List<String>> = MpvProperty.Typed("slang", StringListCodec)
    /** The seconds that subtitles appear later. A negative value shows them earlier. */
    public val SubDelay: MpvProperty<Double> = MpvProperty.Dbl("sub-delay")
    /** The delay of the second subtitle track, in seconds. */
    public val SecondarySubDelay: MpvProperty<Double> = MpvProperty.Dbl("secondary-sub-delay")
    /** The vertical position of subtitles in percent. 100 is the bottom. */
    public val SubPos: MpvProperty<Double> = MpvProperty.Dbl("sub-pos")
    /** The vertical position of the second subtitle track in percent. 100 is the bottom. */
    public val SecondarySubPos: MpvProperty<Double> = MpvProperty.Dbl("secondary-sub-pos")
    /** A factor on the size of subtitles. */
    public val SubScale: MpvProperty<Double> = MpvProperty.Dbl("sub-scale")
    /** Shows the subtitles. */
    public val SubVisibility: MpvProperty<Boolean> = MpvProperty.Flag("sub-visibility")
    /** Shows the second subtitle track. */
    public val SecondarySubVisibility: MpvProperty<Boolean> = MpvProperty.Flag("secondary-sub-visibility")
    /** The subtitle text on screen, without formatting. */
    public val SubText: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("sub-text", MpvCodecs.Str)
    /** The text of the second subtitle track on screen, without formatting. */
    public val SecondarySubText: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("secondary-sub-text", MpvCodecs.Str)
    /** The subtitle text on screen, with its ASS tags. */
    public val SubTextAss: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("sub-text/ass", MpvCodecs.Str)
    /** The start time of the subtitle on screen, in seconds. */
    public val SubStart: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("sub-start", MpvCodecs.Dbl)
    /** The end time of the subtitle on screen, in seconds. */
    public val SubEnd: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("sub-end", MpvCodecs.Dbl)
    /** The start time of the second subtitle on screen, in seconds. */
    public val SecondarySubStart: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("secondary-sub-start", MpvCodecs.Dbl)
    /** The end time of the second subtitle on screen, in seconds. */
    public val SecondarySubEnd: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("secondary-sub-end", MpvCodecs.Dbl)
    /** The ASS header of the subtitle track, with its styles. */
    public val SubAssExtradata: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("sub-ass-extradata", MpvCodecs.Str)
    /** The font of text subtitles. */
    public val SubFont: MpvProperty<String> = MpvProperty.Str("sub-font")
    /** The size of text subtitles, for a window 720 pixels high. */
    public val SubFontSize: MpvProperty<Double> = MpvProperty.Dbl("sub-font-size")
    /** The colour of text subtitles. */
    public val SubColor: MpvProperty<String> = MpvProperty.Str("sub-color")
    /** The outline colour of text subtitles. */
    public val SubOutlineColor: MpvProperty<String> = MpvProperty.Str("sub-outline-color")
    /** The background colour of text subtitles. */
    public val SubBackColor: MpvProperty<String> = MpvProperty.Str("sub-back-color")
    /** The shadow colour of text subtitles. */
    public val SubShadowColor: MpvProperty<String> = MpvProperty.Str("sub-shadow-color")
    /** The outline width of text subtitles. */
    public val SubOutlineSize: MpvProperty<Double> = MpvProperty.Dbl("sub-outline-size")
    /** The distance of the shadow of text subtitles. */
    public val SubShadowOffset: MpvProperty<Double> = MpvProperty.Dbl("sub-shadow-offset")
    /** The extra space between letters of text subtitles. */
    public val SubSpacing: MpvProperty<Double> = MpvProperty.Dbl("sub-spacing")
    /** The left and right margin of text subtitles. */
    public val SubMarginX: MpvProperty<Long> = MpvProperty.Int64("sub-margin-x")
    /** The top and bottom margin of text subtitles. */
    public val SubMarginY: MpvProperty<Long> = MpvProperty.Int64("sub-margin-y")
    /** The horizontal side that text subtitles sit on. */
    public val SubAlignX: MpvProperty<HorizontalAlign> = MpvProperty.Choice("sub-align-x", HorizontalAlign.entries)
    /** The vertical side that text subtitles sit on. */
    public val SubAlignY: MpvProperty<VerticalAlign> = MpvProperty.Choice("sub-align-y", VerticalAlign.entries)
    /** How the lines of a text subtitle line up with each other. */
    public val SubJustify: MpvProperty<Justify> = MpvProperty.Choice("sub-justify", Justify.entries)
    /** Shows text subtitles in bold. */
    public val SubBold: MpvProperty<Boolean> = MpvProperty.Flag("sub-bold")
    /** Shows text subtitles in italics. */
    public val SubItalic: MpvProperty<Boolean> = MpvProperty.Flag("sub-italic")
    /** Lets text subtitles use the black bars. */
    public val SubUseMargins: MpvProperty<Boolean> = MpvProperty.Flag("sub-use-margins")
    /** How far the subtitle options of the app override the styles of ASS subtitles. */
    public val SubAssOverride: MpvProperty<SubAssOverrideMode> = MpvProperty.Choice("sub-ass-override", SubAssOverrideMode.entries)
    /** The [SubAssOverride] of the second subtitle track. */
    public val SecondarySubAssOverride: MpvProperty<SubAssOverrideMode> = MpvProperty.Choice("secondary-sub-ass-override", SubAssOverrideMode.entries)
    /** ASS style fields that replace those of the file, as `Style.Field=value`. */
    public val SubAssStyleOverrides: MpvProperty<List<String>> = MpvProperty.Typed("sub-ass-style-overrides", StringListCodec)
    /** Lets ASS subtitles use the black bars. */
    public val SubAssForceMargins: MpvProperty<Boolean> = MpvProperty.Flag("sub-ass-force-margins")
    /** The font hinting of subtitles. */
    public val SubHinting: MpvProperty<SubHinting> = MpvProperty.Choice("sub-hinting", io.github.yuroyami.libmpv.SubHinting.entries)
    /** The extra space between subtitle lines. */
    public val SubLineSpacing: MpvProperty<Double> = MpvProperty.Dbl("sub-line-spacing")
    /** The text layout engine that libass uses. */
    public val SubShaper: MpvProperty<SubShaper> = MpvProperty.Choice("sub-shaper", io.github.yuroyami.libmpv.SubShaper.entries)
    /** A file with ASS styles for the subtitles. */
    public val SubAssStyles: MpvProperty<String> = MpvProperty.Str("sub-ass-styles")
    /** Which facts about the video affect how ASS subtitles are drawn. */
    public val SubAssUseVideoData: MpvProperty<SubAssUseVideoData> = MpvProperty.Choice("sub-ass-use-video-data", io.github.yuroyami.libmpv.SubAssUseVideoData.entries)
    /** How mpv converts the colours of ASS subtitles, for files made for old players. */
    public val SubAssVsfilterColorCompat: MpvProperty<VsfilterColorCompat> = MpvProperty.Choice("sub-ass-vsfilter-color-compat", VsfilterColorCompat.entries)
    /** Closes tiny gaps and overlaps between subtitles. */
    public val SubFixTiming: MpvProperty<Boolean> = MpvProperty.Flag("sub-fix-timing")
    /** Shows only the forced events of image subtitles. */
    public val SubForcedEventsOnly: MpvProperty<Boolean> = MpvProperty.Flag("sub-forced-events-only")
    /** The frame rate that a frame-based subtitle file was made for. */
    public val SubFps: MpvProperty<Double> = MpvProperty.Dbl("sub-fps")
    /** A factor on the timestamps of subtitles. */
    public val SubSpeed: MpvProperty<Double> = MpvProperty.Dbl("sub-speed")
    /** The text encoding of subtitle files that are not UTF-8. */
    public val SubCodepage: MpvProperty<String> = MpvProperty.Str("sub-codepage")
    /** Which subtitle files next to the media mpv loads. */
    public val SubAuto: MpvProperty<AutoloadMode> = MpvProperty.Choice("sub-auto", AutoloadMode.entries)
    /** More folders to search for subtitle files. */
    public val SubFilePaths: MpvProperty<List<String>> = MpvProperty.Typed("sub-file-paths", StringListCodec)
    /** Subtitle files that are added to the current file. */
    public val SubFiles: MpvProperty<List<String>> = MpvProperty.Typed("sub-files", StringListCodec)
    /** The font system that libass uses. */
    public val SubFontProvider: MpvProperty<SubFontProvider> = MpvProperty.Choice("sub-font-provider", io.github.yuroyami.libmpv.SubFontProvider.entries)
    /** A folder with fonts for subtitles. */
    public val SubFontsDir: MpvProperty<String> = MpvProperty.Str("sub-fonts-dir")
    /** The blur of image subtitles. */
    public val SubGauss: MpvProperty<Double> = MpvProperty.Dbl("sub-gauss")
    /** Shows image subtitles in grey. */
    public val SubGray: MpvProperty<Boolean> = MpvProperty.Flag("sub-gray")
    /** The blur of text subtitles. */
    public val SubBlur: MpvProperty<Double> = MpvProperty.Dbl("sub-blur")
    /** Whether subtitles are drawn into the video frames, so interpolation and colour management also change them. */
    public val BlendSubtitles: MpvProperty<BlendSubtitlesMode> = MpvProperty.Choice("blend-subtitles", BlendSubtitlesMode.entries)
    /** Forgets the subtitles read so far at each seek, for broken files. */
    public val SubClearOnSeek: MpvProperty<Boolean> = MpvProperty.Flag("sub-clear-on-seek")
    /** Scales text subtitles with the window height. */
    public val SubScaleByWindow: MpvProperty<Boolean> = MpvProperty.Flag("sub-scale-by-window")
    /** Sizes text subtitles by the window and not by the video. */
    public val SubScaleWithWindow: MpvProperty<Boolean> = MpvProperty.Flag("sub-scale-with-window")
    /** Sizes ASS subtitles by the window and not by the video. */
    public val SubAssScaleWithWindow: MpvProperty<Boolean> = MpvProperty.Flag("sub-ass-scale-with-window")
    /** Shows subtitles after the video has ended. */
    public val SubPastVideoEnd: MpvProperty<Boolean> = MpvProperty.Flag("sub-past-video-end")
    /** Removes the notes for deaf viewers, such as `[MUSIC]`. */
    public val SubFilterSdh: MpvProperty<Boolean> = MpvProperty.Flag("sub-filter-sdh")
    /** Removes more kinds of notes than [SubFilterSdh], with more mistakes. */
    public val SubFilterSdhHarder: MpvProperty<Boolean> = MpvProperty.Flag("sub-filter-sdh-harder")
    /** Regular expressions. A subtitle line that matches one is removed. */
    public val SubFilterRegex: MpvProperty<List<String>> = MpvProperty.Typed("sub-filter-regex", StringListCodec)
    /** Turns [SubFilterRegex] on. */
    public val SubFilterRegexEnable: MpvProperty<Boolean> = MpvProperty.Flag("sub-filter-regex-enable")
    /** Stretches image subtitles to the whole screen. */
    public val StretchImageSubsToScreen: MpvProperty<Boolean> = MpvProperty.Flag("stretch-image-subs-to-screen")
    /** Overrides the resolution of image subtitles with that of the video. */
    public val ImageSubsVideoResolution: MpvProperty<Boolean> = MpvProperty.Flag("image-subs-video-resolution")
    /** How much the on-screen display shows, 0 to 3. */
    public val OsdLevel: MpvProperty<Long> = MpvProperty.Int64("osd-level")
    /** How long a message stays on screen, in milliseconds. */
    public val OsdDuration: MpvProperty<Long> = MpvProperty.Int64("osd-duration")
    /** The font of the on-screen display. */
    public val OsdFont: MpvProperty<String> = MpvProperty.Str("osd-font")
    /** The font size of the on-screen display, for a window 720 pixels high. */
    public val OsdFontSize: MpvProperty<Double> = MpvProperty.Dbl("osd-font-size")
    /** The text colour of the on-screen display. */
    public val OsdColor: MpvProperty<String> = MpvProperty.Str("osd-color")
    /** Shows a bar for the position or the volume when it changes. */
    public val OsdBar: MpvProperty<Boolean> = MpvProperty.Flag("osd-bar")
    /** The text that always shows at [OsdLevel] 1. */
    public val OsdMsg1: MpvProperty<String> = MpvProperty.Str("osd-msg1")
    /** The text that always shows at [OsdLevel] 2. */
    public val OsdMsg2: MpvProperty<String> = MpvProperty.Str("osd-msg2")
    /** The text that always shows at [OsdLevel] 3. */
    public val OsdMsg3: MpvProperty<String> = MpvProperty.Str("osd-msg3")
    /** The status text that shows at [OsdLevel] 3 and with the progress commands. */
    public val OsdStatusMsg: MpvProperty<String> = MpvProperty.Str("osd-status-msg")
    /** The text that shows when a file starts. */
    public val OsdPlayingMsg: MpvProperty<String> = MpvProperty.Str("osd-playing-msg")
    /** A factor on the size of the on-screen display. */
    public val OsdScale: MpvProperty<Double> = MpvProperty.Dbl("osd-scale")
    /** Scales the on-screen display with the window height. */
    public val OsdScaleByWindow: MpvProperty<Boolean> = MpvProperty.Flag("osd-scale-by-window")
    /** What the on-screen display shows on a seek. */
    public val OsdOnSeek: MpvProperty<OsdOnSeekMode> = MpvProperty.Choice("osd-on-seek", OsdOnSeekMode.entries)

    // Tracks
    /** Every track of the file: video, audio and subtitles. */
    public val TrackList: MpvReadOnlyProperty<List<MpvTrack>> = MpvReadOnlyProperty("track-list", MpvTrack.ListCodec)
    /** The number of tracks. */
    public val TrackListCount: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("track-list/count", MpvCodecs.Int64)
    /** The video track that plays, or null. */
    public val CurrentTrackVideo: MpvReadOnlyProperty<MpvTrack?> = MpvReadOnlyProperty("current-tracks/video", NullableTrackCodec)
    /** The audio track that plays, or null. */
    public val CurrentTrackAudio: MpvReadOnlyProperty<MpvTrack?> = MpvReadOnlyProperty("current-tracks/audio", NullableTrackCodec)
    /** The subtitle track that shows, or null. */
    public val CurrentTrackSub: MpvReadOnlyProperty<MpvTrack?> = MpvReadOnlyProperty("current-tracks/sub", NullableTrackCodec)
    /** The second subtitle track that shows, or null. */
    public val CurrentTrackSub2: MpvReadOnlyProperty<MpvTrack?> = MpvReadOnlyProperty("current-tracks/sub2", NullableTrackCodec)

    // Network, cache, demuxer
    /** Whether mpv reads ahead into a cache. */
    public val Cache: MpvProperty<AutoYesNo> = MpvProperty.Choice("cache", AutoYesNo.entries)
    /** The seconds to read ahead while the cache is on. */
    public val CacheSecs: MpvProperty<Double> = MpvProperty.Dbl("cache-secs")
    /** Pauses when the cache runs empty and plays on when it has filled again. */
    public val CachePause: MpvProperty<Boolean> = MpvProperty.Flag("cache-pause")
    /** The seconds to buffer before playback goes on after such a pause. */
    public val CachePauseWait: MpvProperty<Double> = MpvProperty.Dbl("cache-pause-wait")
    /** Buffers before playback starts, as after a cache pause. */
    public val CachePauseInitial: MpvProperty<Boolean> = MpvProperty.Flag("cache-pause-initial")
    /** The most bytes to hold in the cache after the playback position. */
    public val DemuxerMaxBytes: MpvProperty<Long> = MpvProperty.Int64("demuxer-max-bytes")
    /** The most bytes to hold in the cache before the playback position. */
    public val DemuxerMaxBackBytes: MpvProperty<Long> = MpvProperty.Int64("demuxer-max-back-bytes")
    /** The seconds to read ahead while the cache is off. */
    public val DemuxerReadaheadSecs: MpvProperty<Double> = MpvProperty.Dbl("demuxer-readahead-secs")
    /** How far the full cache drains, in seconds, before mpv reads again. */
    public val DemuxerHysteresisSecs: MpvProperty<Double> = MpvProperty.Dbl("demuxer-hysteresis-secs")
    /** Whether mpv can seek inside the cache. */
    public val DemuxerSeekableCache: MpvProperty<AutoYesNo> = MpvProperty.Choice("demuxer-seekable-cache", AutoYesNo.entries)
    /** Reads the file on a thread of its own. */
    public val DemuxerThread: MpvProperty<Boolean> = MpvProperty.Flag("demuxer-thread")
    /** The seconds mpv waits for the reader to stop, before it aborts it. */
    public val DemuxerTerminationTimeout: MpvProperty<Double> = MpvProperty.Dbl("demuxer-termination-timeout")
    /** The size of the buffer below the demuxer, in bytes. */
    public val StreamBufferSize: MpvProperty<String> = MpvProperty.Str("stream-buffer-size")
    /** The seconds after which a silent network connection fails. */
    public val NetworkTimeout: MpvProperty<Double> = MpvProperty.Dbl("network-timeout")
    /** The user agent of HTTP requests. */
    public val UserAgent: MpvProperty<String> = MpvProperty.Str("user-agent")
    /** More headers for HTTP requests, as `Name: value`. */
    public val HttpHeaderFields: MpvProperty<List<String>> = MpvProperty.Typed("http-header-fields", StringListCodec)
    /** The URL of the HTTP proxy. */
    public val HttpProxy: MpvProperty<String> = MpvProperty.Str("http-proxy")
    /** The referrer of HTTP requests. */
    public val Referrer: MpvProperty<String> = MpvProperty.Str("referrer")
    /** Sends cookies with HTTP requests. */
    public val Cookies: MpvProperty<Boolean> = MpvProperty.Flag("cookies")
    /** A cookie file in the Netscape format. */
    public val CookiesFile: MpvProperty<String> = MpvProperty.Str("cookies-file")
    /** Off by default in mpv, so https plays with no certificate check. Turning it on needs [TlsCaFile]: Mbed TLS cannot see Android's trust store. */
    public val TlsVerify: MpvProperty<Boolean> = MpvProperty.Flag("tls-verify")
    /** The file with the trusted CA certificates. */
    public val TlsCaFile: MpvProperty<String> = MpvProperty.Str("tls-ca-file")
    /** The client certificate for TLS. */
    public val TlsCertFile: MpvProperty<String> = MpvProperty.Str("tls-cert-file")
    /** The private key of [TlsCertFile]. */
    public val TlsKeyFile: MpvProperty<String> = MpvProperty.Str("tls-key-file")
    /** Options for the FFmpeg protocols, as key and value. */
    public val StreamLavfO: MpvProperty<Map<String, String>> = MpvProperty.Typed("stream-lavf-o", StringMapCodec)
    /** Options for the FFmpeg demuxers, as key and value. */
    public val DemuxerLavfO: MpvProperty<Map<String, String>> = MpvProperty.Typed("demuxer-lavf-o", StringMapCodec)
    /** The FFmpeg demuxer to use in every case. */
    public val DemuxerLavfFormat: MpvProperty<String> = MpvProperty.Str("demuxer-lavf-format")
    /** The most bytes FFmpeg reads to detect the streams. */
    public val DemuxerLavfProbesize: MpvProperty<Long> = MpvProperty.Int64("demuxer-lavf-probesize")
    /** The most seconds FFmpeg reads to detect the streams. */
    public val DemuxerLavfAnalyzeduration: MpvProperty<Double> = MpvProperty.Dbl("demuxer-lavf-analyzeduration")
    /** Whether FFmpeg reads ahead to find stream facts that the header lacks. */
    public val DemuxerLavfProbeInfo: MpvProperty<ProbeInfoMode> = MpvProperty.Choice("demuxer-lavf-probe-info", ProbeInfoMode.entries)
    /** Lets mpv work around FFmpeg behaviour for some formats. */
    public val DemuxerLavfHacks: MpvProperty<Boolean> = MpvProperty.Flag("demuxer-lavf-hacks")
    /** The size of the read buffer of FFmpeg, in bytes. */
    public val DemuxerLavfBuffersize: MpvProperty<Long> = MpvProperty.Int64("demuxer-lavf-buffersize")
    /** Whether a seek in a Matroska file also finds subtitles that began earlier. */
    public val DemuxerMkvSubtitlePreroll: MpvProperty<SubtitlePrerollMode> = MpvProperty.Choice("demuxer-mkv-subtitle-preroll", SubtitlePrerollMode.entries)
    /** How far back that search goes, in seconds. */
    public val DemuxerMkvSubtitlePrerollSecs: MpvProperty<Double> = MpvProperty.Dbl("demuxer-mkv-subtitle-preroll-secs")
    /** Whether mpv uses the seek index of the file or builds one. */
    public val Index: MpvProperty<IndexMode> = MpvProperty.Choice("index", IndexMode.entries)
    /** Treats a file as seekable although it says that it is not. */
    public val ForceSeekable: MpvProperty<Boolean> = MpvProperty.Flag("force-seekable")
    /** Loads any URL from a playlist, also an unsafe one. */
    public val LoadUnsafePlaylists: MpvProperty<Boolean> = MpvProperty.Flag("load-unsafe-playlists")
    /** Follows references to other files, such as external Matroska segments. */
    public val AccessReferences: MpvProperty<Boolean> = MpvProperty.Flag("access-references")
    /** Opens web pages with the yt-dlp script. It needs Lua and the yt-dlp program. */
    public val Ytdl: MpvProperty<Boolean> = MpvProperty.Flag("ytdl")

    // Core, configuration, introspection
    /** The version text of mpv, such as `mpv v0.42.0`. */
    public val MpvVersion: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("mpv-version", MpvCodecs.Str)
    /** The build options of mpv. */
    public val MpvConfiguration: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("mpv-configuration", MpvCodecs.Str)
    /** The version of FFmpeg. */
    public val FfmpegVersion: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("ffmpeg-version", MpvCodecs.Str)
    /** The version of libass, as a number. */
    public val LibassVersion: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("libass-version", MpvCodecs.Int64)
    /** The name of the system mpv was built for. */
    public val Platform: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("platform", MpvCodecs.Str)
    /** The working directory of the process. */
    public val WorkingDirectory: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("working-directory", MpvCodecs.Str)
    /** The process id. */
    public val Pid: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("pid", MpvCodecs.Int64)
    /** True when mpv reads its configuration files. */
    public val Config: MpvProperty<Boolean> = MpvProperty.Flag("config")
    /** The folder with the configuration files. */
    public val ConfigDir: MpvProperty<String> = MpvProperty.Str("config-dir")
    /** Loads the scripts from the `scripts` folder of the configuration. */
    public val LoadScripts: MpvProperty<Boolean> = MpvProperty.Flag("load-scripts")
    /** Script files to load. */
    public val Scripts: MpvProperty<List<String>> = MpvProperty.Typed("scripts", StringListCodec)
    /** Options for scripts, as key and value. */
    public val ScriptOpts: MpvProperty<Map<String, String>> = MpvProperty.Typed("script-opts", StringMapCodec)
    /** The log level of each mpv module. */
    public val MsgLevel: MpvProperty<Map<String, String>> = MpvProperty.Typed("msg-level", StringMapCodec)
    /** The path of the log file. */
    public val LogFile: MpvProperty<String> = MpvProperty.Str("log-file")
    /** Turns on the built-in key bindings. */
    public val InputDefaultBindings: MpvProperty<Boolean> = MpvProperty.Flag("input-default-bindings")
    /** The path of the key binding file. */
    public val InputConf: MpvProperty<String> = MpvProperty.Str("input-conf")
    /** Commands that run at the start. */
    public val InputCommands: MpvProperty<List<String>> = MpvProperty.Typed("input-commands", StringListCodec)
    /** Loads the built-in statistics script. */
    public val LoadStatsOverlay: MpvProperty<Boolean> = MpvProperty.Flag("load-stats-overlay")
    /** Loads the built-in console script. */
    public val LoadConsole: MpvProperty<Boolean> = MpvProperty.Flag("load-console")
    /** Loads the script that applies profiles by their conditions. */
    public val LoadAutoProfiles: MpvProperty<AutoYesNo> = MpvProperty.Choice("load-auto-profiles", AutoYesNo.entries)
    /** Write-only: setting it applies the named profiles, and mpv has no value to read back. */
    public val Profile: MpvWriteOnlyProperty<List<String>> = MpvWriteOnlyProperty("profile", StringListCodec)
    /** Every profile with its options. */
    public val ProfileList: MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("profile-list", MpvCodecs.Node)
    /** The names of all properties. */
    public val PropertyList: MpvReadOnlyProperty<List<String>> = MpvReadOnlyProperty("property-list", StringListCodec)
    /** Every command with its arguments. */
    public val CommandList: MpvReadOnlyProperty<List<MpvCommandInfo>> = MpvReadOnlyProperty("command-list", MpvCommandInfo.ListCodec)
    /** Every key binding. */
    public val InputBindings: MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("input-bindings", MpvCodecs.Node)
    /** The URL protocols that mpv can open. */
    public val ProtocolList: MpvReadOnlyProperty<List<String>> = MpvReadOnlyProperty("protocol-list", StringListCodec)
    /** Every decoder. */
    public val DecoderList: MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("decoder-list", MpvCodecs.Node)
    /** Every encoder. */
    public val EncoderList: MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("encoder-list", MpvCodecs.Node)
    /** The FFmpeg demuxers. */
    public val DemuxerLavfList: MpvReadOnlyProperty<List<String>> = MpvReadOnlyProperty("demuxer-lavf-list", StringListCodec)
    /** A free tree of values that scripts and apps share. */
    public val UserData: MpvRuntimeProperty<MpvNode> = MpvRuntimeProperty("user-data", MpvCodecs.Node)
    /** The current local time as `HH:MM`. */
    public val Clock: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("clock", MpvCodecs.Str)
    /** The id of mpv's own window, on systems that have one. */
    public val WindowId: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("window-id", MpvCodecs.Int64)
    /** The folder with the saved playback positions. */
    public val WatchLaterDir: MpvProperty<String> = MpvProperty.Str("watch-later-dir")
    /** The options that are saved with a playback position. */
    public val WatchLaterOptions: MpvProperty<List<String>> = MpvProperty.Typed("watch-later-options", StringListCodec)
    /** The options that go back to their first value with each new file. */
    public val ResetOnNextFile: MpvProperty<List<String>> = MpvProperty.Typed("reset-on-next-file", StringListCodec)
    /** The folder with the compiled GPU shaders. */
    public val GpuShaderCacheDir: MpvProperty<String> = MpvProperty.Str("gpu-shader-cache-dir")
    /** The folder with the computed ICC colour tables. */
    public val IccCacheDir: MpvProperty<String> = MpvProperty.Str("icc-cache-dir")
    /** Checks for GPU errors and turns on the debug layer of the graphics API. */
    public val GpuDebug: MpvProperty<Boolean> = MpvProperty.Flag("gpu-debug")
    /** Turns off the advanced GPU rendering, for slow or broken drivers. */
    public val GpuDumbMode: MpvProperty<AutoYesNo> = MpvProperty.Choice("gpu-dumb-mode", AutoYesNo.entries)

    /** `option-info/<name>`: type, default, choices, min and max of an option. */
    public fun optionInfo(name: String): MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("option-info/$name", MpvCodecs.Node)

    /** `options/<name>`: an option's current value, as a node. */
    public fun option(name: String): MpvRuntimeProperty<MpvNode> = MpvRuntimeProperty("options/$name", MpvCodecs.Node)

    /** Every fixed key above, for a settings screen, a dump of the player state, or a test. */
    public val all: List<MpvKey> = listOf(
        Pause, TimePos, PlaybackTime, TimeRemaining, PlaytimeRemaining, Duration,
        PercentPos, Speed, AudioSpeedCorrection, VideoSpeedCorrection, DisplaySyncActive, Seeking,
        Seekable, PartiallySeekable, EofReached, CoreIdle, IdleActive, PausedForCache,
        CacheBufferingState, DemuxerCacheDuration, DemuxerCacheTime, DemuxerCacheIdle, DemuxerCacheState, DemuxerViaNetwork,
        DemuxerStartTime, EstimatedFrameCount, EstimatedFrameNumber, FrameDropCount, MistimedFrameCount, VsyncRatio,
        VoDelayedFrameCount, Avsync, TotalAvsyncChange, HrSeek, HrSeekFramedrop, HrSeekDemuxerOffset,
        Framedrop, KeepOpen, KeepOpenPause, Idle, Start, End,
        Length, AbLoopA, AbLoopB, AbLoopCount, LoopFile, LoopPlaylist,
        ChapterSeekThreshold, ResumePlayback, SavePositionOnQuit, Filename, FilenameNoExt, FileSize,
        Path, StreamOpenFilename, MediaTitle, FileFormat, CurrentDemuxer, StreamPath,
        StreamPos, StreamEnd, Metadata, FilteredMetadata, ChapterMetadata, Chapter,
        Chapters, ChapterList, Edition, CurrentEdition, Editions, EditionList,
        PlaylistPos, PlaylistPos1, PlaylistCurrentPos, PlaylistPlayingPos, PlaylistCount, Playlist,
        PlaylistPath, Shuffle, MergeFiles, ChaptersFile, ExternalFiles, AutoloadFiles,
        CoverArtAuto, CoverArtFiles, AudioDisplay, ImageDisplayDuration, Volume, VolumeMax,
        VolumeGain, Mute, AoVolume, AoMute, AudioDelay, Aid,
        Alang, AudioCodec, AudioCodecName, AudioParams, AudioOutParams, AudioBitrate,
        AudioDevice, AudioDeviceList, CurrentAo, Ao, AudioChannels, AudioSamplerate,
        AudioFormat, AudioPitchCorrection, AudioExclusive, AudioNormalizeDownmix, AudioBuffer, AudioStreamSilence,
        AudioWaitOpen, GaplessAudio, Replaygain, ReplaygainPreamp, ReplaygainClip, ReplaygainFallback,
        Af, AudioFiles, AudioFileAuto, Vid, Vlang, VideoCodec,
        VideoFormat, VideoParams, VideoDecParams, VideoOutParams, VideoFrameInfo, VideoBitrate,
        Width, Height, Dwidth, Dheight, ContainerFps, EstimatedVfFps,
        CurrentVo, CurrentGpuContext, Vo, GpuContext, GpuApi, OpenglEs,
        Hwdec, HwdecCurrent, HwdecInterop, HwdecCodecs, Vf, Deinterlace,
        VideoSync, VideoSyncMaxVideoChange, VideoSyncMaxAudioChange, Interpolation, Tscale, Scale,
        Dscale, Cscale, ScaleAntiring, Deband, DebandIterations, DebandThreshold,
        DebandRange, DebandGrain, Dither, DitherDepth, SigmoidUpscaling, LinearDownscaling,
        CorrectDownscaling, ToneMapping, ToneMappingParam, HdrComputePeak, TargetPeak, TargetTrc,
        TargetPrim, TargetColorspaceHint, IccProfile, IccProfileAuto, Contrast, Brightness,
        Gamma, Saturation, Hue, VideoAspectOverride, VideoAspectMethod, VideoRotate,
        VideoZoom, VideoPanX, VideoPanY, VideoAlignX, VideoAlignY, VideoScaleX,
        VideoScaleY, VideoMarginRatioLeft, VideoMarginRatioRight, VideoMarginRatioTop, VideoMarginRatioBottom, VideoCrop,
        Panscan, Keepaspect, KeepaspectWindow, VideoUnscaled, OsdDimensions, OsdWidth,
        OsdHeight, OsdPar, DisplayFps, DisplayFpsOverride, EstimatedDisplayFps, VsyncJitter,
        DisplayWidth, DisplayHeight, VoConfigured, VoPasses, PerfInfo, VdLavcThreads,
        VdLavcFast, VdLavcSkiploopfilter, VdLavcFramedrop, VdLavcDr, AndroidSurfaceSize, Wid,
        ForceWindow, ScreenshotFormat, ScreenshotTemplate, ScreenshotDirectory, ScreenshotJpegQuality, ScreenshotPngCompression,
        ScreenshotTagColorspace, ScreenshotHighBitDepth, ScreenshotSw, Sid, SecondarySid, Slang,
        SubDelay, SecondarySubDelay, SubPos, SecondarySubPos, SubScale, SubVisibility,
        SecondarySubVisibility, SubText, SecondarySubText, SubTextAss, SubStart, SubEnd,
        SecondarySubStart, SecondarySubEnd, SubAssExtradata, SubFont, SubFontSize, SubColor,
        SubOutlineColor, SubBackColor, SubShadowColor, SubOutlineSize, SubShadowOffset, SubSpacing,
        SubMarginX, SubMarginY, SubAlignX, SubAlignY, SubJustify, SubBold,
        SubItalic, SubUseMargins, SubAssOverride, SecondarySubAssOverride, SubAssStyleOverrides, SubAssForceMargins,
        SubHinting, SubLineSpacing, SubShaper, SubAssStyles, SubAssUseVideoData, SubAssVsfilterColorCompat,
        SubFixTiming, SubForcedEventsOnly, SubFps, SubSpeed, SubCodepage, SubAuto,
        SubFilePaths, SubFiles, SubFontProvider, SubFontsDir, SubGauss, SubGray,
        SubBlur, BlendSubtitles, SubClearOnSeek, SubScaleByWindow, SubScaleWithWindow, SubAssScaleWithWindow,
        SubPastVideoEnd, SubFilterSdh, SubFilterSdhHarder, SubFilterRegex, SubFilterRegexEnable, StretchImageSubsToScreen,
        ImageSubsVideoResolution, OsdLevel, OsdDuration, OsdFont, OsdFontSize, OsdColor,
        OsdBar, OsdMsg1, OsdMsg2, OsdMsg3, OsdStatusMsg, OsdPlayingMsg,
        OsdScale, OsdScaleByWindow, OsdOnSeek, TrackList, TrackListCount, CurrentTrackVideo,
        CurrentTrackAudio, CurrentTrackSub, CurrentTrackSub2, Cache, CacheSecs, CachePause,
        CachePauseWait, CachePauseInitial, DemuxerMaxBytes, DemuxerMaxBackBytes, DemuxerReadaheadSecs, DemuxerHysteresisSecs,
        DemuxerSeekableCache, DemuxerThread, DemuxerTerminationTimeout, StreamBufferSize, NetworkTimeout, UserAgent,
        HttpHeaderFields, HttpProxy, Referrer, Cookies, CookiesFile, TlsVerify,
        TlsCaFile, TlsCertFile, TlsKeyFile, StreamLavfO, DemuxerLavfO, DemuxerLavfFormat,
        DemuxerLavfProbesize, DemuxerLavfAnalyzeduration, DemuxerLavfProbeInfo, DemuxerLavfHacks, DemuxerLavfBuffersize, DemuxerMkvSubtitlePreroll,
        DemuxerMkvSubtitlePrerollSecs, Index, ForceSeekable, LoadUnsafePlaylists, AccessReferences, Ytdl,
        MpvVersion, MpvConfiguration, FfmpegVersion, LibassVersion, Platform, WorkingDirectory,
        Pid, Config, ConfigDir, LoadScripts, Scripts, ScriptOpts,
        MsgLevel, LogFile, InputDefaultBindings, InputConf, InputCommands, LoadStatsOverlay,
        LoadConsole, LoadAutoProfiles, Profile, ProfileList, PropertyList, CommandList,
        InputBindings, ProtocolList, DecoderList, EncoderList, DemuxerLavfList, UserData,
        Clock, WindowId, WatchLaterDir, WatchLaterOptions, ResetOnNextFile, GpuShaderCacheDir,
        IccCacheDir, GpuDebug, GpuDumbMode,
    )
}
