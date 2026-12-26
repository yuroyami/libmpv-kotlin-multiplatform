# Packaging a desktop app

A desktop app needs one native library beside its jars: `libmpv_kmp_jni`. It holds mpv, FFmpeg and everything they need. This page shows how to place it in an installer with `jpackage` or with Compose Desktop.

The `jpackage` steps ran on macOS (Apple silicon) with the `sample-desktop` module. The Windows, Linux and Compose Desktop steps, and signing with a Developer ID, are not tested yet.

## How the library is found

The first use of mpv loads the library. It looks in three places, in this order:

1. The full path in the system property `libmpv-kmp.jni.path`.
2. The folders of `java.library.path`.
3. The copy inside a natives jar on the class path, such as `libmpv-kmp-macos-arm64-natives.jar`. It extracts the copy to a temporary folder.

During development the third way needs no setup. For a packaged app, use the second way and take the library out of the jar:

- The app starts faster, because it does not extract about 30 MB at each start.
- On macOS, the library is signed with the rest of the app.

| System | Jar | Folder in the jar | File |
|---|---|---|---|
| macOS, Apple silicon | `libmpv-kmp-macos-arm64-natives` | `libmpv-kmp-native/macos-arm64` | `libmpv_kmp_jni.dylib` |
| Linux, x64 | `libmpv-kmp-linux-x64-natives` | `libmpv-kmp-native/linux-x64` | `libmpv_kmp_jni.so` |
| Linux, arm64 | `libmpv-kmp-linux-arm64-natives` | `libmpv-kmp-native/linux-arm64` | `libmpv_kmp_jni.so` |
| Windows, x64 | `libmpv-kmp-windows-x64-natives` | `libmpv-kmp-native/windows-x64` | `mpv_kmp_jni.dll` |

## jpackage

Put all jars of your app in one folder, here `input`. Then replace the natives jar of your system with the library inside it. This example is for macOS:

```bash
unzip -j input/libmpv-kmp-macos-arm64-natives-*.jar 'libmpv-kmp-native/macos-arm64/libmpv_kmp_jni.dylib' -d input
rm input/libmpv-kmp-macos-arm64-natives-*.jar
```

Build the package. `$APPDIR` is a word that the app launcher replaces with its own folder, so keep the single quotes:

```bash
jpackage --type app-image --name MyPlayer \
  --input input --main-jar my-app.jar --main-class com.example.MainKt \
  --java-options '-Djava.library.path=$APPDIR' \
  --dest out
```

Replace `app-image` with `dmg`, `pkg`, `msi`, `exe`, `deb` or `rpm` to get an installer. `jpackage` builds only for the system it runs on.

## Compose Desktop

Compose Desktop calls `jpackage` for you. Put the library in a resources folder for each system:

```text
my-app/native/macos-arm64/libmpv_kmp_jni.dylib
my-app/native/linux-x64/libmpv_kmp_jni.so
my-app/native/windows-x64/mpv_kmp_jni.dll
```

Then name the folder, and point `java.library.path` at the place where it lands in the app:

```kotlin
compose.desktop {
    application {
        mainClass = "com.example.MainKt"
        jvmArgs += "-Djava.library.path=\$APPDIR/resources"
        nativeDistributions {
            appResourcesRootDir.set(project.layout.projectDirectory.dir("native"))
        }
    }
}
```

`$APPDIR` exists only in a packaged app. With `./gradlew run`, the loader does not find the folder and uses the natives jar, so keep that dependency.

## Signing on macOS

Pass your certificate to `jpackage`. It signs the app and the native library inside it:

```bash
jpackage --type dmg --name MyPlayer \
  --input input --main-jar my-app.jar --main-class com.example.MainKt \
  --java-options '-Djava.library.path=$APPDIR' \
  --mac-sign --mac-signing-key-user-name "Your Name (TEAMID)" \
  --dest out
```

Take the library out of the jar first, as shown above. `jpackage` does not sign files inside a jar, and Apple's notary service rejects an app with an unsigned library.

Send the result to Apple, then attach the answer to the file:

```bash
xcrun notarytool submit out/MyPlayer-1.0.dmg --keychain-profile my-profile --wait
xcrun stapler staple out/MyPlayer-1.0.dmg
```

The library needs macOS 12 or newer.

## What the library needs from the system

- **macOS and Windows:** only libraries that are part of the system. On Windows that includes the Universal C Runtime, which Windows 10 and newer have.
- **Linux:** glibc, `libstdc++.so.6`, `libz.so.1` and `libatomic.so.1`. Add `libstdc++6`, `zlib1g` and `libatomic1` to the dependencies of a `.deb` package. Fonts for subtitles come from the fontconfig files of the system.

## Licence

The library is LGPL-3.0-or-later. Your app may keep its own licence, but it has duties towards its users. Read [Licensing](licensing.md) before you ship.
