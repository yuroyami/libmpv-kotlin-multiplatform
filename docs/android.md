# Android

mpv for Android 5.0 (API 21) and newer, on arm64-v8a, armeabi-v7a, x86_64 and x86.

## The dependency

Add the artifact that matches how you show video. It brings the core and the native libraries:

```kotlin
dependencies {
    implementation("io.github.yuroyami:libmpv-kmp-compose:0.4.0")   // MpvSurface and MpvPlayer, from API 24
    // or
    implementation("io.github.yuroyami:libmpv-kmp-view:0.4.0")      // MpvView, from API 21
}
```

The app needs compile SDK 35 or newer. To play network streams, declare `<uses-permission android:name="android.permission.INTERNET" />`.

## Play a video

```kotlin
val view = MpvView(context)
view.initialize(MpvOptions())
view.playFile(url)

// When the screen goes away:
view.destroy()
```

In Compose:

```kotlin
val mpv = rememberMpv(MpvOptions())
MpvSurface(mpv, Modifier.fillMaxSize())
LaunchedEffect(mpv) { mpv.command(MpvCommands.loadFile(url)) }
```

- [Choosing a surface](choosing-a-surface.md) compares `SurfaceView`, `TextureView` and the Compose canvas.
- [Getting started](getting-started.md#the-call-order) has the call order for an app that drives `Mpv` itself, and the options that `MpvOptions` sets.

## Ship it

- Ship an app bundle, so each phone downloads the libraries of its own ABI only. One ABI is about 15 MB to download.
- You need no ProGuard rules. The artifacts bring their own.
- The libraries are LGPL and separate files, so a closed-source app can ship them: [Licensing](licensing.md#android). A GPL build with a few more filters exists too.
