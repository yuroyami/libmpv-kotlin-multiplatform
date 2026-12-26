# Licensing

Three licences apply to what this repository publishes. The repository itself is Apache-2.0. The native libraries are LGPL on every platform. A second set of Android libraries is GPL, and you get it only if you ask for it.

## The repository: Apache-2.0

The Kotlin sources, `BuildInfo`, the JNI sources under `libmpv-kmp-native/native/jni` and `libmpv-kmp-canvas/native`, the build scripts and the samples are licensed under the Apache License 2.0. `MPVLib.kt` and the JNI sources derive from mpv-android, which is MIT; the notice is in `NOTICE`.

## The native libraries: LGPL-3.0-or-later

Every native build that you get by default is an LGPL build:

- mpv is built with `-Dgpl=false`, which leaves out its GPL-only parts. The OpenGL renderer is not one of them.
- FFmpeg is built without `--enable-gpl`, and with `--enable-version3` because Mbed TLS needs it. That makes FFmpeg LGPL-3.0-or-later.
- The other libraries are libass (ISC), libplacebo (LGPL-2.1-or-later), dav1d (BSD-2-Clause), Mbed TLS (Apache-2.0), HarfBuzz (MIT), FreeType (FTL), FriBidi (LGPL-2.1-or-later), libunibreak (zlib), Lua (MIT) and libxml2 (MIT).

The combination can be redistributed under LGPL-3.0-or-later. An app may keep its own code under any licence, but it has duties towards its users: name the libraries, ship their licence texts, and let a user replace them. How a user replaces them differs by platform.

### Android

The Android libraries are separate `.so` files, so your app loads them and does not contain them in its own code. A user who has the APK can replace a file and sign the APK again. The build also holds fontconfig (MIT) and the NDK's libc++ (Apache-2.0 with the LLVM exception).

Versions up to 0.3.0 hold a GPL build on Android. An app that ships one of those versions falls under GPL-3.0-or-later.

### The desktop JVM and the Apple platforms

The desktop JNI libraries (macOS, Linux and Windows) and the Apple klibs link a static mpv tree. A static tree is a folder of static libraries for one platform, built by `buildscripts/buildall.sh --platform`.

- The Linux trees add fontconfig (MIT) and alsa-lib (LGPL-2.1-or-later).
- The Windows tree adds zlib (zlib licence) and the runtime of llvm-mingw (libc++ and libunwind under Apache-2.0 with the LLVM exception, the MinGW-w64 runtime and winpthreads under permissive licences).
- The macOS, iOS, tvOS and Windows klibs also carry Mozilla's list of trusted certificate authorities, as curl publishes it, under MPL-2.0.

Because these libraries are linked statically, the LGPL asks one thing more: the app must let its users relink it against a changed version of the library, for example by offering its object files.

The shared libraries for C and the XCFramework come from the same trees, under the same licence. An app that loads one of them does not need to offer object files, because a user can replace that one file. [mpv for C and Swift](c-and-swift.md) describes these files.

## The GPL variant for Android

`libmpv-kmp-android-natives-gpl` holds a second build of the same nine Android libraries: mpv with `-Dgpl=true` and FFmpeg with `--enable-gpl`. It adds:

- FFmpeg filters that are GPL, such as `eq`, `hqdn3d`, `cropdetect`, `delogo` and `spp`.
- A few rare game audio decoders. FFmpeg builds them only with `--enable-gpl`.
- mpv's DVB input.

[The full list](gpl-only-parts.txt) comes from the two builds, and CI compares it with them.

!!! warning
    An app that ships this variant falls under GPL-3.0-or-later as a whole. It must make its own source code available under terms that fit the GPL.

The variant replaces the default libraries. In Gradle, add this rule to the app module, with the version of `libmpv-kmp` that you use:

```kotlin
configurations.configureEach {
    resolutionStrategy.dependencySubstitution {
        substitute(module("io.github.yuroyami:libmpv-kmp-android-natives"))
            .using(module("io.github.yuroyami:libmpv-kmp-android-natives-gpl:VERSION"))
    }
}
```

Do not add the variant as a normal dependency. The app would then have both builds, and the Android Gradle plugin stops with `2 files found with path 'lib/arm64-v8a/libavcodec.so'`.

## The source offer

Every GitHub release carries the mpv, FFmpeg and alsa-lib source tarballs for the exact tags that were built. `SOURCES.txt` names the tag of every other library, and `BUILD-INFO.txt` inside each zip and each tree names its commit. The POM of every published version declares the licences.
