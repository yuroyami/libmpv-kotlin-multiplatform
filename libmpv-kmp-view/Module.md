# Module libmpv-kmp-view

`MpvView`, a native view that shows mpv's video, for Android, iOS, macOS and the desktop JVM. On Android mpv draws into a `SurfaceView` or a `TextureView`. On the other platforms mpv draws with OpenGL, and the view falls back to pixel frames of mpv's software renderer. The Android part also holds the typed `MpvOptions`.

The pages show the Android view and the desktop view. On macOS and iOS, `MpvView` takes the same arguments, and its `view` property is the native view to add to your window.
