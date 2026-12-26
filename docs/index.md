# libmpv-kotlin-multiplatform

libmpv for Kotlin Multiplatform: Android, iOS, macOS, and the desktop JVM on macOS, Linux and Windows. mpv, FFmpeg, libass, libplacebo and their dependencies come prebuilt behind a typed Kotlin API. Android shows video through the GPU. The other platforms show it in a native view or in a Compose canvas, drawn on the CPU, from the next release on. Releases up to 0.3.0 are for Android only.

The artifacts are on Maven Central:

```kotlin
implementation("io.github.yuroyami:libmpv-kmp:0.4.0")
```

- [The typed API](typed-api.md): `Mpv`, the catalogs, events as flows, playback state, streams and hooks.
- [Getting started](getting-started.md): the dependency, the call order, the two things every app must supply (a CA bundle and a subtitle font), and the desktop JVM, macOS and iOS.
- [Choosing a surface](choosing-a-surface.md): the ways to show the video on each platform, and what each costs.
- [The Compose canvas](compose-canvas.md): experimental; mpv drawn as a plain Compose image.
- [Building the natives](building-natives.md): the scripts, the pins, the cache, and how CI runs them.
- [Releasing](releasing.md): how a version reaches Maven Central.
- [Licensing](licensing.md): what is Apache-2.0, what is GPL, what is LGPL, and what that means for an app.
- [API reference](https://yuroyami.github.io/libmpv-kotlin-multiplatform/api/): every public declaration.
