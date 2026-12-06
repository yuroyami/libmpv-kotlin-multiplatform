# Module libmpv-kmp-canvas

`MpvCanvas`, mpv drawn as an ordinary Compose image through mpv's render API. Android draws through the GPU. The desktop JVM, macOS and iOS draw pixel frames of mpv's software renderer into a KiteCanvas `LiveImage`.

Experimental: no 1080p file has been measured on a phone yet. `docs/compose-canvas.md` holds the numbers measured so far and the numbers the canvas has to reach.
