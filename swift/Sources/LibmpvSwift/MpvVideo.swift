import LibmpvKmp
import SwiftUI

/// Shows the video of a core in SwiftUI. It wraps `MpvView`, and it does not own the core.
///
/// Initialise the core first, and keep it open for as long as this view is on screen.
public struct MpvVideo {
    private let mpv: Mpv
    private let scale: FrameScale

    public init(_ mpv: Mpv, scale: FrameScale = .fit) {
        self.mpv = mpv
        self.scale = scale
    }

    /// Holds the `MpvView` between the updates of SwiftUI.
    public final class Coordinator {
        fileprivate let video: MpvView

        fileprivate init(_ video: MpvView) { self.video = video }
    }

    public func makeCoordinator() -> Coordinator {
        #if os(macOS)
        Coordinator(MpvView(mpv: mpv, scale: scale, renderer: .opengl))
        #else
        Coordinator(MpvView(mpv: mpv, scale: scale, renderer: .opengl, decodeInBackground: false))
        #endif
    }
}

#if os(macOS)
extension MpvVideo: NSViewRepresentable {
    public func makeNSView(context: Context) -> NSView { context.coordinator.video.view }

    public func updateNSView(_ view: NSView, context: Context) {}

    public static func dismantleNSView(_ view: NSView, coordinator: Coordinator) { coordinator.video.close() }
}
#else
extension MpvVideo: UIViewRepresentable {
    public func makeUIView(context: Context) -> UIView { context.coordinator.video.view }

    public func updateUIView(_ view: UIView, context: Context) {}

    public static func dismantleUIView(_ view: UIView, coordinator: Coordinator) { coordinator.video.close() }
}
#endif
