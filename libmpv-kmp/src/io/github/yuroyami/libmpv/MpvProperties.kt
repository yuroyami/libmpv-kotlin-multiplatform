package io.github.yuroyami.libmpv

/*
 * Every mpv property and option this library names, with the type mpv gives it. The class of a key says
 * what it can do: an MpvProperty is an option (Mpv.setOption before initialize, Mpv.set after it), an
 * MpvRuntimeProperty can be set only on a running core, an MpvReadOnlyProperty only reports, and the one
 * MpvWriteOnlyProperty (profile) has no value to read. MpvCatalogTest checks each name and each class
 * against mpv's own property-list and option-info.
 */
public object MpvProperties {

    // Playback and timing
    public val Pause: MpvProperty<Boolean> = MpvProperty.Flag("pause")
    public val TimePos: MpvRuntimeProperty<Double> = MpvRuntimeProperty("time-pos", MpvCodecs.Dbl)
    public val PlaybackTime: MpvRuntimeProperty<Double> = MpvRuntimeProperty("playback-time", MpvCodecs.Dbl)
    public val TimeRemaining: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("time-remaining", MpvCodecs.Dbl)
    public val PlaytimeRemaining: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("playtime-remaining", MpvCodecs.Dbl)
    public val Duration: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("duration", MpvCodecs.Dbl)
    public val PercentPos: MpvRuntimeProperty<Double> = MpvRuntimeProperty("percent-pos", MpvCodecs.Dbl)
    public val Speed: MpvProperty<Double> = MpvProperty.Dbl("speed")
    public val AudioSpeedCorrection: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("audio-speed-correction", MpvCodecs.Dbl)
    public val VideoSpeedCorrection: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("video-speed-correction", MpvCodecs.Dbl)
    public val DisplaySyncActive: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("display-sync-active", MpvCodecs.Flag)
    public val Seeking: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("seeking", MpvCodecs.Flag)
    public val Seekable: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("seekable", MpvCodecs.Flag)
    public val PartiallySeekable: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("partially-seekable", MpvCodecs.Flag)
    public val EofReached: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("eof-reached", MpvCodecs.Flag)
    public val CoreIdle: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("core-idle", MpvCodecs.Flag)
    public val IdleActive: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("idle-active", MpvCodecs.Flag)
    public val PausedForCache: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("paused-for-cache", MpvCodecs.Flag)
    public val CacheBufferingState: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("cache-buffering-state", MpvCodecs.Int64)
    public val DemuxerCacheDuration: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("demuxer-cache-duration", MpvCodecs.Dbl)
    public val DemuxerCacheTime: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("demuxer-cache-time", MpvCodecs.Dbl)
    public val DemuxerCacheIdle: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("demuxer-cache-idle", MpvCodecs.Flag)
    public val DemuxerCacheState: MpvReadOnlyProperty<DemuxerCacheState> = MpvReadOnlyProperty("demuxer-cache-state", io.github.yuroyami.libmpv.DemuxerCacheState.Codec)
    public val DemuxerViaNetwork: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("demuxer-via-network", MpvCodecs.Flag)
    public val DemuxerStartTime: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("demuxer-start-time", MpvCodecs.Dbl)
    public val EstimatedFrameCount: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("estimated-frame-count", MpvCodecs.Int64)
    public val EstimatedFrameNumber: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("estimated-frame-number", MpvCodecs.Int64)
    public val FrameDropCount: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("frame-drop-count", MpvCodecs.Int64)
    public val MistimedFrameCount: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("mistimed-frame-count", MpvCodecs.Int64)
    public val VsyncRatio: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("vsync-ratio", MpvCodecs.Dbl)
    public val VoDelayedFrameCount: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("vo-delayed-frame-count", MpvCodecs.Int64)
    public val Avsync: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("avsync", MpvCodecs.Dbl)
    public val TotalAvsyncChange: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("total-avsync-change", MpvCodecs.Dbl)
    public val HrSeek: MpvProperty<HrSeekMode> = MpvProperty.Choice("hr-seek", HrSeekMode.entries)
    public val HrSeekFramedrop: MpvProperty<Boolean> = MpvProperty.Flag("hr-seek-framedrop")
    public val HrSeekDemuxerOffset: MpvProperty<Double> = MpvProperty.Dbl("hr-seek-demuxer-offset")
    public val Framedrop: MpvProperty<FramedropMode> = MpvProperty.Choice("framedrop", FramedropMode.entries)
    public val KeepOpen: MpvProperty<KeepOpenMode> = MpvProperty.Choice("keep-open", KeepOpenMode.entries)
    public val KeepOpenPause: MpvProperty<Boolean> = MpvProperty.Flag("keep-open-pause")
    public val Idle: MpvProperty<IdleMode> = MpvProperty.Choice("idle", IdleMode.entries)
    public val Start: MpvProperty<String> = MpvProperty.Str("start")
    public val End: MpvProperty<String> = MpvProperty.Str("end")
    public val Length: MpvProperty<String> = MpvProperty.Str("length")
    public val AbLoopA: MpvProperty<AbLoopPoint> = MpvProperty.Typed("ab-loop-a", AbLoopPoint.Codec)
    public val AbLoopB: MpvProperty<AbLoopPoint> = MpvProperty.Typed("ab-loop-b", AbLoopPoint.Codec)
    public val AbLoopCount: MpvProperty<LoopCount> = MpvProperty.Typed("ab-loop-count", LoopCount.AbLoopCodec)
    public val LoopFile: MpvProperty<LoopCount> = MpvProperty.Typed("loop-file", LoopCount.Codec)
    public val LoopPlaylist: MpvProperty<LoopCount> = MpvProperty.Typed("loop-playlist", LoopCount.Codec)
    public val ChapterSeekThreshold: MpvProperty<Double> = MpvProperty.Dbl("chapter-seek-threshold")
    public val ResumePlayback: MpvProperty<Boolean> = MpvProperty.Flag("resume-playback")
    public val SavePositionOnQuit: MpvProperty<Boolean> = MpvProperty.Flag("save-position-on-quit")

    // File, playlist, chapters, editions
    public val Filename: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("filename", MpvCodecs.Str)
    public val FilenameNoExt: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("filename/no-ext", MpvCodecs.Str)
    public val FileSize: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("file-size", MpvCodecs.Int64)
    public val Path: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("path", MpvCodecs.Str)
    public val StreamOpenFilename: MpvRuntimeProperty<String> = MpvRuntimeProperty("stream-open-filename", MpvCodecs.Str)
    public val MediaTitle: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("media-title", MpvCodecs.Str)
    public val FileFormat: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("file-format", MpvCodecs.Str)
    public val CurrentDemuxer: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("current-demuxer", MpvCodecs.Str)
    public val StreamPath: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("stream-path", MpvCodecs.Str)
    public val StreamPos: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("stream-pos", MpvCodecs.Int64)
    public val StreamEnd: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("stream-end", MpvCodecs.Int64)
    public val Metadata: MpvReadOnlyProperty<Map<String, String>> = MpvReadOnlyProperty("metadata", StringMapCodec)
    public val FilteredMetadata: MpvReadOnlyProperty<Map<String, String>> = MpvReadOnlyProperty("filtered-metadata", StringMapCodec)
    public val ChapterMetadata: MpvReadOnlyProperty<Map<String, String>> = MpvReadOnlyProperty("chapter-metadata", StringMapCodec)
    public val Chapter: MpvRuntimeProperty<Long> = MpvRuntimeProperty("chapter", MpvCodecs.Int64)
    public val Chapters: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("chapters", MpvCodecs.Int64)
    public val ChapterList: MpvRuntimeProperty<List<MpvChapter>> = MpvRuntimeProperty("chapter-list", MpvChapter.ListCodec)
    public val Edition: MpvProperty<EditionSelection> = MpvProperty.Typed("edition", EditionSelection.Codec)
    public val CurrentEdition: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("current-edition", MpvCodecs.Int64)
    public val Editions: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("editions", MpvCodecs.Int64)
    public val EditionList: MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("edition-list", MpvCodecs.Node)
    public val PlaylistPos: MpvRuntimeProperty<Long> = MpvRuntimeProperty("playlist-pos", MpvCodecs.Int64)
    public val PlaylistPos1: MpvRuntimeProperty<Long> = MpvRuntimeProperty("playlist-pos-1", MpvCodecs.Int64)
    public val PlaylistCurrentPos: MpvRuntimeProperty<Long> = MpvRuntimeProperty("playlist-current-pos", MpvCodecs.Int64)
    public val PlaylistPlayingPos: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("playlist-playing-pos", MpvCodecs.Int64)
    public val PlaylistCount: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("playlist-count", MpvCodecs.Int64)
    public val Playlist: MpvProperty<List<MpvPlaylistEntry>> = MpvProperty.Typed("playlist", MpvPlaylistEntry.ListCodec)
    public val PlaylistPath: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("playlist-path", MpvCodecs.Str)
    public val Shuffle: MpvProperty<Boolean> = MpvProperty.Flag("shuffle")
    public val MergeFiles: MpvProperty<Boolean> = MpvProperty.Flag("merge-files")
    public val ChaptersFile: MpvProperty<String> = MpvProperty.Str("chapters-file")
    public val ExternalFiles: MpvProperty<List<String>> = MpvProperty.Typed("external-files", StringListCodec)
    public val AutoloadFiles: MpvProperty<Boolean> = MpvProperty.Flag("autoload-files")
    public val CoverArtAuto: MpvProperty<AutoloadMode> = MpvProperty.Choice("cover-art-auto", AutoloadMode.entries)
    public val CoverArtFiles: MpvProperty<List<String>> = MpvProperty.Typed("cover-art-files", StringListCodec)
    public val AudioDisplay: MpvProperty<AudioDisplayMode> = MpvProperty.Choice("audio-display", AudioDisplayMode.entries)
    public val ImageDisplayDuration: MpvProperty<String> = MpvProperty.Str("image-display-duration")

    // Audio
    public val Volume: MpvProperty<Double> = MpvProperty.Dbl("volume")
    public val VolumeMax: MpvProperty<Double> = MpvProperty.Dbl("volume-max")
    public val VolumeGain: MpvProperty<Double> = MpvProperty.Dbl("volume-gain")
    public val Mute: MpvProperty<Boolean> = MpvProperty.Flag("mute")
    public val AoVolume: MpvRuntimeProperty<Double> = MpvRuntimeProperty("ao-volume", MpvCodecs.Dbl)
    public val AoMute: MpvRuntimeProperty<Boolean> = MpvRuntimeProperty("ao-mute", MpvCodecs.Flag)
    public val AudioDelay: MpvProperty<Double> = MpvProperty.Dbl("audio-delay")
    public val Aid: MpvProperty<TrackSelection> = MpvProperty.Typed("aid", TrackSelection.Codec)
    public val Alang: MpvProperty<List<String>> = MpvProperty.Typed("alang", StringListCodec)
    public val AudioCodec: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("audio-codec", MpvCodecs.Str)
    public val AudioCodecName: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("audio-codec-name", MpvCodecs.Str)
    public val AudioParams: MpvReadOnlyProperty<AudioParams> = MpvReadOnlyProperty("audio-params", io.github.yuroyami.libmpv.AudioParams.Codec)
    public val AudioOutParams: MpvReadOnlyProperty<AudioParams> = MpvReadOnlyProperty("audio-out-params", io.github.yuroyami.libmpv.AudioParams.Codec)
    public val AudioBitrate: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("audio-bitrate", MpvCodecs.Int64)
    public val AudioDevice: MpvProperty<String> = MpvProperty.Str("audio-device")
    public val AudioDeviceList: MpvReadOnlyProperty<List<MpvAudioDevice>> = MpvReadOnlyProperty("audio-device-list", MpvAudioDevice.ListCodec)
    public val CurrentAo: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("current-ao", MpvCodecs.Str)
    public val Ao: MpvProperty<String> = MpvProperty.Typed("ao", SettingsNamesCodec)
    public val AudioChannels: MpvProperty<String> = MpvProperty.Str("audio-channels")
    public val AudioSamplerate: MpvProperty<Long> = MpvProperty.Int64("audio-samplerate")
    public val AudioFormat: MpvProperty<String> = MpvProperty.Str("audio-format")
    public val AudioPitchCorrection: MpvProperty<Boolean> = MpvProperty.Flag("audio-pitch-correction")
    public val AudioExclusive: MpvProperty<Boolean> = MpvProperty.Flag("audio-exclusive")
    public val AudioNormalizeDownmix: MpvProperty<Boolean> = MpvProperty.Flag("audio-normalize-downmix")
    public val AudioBuffer: MpvProperty<Double> = MpvProperty.Dbl("audio-buffer")
    public val AudioStreamSilence: MpvProperty<Boolean> = MpvProperty.Flag("audio-stream-silence")
    public val AudioWaitOpen: MpvProperty<Double> = MpvProperty.Dbl("audio-wait-open")
    public val GaplessAudio: MpvProperty<GaplessAudioMode> = MpvProperty.Choice("gapless-audio", GaplessAudioMode.entries)
    public val Replaygain: MpvProperty<ReplaygainMode> = MpvProperty.Choice("replaygain", ReplaygainMode.entries)
    public val ReplaygainPreamp: MpvProperty<Double> = MpvProperty.Dbl("replaygain-preamp")
    public val ReplaygainClip: MpvProperty<Boolean> = MpvProperty.Flag("replaygain-clip")
    public val ReplaygainFallback: MpvProperty<Double> = MpvProperty.Dbl("replaygain-fallback")
    /** A filter list. Write a string such as `lavfi=[loudnorm]`; it reads back as a list of maps. */
    public val Af: MpvProperty<MpvNode> = MpvProperty.Node("af")
    public val AudioFiles: MpvProperty<List<String>> = MpvProperty.Typed("audio-files", StringListCodec)
    public val AudioFileAuto: MpvProperty<AutoloadMode> = MpvProperty.Choice("audio-file-auto", AutoloadMode.entries)

    // Video
    public val Vid: MpvProperty<TrackSelection> = MpvProperty.Typed("vid", TrackSelection.Codec)
    public val Vlang: MpvProperty<List<String>> = MpvProperty.Typed("vlang", StringListCodec)
    public val VideoCodec: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("video-codec", MpvCodecs.Str)
    public val VideoFormat: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("video-format", MpvCodecs.Str)
    public val VideoParams: MpvReadOnlyProperty<VideoParams> = MpvReadOnlyProperty("video-params", io.github.yuroyami.libmpv.VideoParams.Codec)
    public val VideoDecParams: MpvReadOnlyProperty<VideoParams> = MpvReadOnlyProperty("video-dec-params", io.github.yuroyami.libmpv.VideoParams.Codec)
    public val VideoOutParams: MpvReadOnlyProperty<VideoParams> = MpvReadOnlyProperty("video-out-params", io.github.yuroyami.libmpv.VideoParams.Codec)
    public val VideoFrameInfo: MpvReadOnlyProperty<VideoFrameInfo> = MpvReadOnlyProperty("video-frame-info", io.github.yuroyami.libmpv.VideoFrameInfo.Codec)
    public val VideoBitrate: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("video-bitrate", MpvCodecs.Int64)
    public val Width: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("width", MpvCodecs.Int64)
    public val Height: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("height", MpvCodecs.Int64)
    public val Dwidth: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("dwidth", MpvCodecs.Int64)
    public val Dheight: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("dheight", MpvCodecs.Int64)
    public val ContainerFps: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("container-fps", MpvCodecs.Dbl)
    public val EstimatedVfFps: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("estimated-vf-fps", MpvCodecs.Dbl)
    public val CurrentVo: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("current-vo", MpvCodecs.Str)
    public val CurrentGpuContext: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("current-gpu-context", MpvCodecs.Str)
    public val Vo: MpvProperty<VideoOutput> = MpvProperty.Typed("vo", VideoOutput.Codec)
    public val GpuContext: MpvProperty<String> = MpvProperty.Typed("gpu-context", SettingsNamesCodec)
    public val GpuApi: MpvProperty<GpuApi> = MpvProperty.Typed("gpu-api", GpuApiCodec)
    public val OpenglEs: MpvProperty<OpenglEsMode> = MpvProperty.Choice("opengl-es", OpenglEsMode.entries)
    public val Hwdec: MpvProperty<HwdecMode> = MpvProperty.Typed("hwdec", HwdecMode.Codec)
    public val HwdecCurrent: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("hwdec-current", MpvCodecs.Str)
    public val HwdecInterop: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("hwdec-interop", MpvCodecs.Str)
    public val HwdecCodecs: MpvProperty<String> = MpvProperty.Str("hwdec-codecs")
    /** A filter list. Write a string such as `format=yuv420p`; it reads back as a list of maps. */
    public val Vf: MpvProperty<MpvNode> = MpvProperty.Node("vf")
    public val Deinterlace: MpvProperty<DeinterlaceMode> = MpvProperty.Choice("deinterlace", DeinterlaceMode.entries)
    public val VideoSync: MpvProperty<VideoSyncMode> = MpvProperty.Choice("video-sync", VideoSyncMode.entries)
    public val VideoSyncMaxVideoChange: MpvProperty<Double> = MpvProperty.Dbl("video-sync-max-video-change")
    public val VideoSyncMaxAudioChange: MpvProperty<Double> = MpvProperty.Dbl("video-sync-max-audio-change")
    public val Interpolation: MpvProperty<Boolean> = MpvProperty.Flag("interpolation")
    public val Tscale: MpvProperty<TemporalScaler> = MpvProperty.Choice("tscale", TemporalScaler.entries)
    public val Scale: MpvProperty<Scaler> = MpvProperty.Choice("scale", Scaler.entries)
    /** Null means "the same as [Scale]", mpv's empty string. */
    public val Dscale: MpvProperty<Scaler?> = MpvProperty.Typed("dscale", InheritableScalerCodec)
    /** Null means "the same as [Scale]", which is mpv's default. */
    public val Cscale: MpvProperty<Scaler?> = MpvProperty.Typed("cscale", InheritableScalerCodec)
    public val ScaleAntiring: MpvProperty<Double> = MpvProperty.Dbl("scale-antiring")
    public val Deband: MpvProperty<Boolean> = MpvProperty.Flag("deband")
    public val DebandIterations: MpvProperty<Long> = MpvProperty.Int64("deband-iterations")
    public val DebandThreshold: MpvProperty<Double> = MpvProperty.Dbl("deband-threshold")
    public val DebandRange: MpvProperty<Double> = MpvProperty.Dbl("deband-range")
    public val DebandGrain: MpvProperty<Double> = MpvProperty.Dbl("deband-grain")
    public val Dither: MpvProperty<DitherMode> = MpvProperty.Choice("dither", DitherMode.entries)
    public val DitherDepth: MpvProperty<String> = MpvProperty.Str("dither-depth")
    public val SigmoidUpscaling: MpvProperty<Boolean> = MpvProperty.Flag("sigmoid-upscaling")
    public val LinearDownscaling: MpvProperty<Boolean> = MpvProperty.Flag("linear-downscaling")
    public val CorrectDownscaling: MpvProperty<Boolean> = MpvProperty.Flag("correct-downscaling")
    public val ToneMapping: MpvProperty<ToneMapping> = MpvProperty.Choice("tone-mapping", io.github.yuroyami.libmpv.ToneMapping.entries)
    /** Null means `default`: each tone-mapping curve picks its own value. */
    public val ToneMappingParam: MpvProperty<Double?> = MpvProperty.Typed("tone-mapping-param", DefaultableDoubleCodec)
    public val HdrComputePeak: MpvProperty<AutoYesNo> = MpvProperty.Choice("hdr-compute-peak", AutoYesNo.entries)
    public val TargetPeak: MpvProperty<String> = MpvProperty.Str("target-peak")
    public val TargetTrc: MpvProperty<TransferCharacteristic> = MpvProperty.Choice("target-trc", TransferCharacteristic.entries)
    public val TargetPrim: MpvProperty<ColorPrimaries> = MpvProperty.Choice("target-prim", ColorPrimaries.entries)
    public val TargetColorspaceHint: MpvProperty<AutoYesNo> = MpvProperty.Choice("target-colorspace-hint", AutoYesNo.entries)
    public val IccProfile: MpvProperty<String> = MpvProperty.Str("icc-profile")
    public val IccProfileAuto: MpvProperty<Boolean> = MpvProperty.Flag("icc-profile-auto")
    public val Contrast: MpvProperty<Double> = MpvProperty.Dbl("contrast")
    public val Brightness: MpvProperty<Double> = MpvProperty.Dbl("brightness")
    public val Gamma: MpvProperty<Double> = MpvProperty.Dbl("gamma")
    public val Saturation: MpvProperty<Double> = MpvProperty.Dbl("saturation")
    public val Hue: MpvProperty<Double> = MpvProperty.Dbl("hue")
    public val VideoAspectOverride: MpvProperty<AspectOverride> = MpvProperty.Typed("video-aspect-override", AspectOverride.Codec)
    public val VideoAspectMethod: MpvProperty<AspectMethod> = MpvProperty.Choice("video-aspect-method", AspectMethod.entries)
    public val VideoRotate: MpvProperty<VideoRotation> = MpvProperty.Typed("video-rotate", VideoRotation.Codec)
    public val VideoZoom: MpvProperty<Double> = MpvProperty.Dbl("video-zoom")
    public val VideoPanX: MpvProperty<Double> = MpvProperty.Dbl("video-pan-x")
    public val VideoPanY: MpvProperty<Double> = MpvProperty.Dbl("video-pan-y")
    public val VideoAlignX: MpvProperty<Double> = MpvProperty.Dbl("video-align-x")
    public val VideoAlignY: MpvProperty<Double> = MpvProperty.Dbl("video-align-y")
    public val VideoScaleX: MpvProperty<Double> = MpvProperty.Dbl("video-scale-x")
    public val VideoScaleY: MpvProperty<Double> = MpvProperty.Dbl("video-scale-y")
    public val VideoMarginRatioLeft: MpvProperty<Double> = MpvProperty.Dbl("video-margin-ratio-left")
    public val VideoMarginRatioRight: MpvProperty<Double> = MpvProperty.Dbl("video-margin-ratio-right")
    public val VideoMarginRatioTop: MpvProperty<Double> = MpvProperty.Dbl("video-margin-ratio-top")
    public val VideoMarginRatioBottom: MpvProperty<Double> = MpvProperty.Dbl("video-margin-ratio-bottom")
    public val VideoCrop: MpvProperty<String> = MpvProperty.Str("video-crop")
    public val Panscan: MpvProperty<Double> = MpvProperty.Dbl("panscan")
    public val Keepaspect: MpvProperty<Boolean> = MpvProperty.Flag("keepaspect")
    public val KeepaspectWindow: MpvProperty<Boolean> = MpvProperty.Flag("keepaspect-window")
    public val VideoUnscaled: MpvProperty<VideoUnscaledMode> = MpvProperty.Choice("video-unscaled", VideoUnscaledMode.entries)
    public val OsdDimensions: MpvReadOnlyProperty<OsdDimensions> = MpvReadOnlyProperty("osd-dimensions", io.github.yuroyami.libmpv.OsdDimensions.Codec)
    public val OsdWidth: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("osd-width", MpvCodecs.Int64)
    public val OsdHeight: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("osd-height", MpvCodecs.Int64)
    public val OsdPar: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("osd-par", MpvCodecs.Dbl)
    public val DisplayFps: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("display-fps", MpvCodecs.Dbl)
    public val DisplayFpsOverride: MpvProperty<Double> = MpvProperty.Dbl("display-fps-override")
    public val EstimatedDisplayFps: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("estimated-display-fps", MpvCodecs.Dbl)
    public val VsyncJitter: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("vsync-jitter", MpvCodecs.Dbl)
    public val DisplayWidth: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("display-width", MpvCodecs.Int64)
    public val DisplayHeight: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("display-height", MpvCodecs.Int64)
    public val VoConfigured: MpvReadOnlyProperty<Boolean> = MpvReadOnlyProperty("vo-configured", MpvCodecs.Flag)
    public val VoPasses: MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("vo-passes", MpvCodecs.Node)
    public val PerfInfo: MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("perf-info", MpvCodecs.Node)
    public val VdLavcThreads: MpvProperty<Long> = MpvProperty.Int64("vd-lavc-threads")
    public val VdLavcFast: MpvProperty<Boolean> = MpvProperty.Flag("vd-lavc-fast")
    public val VdLavcSkiploopfilter: MpvProperty<String> = MpvProperty.Str("vd-lavc-skiploopfilter")
    public val VdLavcFramedrop: MpvProperty<String> = MpvProperty.Str("vd-lavc-framedrop")
    public val VdLavcDr: MpvProperty<AutoYesNo> = MpvProperty.Choice("vd-lavc-dr", AutoYesNo.entries)
    public val AndroidSurfaceSize: MpvProperty<String> = MpvProperty.Str("android-surface-size")
    public val Wid: MpvProperty<Long> = MpvProperty.Int64("wid")
    public val ForceWindow: MpvProperty<ForceWindowMode> = MpvProperty.Choice("force-window", ForceWindowMode.entries)
    public val ScreenshotFormat: MpvProperty<ScreenshotFormat> = MpvProperty.Choice("screenshot-format", io.github.yuroyami.libmpv.ScreenshotFormat.entries)
    public val ScreenshotTemplate: MpvProperty<String> = MpvProperty.Str("screenshot-template")
    public val ScreenshotDirectory: MpvProperty<String> = MpvProperty.Str("screenshot-directory")
    public val ScreenshotJpegQuality: MpvProperty<Long> = MpvProperty.Int64("screenshot-jpeg-quality")
    public val ScreenshotPngCompression: MpvProperty<Long> = MpvProperty.Int64("screenshot-png-compression")
    public val ScreenshotTagColorspace: MpvProperty<Boolean> = MpvProperty.Flag("screenshot-tag-colorspace")
    public val ScreenshotHighBitDepth: MpvProperty<Boolean> = MpvProperty.Flag("screenshot-high-bit-depth")
    public val ScreenshotSw: MpvProperty<Boolean> = MpvProperty.Flag("screenshot-sw")

    // Subtitles and OSD
    public val Sid: MpvProperty<TrackSelection> = MpvProperty.Typed("sid", TrackSelection.Codec)
    public val SecondarySid: MpvProperty<TrackSelection> = MpvProperty.Typed("secondary-sid", TrackSelection.Codec)
    public val Slang: MpvProperty<List<String>> = MpvProperty.Typed("slang", StringListCodec)
    public val SubDelay: MpvProperty<Double> = MpvProperty.Dbl("sub-delay")
    public val SecondarySubDelay: MpvProperty<Double> = MpvProperty.Dbl("secondary-sub-delay")
    public val SubPos: MpvProperty<Double> = MpvProperty.Dbl("sub-pos")
    public val SecondarySubPos: MpvProperty<Double> = MpvProperty.Dbl("secondary-sub-pos")
    public val SubScale: MpvProperty<Double> = MpvProperty.Dbl("sub-scale")
    public val SubVisibility: MpvProperty<Boolean> = MpvProperty.Flag("sub-visibility")
    public val SecondarySubVisibility: MpvProperty<Boolean> = MpvProperty.Flag("secondary-sub-visibility")
    public val SubText: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("sub-text", MpvCodecs.Str)
    public val SecondarySubText: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("secondary-sub-text", MpvCodecs.Str)
    public val SubTextAss: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("sub-text/ass", MpvCodecs.Str)
    public val SubStart: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("sub-start", MpvCodecs.Dbl)
    public val SubEnd: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("sub-end", MpvCodecs.Dbl)
    public val SecondarySubStart: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("secondary-sub-start", MpvCodecs.Dbl)
    public val SecondarySubEnd: MpvReadOnlyProperty<Double> = MpvReadOnlyProperty("secondary-sub-end", MpvCodecs.Dbl)
    public val SubAssExtradata: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("sub-ass-extradata", MpvCodecs.Str)
    public val SubFont: MpvProperty<String> = MpvProperty.Str("sub-font")
    public val SubFontSize: MpvProperty<Double> = MpvProperty.Dbl("sub-font-size")
    public val SubColor: MpvProperty<String> = MpvProperty.Str("sub-color")
    public val SubOutlineColor: MpvProperty<String> = MpvProperty.Str("sub-outline-color")
    public val SubBackColor: MpvProperty<String> = MpvProperty.Str("sub-back-color")
    public val SubShadowColor: MpvProperty<String> = MpvProperty.Str("sub-shadow-color")
    public val SubOutlineSize: MpvProperty<Double> = MpvProperty.Dbl("sub-outline-size")
    public val SubShadowOffset: MpvProperty<Double> = MpvProperty.Dbl("sub-shadow-offset")
    public val SubSpacing: MpvProperty<Double> = MpvProperty.Dbl("sub-spacing")
    public val SubMarginX: MpvProperty<Long> = MpvProperty.Int64("sub-margin-x")
    public val SubMarginY: MpvProperty<Long> = MpvProperty.Int64("sub-margin-y")
    public val SubAlignX: MpvProperty<HorizontalAlign> = MpvProperty.Choice("sub-align-x", HorizontalAlign.entries)
    public val SubAlignY: MpvProperty<VerticalAlign> = MpvProperty.Choice("sub-align-y", VerticalAlign.entries)
    public val SubJustify: MpvProperty<Justify> = MpvProperty.Choice("sub-justify", Justify.entries)
    public val SubBold: MpvProperty<Boolean> = MpvProperty.Flag("sub-bold")
    public val SubItalic: MpvProperty<Boolean> = MpvProperty.Flag("sub-italic")
    public val SubUseMargins: MpvProperty<Boolean> = MpvProperty.Flag("sub-use-margins")
    public val SubAssOverride: MpvProperty<SubAssOverrideMode> = MpvProperty.Choice("sub-ass-override", SubAssOverrideMode.entries)
    public val SecondarySubAssOverride: MpvProperty<SubAssOverrideMode> = MpvProperty.Choice("secondary-sub-ass-override", SubAssOverrideMode.entries)
    public val SubAssStyleOverrides: MpvProperty<List<String>> = MpvProperty.Typed("sub-ass-style-overrides", StringListCodec)
    public val SubAssForceMargins: MpvProperty<Boolean> = MpvProperty.Flag("sub-ass-force-margins")
    public val SubHinting: MpvProperty<SubHinting> = MpvProperty.Choice("sub-hinting", io.github.yuroyami.libmpv.SubHinting.entries)
    public val SubLineSpacing: MpvProperty<Double> = MpvProperty.Dbl("sub-line-spacing")
    public val SubShaper: MpvProperty<SubShaper> = MpvProperty.Choice("sub-shaper", io.github.yuroyami.libmpv.SubShaper.entries)
    public val SubAssStyles: MpvProperty<String> = MpvProperty.Str("sub-ass-styles")
    public val SubAssUseVideoData: MpvProperty<SubAssUseVideoData> = MpvProperty.Choice("sub-ass-use-video-data", io.github.yuroyami.libmpv.SubAssUseVideoData.entries)
    public val SubAssVsfilterColorCompat: MpvProperty<VsfilterColorCompat> = MpvProperty.Choice("sub-ass-vsfilter-color-compat", VsfilterColorCompat.entries)
    public val SubFixTiming: MpvProperty<Boolean> = MpvProperty.Flag("sub-fix-timing")
    public val SubForcedEventsOnly: MpvProperty<Boolean> = MpvProperty.Flag("sub-forced-events-only")
    public val SubFps: MpvProperty<Double> = MpvProperty.Dbl("sub-fps")
    public val SubSpeed: MpvProperty<Double> = MpvProperty.Dbl("sub-speed")
    public val SubCodepage: MpvProperty<String> = MpvProperty.Str("sub-codepage")
    public val SubAuto: MpvProperty<AutoloadMode> = MpvProperty.Choice("sub-auto", AutoloadMode.entries)
    public val SubFilePaths: MpvProperty<List<String>> = MpvProperty.Typed("sub-file-paths", StringListCodec)
    public val SubFiles: MpvProperty<List<String>> = MpvProperty.Typed("sub-files", StringListCodec)
    public val SubFontProvider: MpvProperty<SubFontProvider> = MpvProperty.Choice("sub-font-provider", io.github.yuroyami.libmpv.SubFontProvider.entries)
    public val SubFontsDir: MpvProperty<String> = MpvProperty.Str("sub-fonts-dir")
    public val SubGauss: MpvProperty<Double> = MpvProperty.Dbl("sub-gauss")
    public val SubGray: MpvProperty<Boolean> = MpvProperty.Flag("sub-gray")
    public val SubBlur: MpvProperty<Double> = MpvProperty.Dbl("sub-blur")
    public val BlendSubtitles: MpvProperty<BlendSubtitlesMode> = MpvProperty.Choice("blend-subtitles", BlendSubtitlesMode.entries)
    public val SubClearOnSeek: MpvProperty<Boolean> = MpvProperty.Flag("sub-clear-on-seek")
    public val SubScaleByWindow: MpvProperty<Boolean> = MpvProperty.Flag("sub-scale-by-window")
    public val SubScaleWithWindow: MpvProperty<Boolean> = MpvProperty.Flag("sub-scale-with-window")
    public val SubAssScaleWithWindow: MpvProperty<Boolean> = MpvProperty.Flag("sub-ass-scale-with-window")
    public val SubPastVideoEnd: MpvProperty<Boolean> = MpvProperty.Flag("sub-past-video-end")
    public val SubFilterSdh: MpvProperty<Boolean> = MpvProperty.Flag("sub-filter-sdh")
    public val SubFilterSdhHarder: MpvProperty<Boolean> = MpvProperty.Flag("sub-filter-sdh-harder")
    public val SubFilterRegex: MpvProperty<List<String>> = MpvProperty.Typed("sub-filter-regex", StringListCodec)
    public val SubFilterRegexEnable: MpvProperty<Boolean> = MpvProperty.Flag("sub-filter-regex-enable")
    public val StretchImageSubsToScreen: MpvProperty<Boolean> = MpvProperty.Flag("stretch-image-subs-to-screen")
    public val ImageSubsVideoResolution: MpvProperty<Boolean> = MpvProperty.Flag("image-subs-video-resolution")
    public val OsdLevel: MpvProperty<Long> = MpvProperty.Int64("osd-level")
    public val OsdDuration: MpvProperty<Long> = MpvProperty.Int64("osd-duration")
    public val OsdFont: MpvProperty<String> = MpvProperty.Str("osd-font")
    public val OsdFontSize: MpvProperty<Double> = MpvProperty.Dbl("osd-font-size")
    public val OsdColor: MpvProperty<String> = MpvProperty.Str("osd-color")
    public val OsdBar: MpvProperty<Boolean> = MpvProperty.Flag("osd-bar")
    public val OsdMsg1: MpvProperty<String> = MpvProperty.Str("osd-msg1")
    public val OsdMsg2: MpvProperty<String> = MpvProperty.Str("osd-msg2")
    public val OsdMsg3: MpvProperty<String> = MpvProperty.Str("osd-msg3")
    public val OsdStatusMsg: MpvProperty<String> = MpvProperty.Str("osd-status-msg")
    public val OsdPlayingMsg: MpvProperty<String> = MpvProperty.Str("osd-playing-msg")
    public val OsdScale: MpvProperty<Double> = MpvProperty.Dbl("osd-scale")
    public val OsdScaleByWindow: MpvProperty<Boolean> = MpvProperty.Flag("osd-scale-by-window")
    public val OsdOnSeek: MpvProperty<OsdOnSeekMode> = MpvProperty.Choice("osd-on-seek", OsdOnSeekMode.entries)

    // Tracks
    public val TrackList: MpvReadOnlyProperty<List<MpvTrack>> = MpvReadOnlyProperty("track-list", MpvTrack.ListCodec)
    public val TrackListCount: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("track-list/count", MpvCodecs.Int64)
    public val CurrentTrackVideo: MpvReadOnlyProperty<MpvTrack?> = MpvReadOnlyProperty("current-tracks/video", NullableTrackCodec)
    public val CurrentTrackAudio: MpvReadOnlyProperty<MpvTrack?> = MpvReadOnlyProperty("current-tracks/audio", NullableTrackCodec)
    public val CurrentTrackSub: MpvReadOnlyProperty<MpvTrack?> = MpvReadOnlyProperty("current-tracks/sub", NullableTrackCodec)
    public val CurrentTrackSub2: MpvReadOnlyProperty<MpvTrack?> = MpvReadOnlyProperty("current-tracks/sub2", NullableTrackCodec)

    // Network, cache, demuxer
    public val Cache: MpvProperty<AutoYesNo> = MpvProperty.Choice("cache", AutoYesNo.entries)
    public val CacheSecs: MpvProperty<Double> = MpvProperty.Dbl("cache-secs")
    public val CachePause: MpvProperty<Boolean> = MpvProperty.Flag("cache-pause")
    public val CachePauseWait: MpvProperty<Double> = MpvProperty.Dbl("cache-pause-wait")
    public val CachePauseInitial: MpvProperty<Boolean> = MpvProperty.Flag("cache-pause-initial")
    public val DemuxerMaxBytes: MpvProperty<Long> = MpvProperty.Int64("demuxer-max-bytes")
    public val DemuxerMaxBackBytes: MpvProperty<Long> = MpvProperty.Int64("demuxer-max-back-bytes")
    public val DemuxerReadaheadSecs: MpvProperty<Double> = MpvProperty.Dbl("demuxer-readahead-secs")
    public val DemuxerHysteresisSecs: MpvProperty<Double> = MpvProperty.Dbl("demuxer-hysteresis-secs")
    public val DemuxerSeekableCache: MpvProperty<AutoYesNo> = MpvProperty.Choice("demuxer-seekable-cache", AutoYesNo.entries)
    public val DemuxerThread: MpvProperty<Boolean> = MpvProperty.Flag("demuxer-thread")
    public val DemuxerTerminationTimeout: MpvProperty<Double> = MpvProperty.Dbl("demuxer-termination-timeout")
    public val StreamBufferSize: MpvProperty<String> = MpvProperty.Str("stream-buffer-size")
    public val NetworkTimeout: MpvProperty<Double> = MpvProperty.Dbl("network-timeout")
    public val UserAgent: MpvProperty<String> = MpvProperty.Str("user-agent")
    public val HttpHeaderFields: MpvProperty<List<String>> = MpvProperty.Typed("http-header-fields", StringListCodec)
    public val HttpProxy: MpvProperty<String> = MpvProperty.Str("http-proxy")
    public val Referrer: MpvProperty<String> = MpvProperty.Str("referrer")
    public val Cookies: MpvProperty<Boolean> = MpvProperty.Flag("cookies")
    public val CookiesFile: MpvProperty<String> = MpvProperty.Str("cookies-file")
    /** Off by default in mpv, so https plays with no certificate check. Turning it on needs [TlsCaFile]: Mbed TLS cannot see Android's trust store. */
    public val TlsVerify: MpvProperty<Boolean> = MpvProperty.Flag("tls-verify")
    public val TlsCaFile: MpvProperty<String> = MpvProperty.Str("tls-ca-file")
    public val TlsCertFile: MpvProperty<String> = MpvProperty.Str("tls-cert-file")
    public val TlsKeyFile: MpvProperty<String> = MpvProperty.Str("tls-key-file")
    public val StreamLavfO: MpvProperty<Map<String, String>> = MpvProperty.Typed("stream-lavf-o", StringMapCodec)
    public val DemuxerLavfO: MpvProperty<Map<String, String>> = MpvProperty.Typed("demuxer-lavf-o", StringMapCodec)
    public val DemuxerLavfFormat: MpvProperty<String> = MpvProperty.Str("demuxer-lavf-format")
    public val DemuxerLavfProbesize: MpvProperty<Long> = MpvProperty.Int64("demuxer-lavf-probesize")
    public val DemuxerLavfAnalyzeduration: MpvProperty<Double> = MpvProperty.Dbl("demuxer-lavf-analyzeduration")
    public val DemuxerLavfProbeInfo: MpvProperty<ProbeInfoMode> = MpvProperty.Choice("demuxer-lavf-probe-info", ProbeInfoMode.entries)
    public val DemuxerLavfHacks: MpvProperty<Boolean> = MpvProperty.Flag("demuxer-lavf-hacks")
    public val DemuxerLavfBuffersize: MpvProperty<Long> = MpvProperty.Int64("demuxer-lavf-buffersize")
    public val DemuxerMkvSubtitlePreroll: MpvProperty<SubtitlePrerollMode> = MpvProperty.Choice("demuxer-mkv-subtitle-preroll", SubtitlePrerollMode.entries)
    public val DemuxerMkvSubtitlePrerollSecs: MpvProperty<Double> = MpvProperty.Dbl("demuxer-mkv-subtitle-preroll-secs")
    public val Index: MpvProperty<IndexMode> = MpvProperty.Choice("index", IndexMode.entries)
    public val ForceSeekable: MpvProperty<Boolean> = MpvProperty.Flag("force-seekable")
    public val LoadUnsafePlaylists: MpvProperty<Boolean> = MpvProperty.Flag("load-unsafe-playlists")
    public val AccessReferences: MpvProperty<Boolean> = MpvProperty.Flag("access-references")
    public val Ytdl: MpvProperty<Boolean> = MpvProperty.Flag("ytdl")

    // Core, configuration, introspection
    public val MpvVersion: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("mpv-version", MpvCodecs.Str)
    public val MpvConfiguration: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("mpv-configuration", MpvCodecs.Str)
    public val FfmpegVersion: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("ffmpeg-version", MpvCodecs.Str)
    public val LibassVersion: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("libass-version", MpvCodecs.Int64)
    public val Platform: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("platform", MpvCodecs.Str)
    public val WorkingDirectory: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("working-directory", MpvCodecs.Str)
    public val Pid: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("pid", MpvCodecs.Int64)
    public val Config: MpvProperty<Boolean> = MpvProperty.Flag("config")
    public val ConfigDir: MpvProperty<String> = MpvProperty.Str("config-dir")
    public val LoadScripts: MpvProperty<Boolean> = MpvProperty.Flag("load-scripts")
    public val Scripts: MpvProperty<List<String>> = MpvProperty.Typed("scripts", StringListCodec)
    public val ScriptOpts: MpvProperty<Map<String, String>> = MpvProperty.Typed("script-opts", StringMapCodec)
    public val MsgLevel: MpvProperty<Map<String, String>> = MpvProperty.Typed("msg-level", StringMapCodec)
    public val LogFile: MpvProperty<String> = MpvProperty.Str("log-file")
    public val InputDefaultBindings: MpvProperty<Boolean> = MpvProperty.Flag("input-default-bindings")
    public val InputConf: MpvProperty<String> = MpvProperty.Str("input-conf")
    public val InputCommands: MpvProperty<List<String>> = MpvProperty.Typed("input-commands", StringListCodec)
    public val LoadStatsOverlay: MpvProperty<Boolean> = MpvProperty.Flag("load-stats-overlay")
    public val LoadConsole: MpvProperty<Boolean> = MpvProperty.Flag("load-console")
    public val LoadAutoProfiles: MpvProperty<AutoYesNo> = MpvProperty.Choice("load-auto-profiles", AutoYesNo.entries)
    /** Write-only: setting it applies the named profiles, and mpv has no value to read back. */
    public val Profile: MpvWriteOnlyProperty<List<String>> = MpvWriteOnlyProperty("profile", StringListCodec)
    public val ProfileList: MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("profile-list", MpvCodecs.Node)
    public val PropertyList: MpvReadOnlyProperty<List<String>> = MpvReadOnlyProperty("property-list", StringListCodec)
    public val CommandList: MpvReadOnlyProperty<List<MpvCommandInfo>> = MpvReadOnlyProperty("command-list", MpvCommandInfo.ListCodec)
    public val InputBindings: MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("input-bindings", MpvCodecs.Node)
    public val ProtocolList: MpvReadOnlyProperty<List<String>> = MpvReadOnlyProperty("protocol-list", StringListCodec)
    public val DecoderList: MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("decoder-list", MpvCodecs.Node)
    public val EncoderList: MpvReadOnlyProperty<MpvNode> = MpvReadOnlyProperty("encoder-list", MpvCodecs.Node)
    public val DemuxerLavfList: MpvReadOnlyProperty<List<String>> = MpvReadOnlyProperty("demuxer-lavf-list", StringListCodec)
    public val UserData: MpvRuntimeProperty<MpvNode> = MpvRuntimeProperty("user-data", MpvCodecs.Node)
    public val Clock: MpvReadOnlyProperty<String> = MpvReadOnlyProperty("clock", MpvCodecs.Str)
    public val WindowId: MpvReadOnlyProperty<Long> = MpvReadOnlyProperty("window-id", MpvCodecs.Int64)
    public val WatchLaterDir: MpvProperty<String> = MpvProperty.Str("watch-later-dir")
    public val WatchLaterOptions: MpvProperty<List<String>> = MpvProperty.Typed("watch-later-options", StringListCodec)
    public val ResetOnNextFile: MpvProperty<List<String>> = MpvProperty.Typed("reset-on-next-file", StringListCodec)
    public val GpuShaderCacheDir: MpvProperty<String> = MpvProperty.Str("gpu-shader-cache-dir")
    public val IccCacheDir: MpvProperty<String> = MpvProperty.Str("icc-cache-dir")
    public val GpuDebug: MpvProperty<Boolean> = MpvProperty.Flag("gpu-debug")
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
