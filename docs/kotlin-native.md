# Kotlin/Native on Linux and Windows

mpv for Kotlin/Native programs on Linux (x64 and arm64) and Windows (x64), without a JVM. These targets have the core and no view. For a desktop app with a window toolkit, the [desktop JVM](desktop-jvm.md) has more.

## The dependency

```kotlin
kotlin {
    linuxX64(); linuxArm64(); mingwX64()
    sourceSets.commonMain.dependencies {
        implementation("io.github.yuroyami:libmpv-kmp:0.4.0")
    }
}
```

## Play a file

```kotlin
val mpv = Mpv.create()
mpv.initialize().getOrThrow()
mpv.command(MpvCommands.loadFile("/path/to/music.flac")).getOrThrow()
```

This plays the sound. For the picture, draw with `MpvRenderContext`: `createSoftware` gives pixels, and `createOpenGl` draws into a framebuffer of your own OpenGL context.

## Ship it on Linux

mpv is inside the program. The program loads these libraries from the system: glibc with `libcrypt.so.1`, `libstdc++.so.6`, `libatomic.so.1`, `libgcc_s.so.1` and `libz.so.1`. On Ubuntu, `libcrypt1`, `libstdc++6`, `libatomic1` and `zlib1g` hold them. An https stream needs the CA file of the system, which `ca-certificates` installs.

## Ship it on Windows

The program loads `libmpv-2.dll`. Take it from `bin` in `libmpv-windows-x64.tar.gz` on the release page of the same version, and ship it beside the program: [mpv for C and Swift](c-and-swift.md).
