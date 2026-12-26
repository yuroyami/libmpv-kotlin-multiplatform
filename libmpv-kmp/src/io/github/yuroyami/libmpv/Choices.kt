package io.github.yuroyami.libmpv

/*
 * One enum per mpv option that takes a fixed set of strings, written from mpv's option tables and
 * checked against mpv itself by MpvCatalogTest, which reads option-info/<name>/choices on a device.
 */

/** For options that take `auto`, `yes` or `no`. */
public enum class AutoYesNo(override val mpvName: String) : MpvChoice {
    Auto("auto"),
    Yes("yes"),
    No("no"),
}

/** `deinterlace`: when mpv removes interlacing. */
public enum class DeinterlaceMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Yes("yes"),
    Auto("auto"),
}

/** `keep-open`: what mpv does at the end of a file. */
public enum class KeepOpenMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Yes("yes"),
    Always("always"),
}

/** `idle`: whether the core stays alive with nothing to play. */
public enum class IdleMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Yes("yes"),
    Once("once"),
}

/** `hr-seek`: when a seek goes to the exact frame, not to a keyframe. */
public enum class HrSeekMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Yes("yes"),
    Absolute("absolute"),
    Default("default"),
}

/** `framedrop`: where mpv drops frames when it falls behind. */
public enum class FramedropMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Vo("vo"),
    Decoder("decoder"),
    DecoderPlusVo("decoder+vo"),
}

/** `video-sync`: which clock the video follows. */
public enum class VideoSyncMode(override val mpvName: String) : MpvChoice {
    Audio("audio"),
    DisplayResample("display-resample"),
    DisplayResampleVdrop("display-resample-vdrop"),
    DisplayResampleDesync("display-resample-desync"),
    DisplayTempo("display-tempo"),
    DisplayVdrop("display-vdrop"),
    DisplayAdrop("display-adrop"),
    DisplayDesync("display-desync"),
    Desync("desync"),
}

/** `scale`, `cscale` and `dscale`: the filter that resizes the picture. */
public enum class Scaler(override val mpvName: String) : MpvChoice {
    Bilinear("bilinear"),
    BicubicFast("bicubic_fast"),
    Oversample("oversample"),
    Spline16("spline16"),
    Spline36("spline36"),
    Spline64("spline64"),
    Sinc("sinc"),
    Lanczos("lanczos"),
    Ginseng("ginseng"),
    Bicubic("bicubic"),
    Hermite("hermite"),
    CatmullRom("catmull_rom"),
    Mitchell("mitchell"),
    Robidoux("robidoux"),
    Robidouxsharp("robidouxsharp"),
    Box("box"),
    Nearest("nearest"),
    Triangle("triangle"),
    Gaussian("gaussian"),
    Jinc("jinc"),
    EwaLanczos("ewa_lanczos"),
    EwaHanning("ewa_hanning"),
    EwaGinseng("ewa_ginseng"),
    EwaLanczossharp("ewa_lanczossharp"),
    EwaLanczos4sharpest("ewa_lanczos4sharpest"),
    EwaLanczossoft("ewa_lanczossoft"),
    Haasnsoft("haasnsoft"),
    EwaRobidoux("ewa_robidoux"),
    EwaRobidouxsharp("ewa_robidouxsharp"),
    Bartlett("bartlett"),
    Cosine("cosine"),
    Hanning("hanning"),
    Tukey("tukey"),
    Hamming("hamming"),
    Quadric("quadric"),
    Welch("welch"),
    Kaiser("kaiser"),
    Blackman("blackman"),
    Sphinx("sphinx"),
}

/** `tscale`: the filter between frames for `interpolation`. */
public enum class TemporalScaler(override val mpvName: String) : MpvChoice {
    Oversample("oversample"),
    Linear("linear"),
    Spline16("spline16"),
    Spline36("spline36"),
    Spline64("spline64"),
    Sinc("sinc"),
    Lanczos("lanczos"),
    Ginseng("ginseng"),
    Bicubic("bicubic"),
    Hermite("hermite"),
    CatmullRom("catmull_rom"),
    Mitchell("mitchell"),
    Robidoux("robidoux"),
    Robidouxsharp("robidouxsharp"),
    Box("box"),
    Nearest("nearest"),
    Triangle("triangle"),
    Gaussian("gaussian"),
    Bartlett("bartlett"),
    Cosine("cosine"),
    Hanning("hanning"),
    Tukey("tukey"),
    Hamming("hamming"),
    Quadric("quadric"),
    Welch("welch"),
    Kaiser("kaiser"),
    Blackman("blackman"),
    Sphinx("sphinx"),
    Jinc("jinc"),
}

/** `dither`: the dithering method. */
public enum class DitherMode(override val mpvName: String) : MpvChoice {
    Fruit("fruit"),
    Ordered("ordered"),
    ErrorDiffusion("error-diffusion"),
    No("no"),
}

/** `tone-mapping`: how mpv fits HDR into the range of the display. */
public enum class ToneMapping(override val mpvName: String) : MpvChoice {
    Auto("auto"),
    Clip("clip"),
    Mobius("mobius"),
    Reinhard("reinhard"),
    Hable("hable"),
    Gamma("gamma"),
    Linear("linear"),
    Spline("spline"),
    Bt2390("bt.2390"),
    Bt2446a("bt.2446a"),
    St2094_40("st2094-40"),
    St2094_10("st2094-10"),
}

/** `target-trc`: the transfer function of the display. */
public enum class TransferCharacteristic(override val mpvName: String) : MpvChoice {
    Auto("auto"),
    Bt1886("bt.1886"),
    Srgb("srgb"),
    Linear("linear"),
    Gamma1_8("gamma1.8"),
    Gamma2_0("gamma2.0"),
    Gamma2_2("gamma2.2"),
    Gamma2_4("gamma2.4"),
    Gamma2_6("gamma2.6"),
    Gamma2_8("gamma2.8"),
    Prophoto("prophoto"),
    Pq("pq"),
    Hlg("hlg"),
    VLog("v-log"),
    SLog1("s-log1"),
    SLog2("s-log2"),
    St428("st428"),
}

/** `target-prim`: the colour primaries of the display. */
public enum class ColorPrimaries(override val mpvName: String) : MpvChoice {
    Auto("auto"),
    Bt601_525("bt.601-525"),
    Bt601_625("bt.601-625"),
    Bt709("bt.709"),
    Bt2020("bt.2020"),
    Bt470m("bt.470m"),
    Apple("apple"),
    Adobe("adobe"),
    Prophoto("prophoto"),
    Cie1931("cie1931"),
    DciP3("dci-p3"),
    DisplayP3("display-p3"),
    VGamut("v-gamut"),
    SGamut("s-gamut"),
    Ebu3213("ebu3213"),
    FilmC("film-c"),
    AcesAp0("aces-ap0"),
    AcesAp1("aces-ap1"),
}

/** `gpu-api`: the graphics API. */
public enum class GpuApi(override val mpvName: String) : MpvChoice {
    Auto("auto"),
    Opengl("opengl"),
}

/** `opengl-es`: whether mpv uses OpenGL ES. */
public enum class OpenglEsMode(override val mpvName: String) : MpvChoice {
    Auto("auto"),
    Yes("yes"),
    No("no"),
}

/** `video-aspect-method`: where the aspect ratio comes from. */
public enum class AspectMethod(override val mpvName: String) : MpvChoice {
    Bitstream("bitstream"),
    Container("container"),
    /** Square pixels: the aspect ratio in the file is ignored. */
    Ignore("ignore"),
}

/** `video-unscaled`: whether the picture keeps its own size. */
public enum class VideoUnscaledMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Yes("yes"),
    DownscaleBig("downscale-big"),
}

/** `force-window`: whether mpv opens a window with no video. */
public enum class ForceWindowMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Yes("yes"),
    Immediate("immediate"),
}

/** `screenshot-format`: the file type of a screenshot. */
public enum class ScreenshotFormat(override val mpvName: String) : MpvChoice {
    Jpg("jpg"),
    Jpeg("jpeg"),
    Png("png"),
    Webp("webp"),
    Jxl("jxl"),
    Avif("avif"),
}

/** The pixel format of [MpvCommands.screenshotRaw]. */
public enum class ScreenshotRawFormat(override val mpvName: String) : MpvChoice {
    Bgr0("bgr0"),
    Bgra("bgra"),
    Rgba("rgba"),
    Rgba64("rgba64"),
}

/** The horizontal place of the subtitles or the OSD text. */
public enum class HorizontalAlign(override val mpvName: String) : MpvChoice {
    Left("left"),
    Center("center"),
    Right("right"),
}

/** The vertical place of the subtitles or the OSD text. */
public enum class VerticalAlign(override val mpvName: String) : MpvChoice {
    Top("top"),
    Center("center"),
    Bottom("bottom"),
}

/** `sub-justify`: how the lines of a subtitle line up. */
public enum class Justify(override val mpvName: String) : MpvChoice {
    Auto("auto"),
    Left("left"),
    Center("center"),
    Right("right"),
}

/** `sub-ass-override`: how far your subtitle style replaces the one in an ASS file. */
public enum class SubAssOverrideMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Yes("yes"),
    Scale("scale"),
    Force("force"),
    Strip("strip"),
}

/** `sub-hinting`: the font hinting of the subtitles. */
public enum class SubHinting(override val mpvName: String) : MpvChoice {
    None("none"),
    Light("light"),
    Normal("normal"),
    Native("native"),
}

/** `sub-shaper`: how the subtitle text is shaped. */
public enum class SubShaper(override val mpvName: String) : MpvChoice {
    Simple("simple"),
    Complex("complex"),
}

/** `sub-ass-use-video-data`: which video properties libass may use for ASS files. */
public enum class SubAssUseVideoData(override val mpvName: String) : MpvChoice {
    None("none"),
    AspectRatio("aspect-ratio"),
    All("all"),
}

/** `sub-ass-vsfilter-color-compat`: how mpv corrects the colours of ASS subtitles. */
public enum class VsfilterColorCompat(override val mpvName: String) : MpvChoice {
    No("no"),
    Basic("basic"),
    Full("full"),
    Force601("force-601"),
}

/** `sub-auto`, `audio-file-auto` and `cover-art-auto`: which files beside the video mpv loads. */
public enum class AutoloadMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Exact("exact"),
    Fuzzy("fuzzy"),
    All("all"),
}

/** `sub-font-provider`: where libass finds fonts. */
public enum class SubFontProvider(override val mpvName: String) : MpvChoice {
    Auto("auto"),
    None("none"),
    Fontconfig("fontconfig"),
}

/** `blend-subtitles`: whether mpv draws the subtitles into the video frame. */
public enum class BlendSubtitlesMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Yes("yes"),
    Video("video"),
}

/** `osd-on-seek`: what the OSD shows during a seek. */
public enum class OsdOnSeekMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Bar("bar"),
    Msg("msg"),
    MsgBar("msg-bar"),
}

/** `gapless-audio`: whether the audio device stays open between files. */
public enum class GaplessAudioMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Yes("yes"),
    Weak("weak"),
}

/** `replaygain`: which volume tags mpv applies. */
public enum class ReplaygainMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Track("track"),
    Album("album"),
}

/** `audio-display`: whether mpv shows the picture of an audio file. */
public enum class AudioDisplayMode(override val mpvName: String) : MpvChoice {
    No("no"),
    EmbeddedFirst("embedded-first"),
    ExternalFirst("external-first"),
}

/** `demuxer-lavf-probe-info`: whether FFmpeg reads into the file for stream details. */
public enum class ProbeInfoMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Yes("yes"),
    Auto("auto"),
    Nostreams("nostreams"),
}

/** `demuxer-mkv-subtitle-preroll`: whether a seek also finds subtitles that started before. */
public enum class SubtitlePrerollMode(override val mpvName: String) : MpvChoice {
    No("no"),
    Yes("yes"),
    Index("index"),
}

/** `index`: whether mpv uses the seek index of the file. */
public enum class IndexMode(override val mpvName: String) : MpvChoice {
    Default("default"),
    Recreate("recreate"),
}

/** What [MpvCommands.loadFile] does with the playlist. */
public enum class LoadFileMode(override val mpvName: String) : MpvChoice {
    Replace("replace"),
    Append("append"),
    AppendPlay("append-play"),
    InsertNext("insert-next"),
    InsertNextPlay("insert-next-play"),
    InsertAt("insert-at"),
    InsertAtPlay("insert-at-play"),
}

/** What [MpvCommands.loadList] does with the playlist. */
public enum class LoadListMode(override val mpvName: String) : MpvChoice {
    Replace("replace"),
    Append("append"),
    AppendPlay("append-play"),
    InsertNext("insert-next"),
    InsertNextPlay("insert-next-play"),
    InsertAt("insert-at"),
    InsertAtPlay("insert-at-play"),
}

/** What the number of [MpvCommands.seek] means. */
public enum class SeekMode(override val mpvName: String) : MpvChoice {
    Relative("relative"),
    Absolute("absolute"),
    AbsolutePercent("absolute-percent"),
    RelativePercent("relative-percent"),
}

/** Whether [MpvCommands.seek] goes to a keyframe or to the exact frame. */
public enum class SeekPrecision(override val mpvName: String) : MpvChoice {
    Default(""),
    Keyframes("keyframes"),
    Exact("exact"),
}

/** What [MpvCommands.revertSeek] does. */
public enum class RevertSeekMode(override val mpvName: String) : MpvChoice {
    Mark("mark"),
    MarkPermanent("mark-permanent"),
}

/** How [MpvCommands.frameStep] moves. */
public enum class FrameStepMode(override val mpvName: String) : MpvChoice {
    Play("play"),
    Seek("seek"),
    Mute("mute"),
}

/** The direction of [MpvCommands.cycle]. */
public enum class CycleDirection(override val mpvName: String) : MpvChoice {
    Up("up"),
    Down("down"),
}

/** What a screenshot contains. */
public enum class ScreenshotMode(override val mpvName: String) : MpvChoice {
    Subtitles("subtitles"),
    Video("video"),
    Window("window"),
}

/** What [MpvCommands.playlistNext] and [MpvCommands.playlistPrev] do at the end of the playlist. */
public enum class PlaylistNextMode(override val mpvName: String) : MpvChoice {
    Weak("weak"),
    Force("force"),
}

/** Whether mpv selects an added track. */
public enum class SubAddMode(override val mpvName: String) : MpvChoice {
    Select("select"),
    Auto("auto"),
    Cached("cached"),
}

/** The primary or the secondary subtitles. */
public enum class SubtitleSlot(override val mpvName: String) : MpvChoice {
    Primary("primary"),
    Secondary("secondary"),
}

/** Whether [MpvCommands.rescanExternalFiles] selects the default tracks again. */
public enum class RescanMode(override val mpvName: String) : MpvChoice {
    Reselect("reselect"),
    KeepSelection("keep-selection"),
}

/** How [MpvCommands.vf] and [MpvCommands.af] change the filter chain. */
public enum class FilterOperation(override val mpvName: String) : MpvChoice {
    Set("set"),
    Add("add"),
    Toggle("toggle"),
    Remove("remove"),
    Clr("clr"),
    Pre("pre"),
    Help("help"),
}

/** Whether [MpvCommands.applyProfile] applies or restores a profile. */
public enum class ApplyProfileMode(override val mpvName: String) : MpvChoice {
    Apply("apply"),
    Restore("restore"),
}

/** How [MpvCommands.changeList] changes the list. */
public enum class ChangeListOp(override val mpvName: String) : MpvChoice {
    Set("set"),
    Append("append"),
    Add("add"),
    Pre("pre"),
    Clr("clr"),
    Remove("remove"),
    Toggle("toggle"),
}

/** The text format of [MpvCommands.osdOverlay]. */
public enum class OsdOverlayFormat(override val mpvName: String) : MpvChoice {
    AssEvents("ass-events"),
    None("none"),
}

/** The kind of a track. */
public enum class TrackType(override val mpvName: String) : MpvChoice {
    Video("video"),
    Audio("audio"),
    Sub("sub"),
}
