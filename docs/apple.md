# iOS, tvOS and macOS

mpv for Kotlin Multiplatform apps on iOS, tvOS and macOS (Apple silicon). mpv is linked into your app, so there is no framework to embed. For an app in Swift alone, read [mpv for C and Swift](c-and-swift.md).

## The dependency

```kotlin
kotlin {
    iosArm64(); iosSimulatorArm64(); macosArm64(); tvosArm64()
    sourceSets.commonMain.dependencies {
        implementation("io.github.yuroyami:libmpv-kmp-view:0.4.0")
    }
}
```

`libmpv-kmp-compose` has `MpvSurface` for iOS. Compose on native macOS cannot host it, so use `MpvCanvas` of `libmpv-kmp-canvas` there. tvOS and the iOS simulator on Intel Macs have `MpvView` and no Compose artifact.

## Play a video

`MpvView` holds a `UIView` on iOS and tvOS, and an `NSView` on macOS. Use it on the main thread:

```kotlin
val mpv = Mpv.create().apply { initialize().getOrThrow() }
val video = MpvView(mpv)
parent.addSubview(video.view)
mpv.command(MpvCommands.loadFile(path))

// When the screen goes away:
video.close()
mpv.close()
```

In Compose on iOS:

```kotlin
val mpv = rememberMpv { core -> core.setOption("hwdec", "auto-copy").getOrThrow() }
MpvSurface(mpv, Modifier.fillMaxSize())
LaunchedEffect(mpv) { mpv.command(MpvCommands.loadFile(path)) }
```

`sample-ios` is a complete iOS app.

## Things to know

- For hardware decoding, set the option `hwdec` to `auto-copy` before `initialize`.
- In the background, iOS allows no drawing. `MpvView` turns the video track off there, and the sound goes on if the app asks for it: [The background on iOS](choosing-a-surface.md#the-background-on-ios).
- The builds for iOS and tvOS have no Lua, so mpv scripts do not run there.
- https uses Mozilla's list of certificate authorities, which is inside the library: [Certificates](getting-started.md#certificates-and-fonts).
- Nobody has played a video on a real iPhone or Apple TV with this library yet. [Platforms](platforms.md) says what is tested.

## Ship it

The library is LGPL and linked statically. Your users must be able to relink the app against a changed mpv, and the App Store makes that hard to offer. Read [Licensing](licensing.md#the-desktop-jvm-and-the-apple-platforms) before you ship.
