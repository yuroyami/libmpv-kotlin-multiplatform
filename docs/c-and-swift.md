# mpv for C and Swift

An app that is not in Kotlin can use the same mpv build. Each GitHub release has these files:

| File | Holds |
|---|---|
| `libmpv-macos-arm64.tar.gz`, `libmpv-linux-x64.tar.gz`, `libmpv-linux-arm64.tar.gz`, `libmpv-windows-x64.tar.gz` | One shared library, the C headers, a pkg-config file, a CMake package, the licences and `BUILD-INFO.txt` |
| `Libmpv.xcframework.zip` | The same library as a framework for macOS arm64, iOS arm64 and the arm64 iOS simulator |

FFmpeg and the other dependencies are inside the library. It exports the functions of `client.h`, `render.h`, `render_gl.h` and `stream_cb.h`, and nothing else. [mpv's own documentation](https://mpv.io/manual/stable/#embedding-into-other-programs-libmpv) explains the API.

## C with CMake

Unpack the archive and pass its folder to CMake:

```cmake
find_package(mpv 2 CONFIG REQUIRED)
target_link_libraries(app PRIVATE mpv::mpv)
```

```bash
cmake -B build -DCMAKE_PREFIX_PATH=/path/to/libmpv-linux-x64
```

On Windows, ship `bin/libmpv-2.dll` beside the program. `lib/libmpv.dll.a` and `lib/mpv.lib` are the same import library under two names.

## C with pkg-config

```bash
export PKG_CONFIG_PATH=/path/to/libmpv-linux-x64/lib/pkgconfig
cc main.c $(pkg-config --cflags --libs mpv) -Wl,-rpath,/path/to/libmpv-linux-x64/lib -o app
```

`verification/c` is a complete program that CI builds and runs on each desktop platform.

On Linux, the library loads `libstdc++.so.6`, `libatomic.so.1` and `libz.so.1` from the system.

## Swift

Add the XCFramework to an Xcode project with "Embed & Sign", or name it in a `Package.swift`:

```swift
.binaryTarget(name: "Libmpv", path: "Libmpv.xcframework")
```

Then `import Libmpv` gives Swift the C API. `verification/swift` is a complete project. CI plays a clip with it on macOS, and compiles it for iOS and the iOS simulator. Nobody has sent an app with this framework to the App Store yet.

There is no Swift API on top of the C API yet.

## What an app must do

- mpv returns no core under a numeric locale other than C. Call `setlocale(LC_NUMERIC, "C")` before `mpv_create` if your app sets a locale.
- For https, set `tls-verify=yes`, and set `tls-ca-file` to a file of trusted certificates. mpv does not check certificates by default, and the build holds no list of its own.
- The library is LGPL-3.0-or-later. Ship the texts in `licenses`, and let a user replace the library. [Licensing](licensing.md) has the details.
