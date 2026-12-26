import KotlinModules
import SwiftUI

/// Plays the clip of the other samples. The first launch argument can name another file or URL.
@main
struct SampleApp: App {
    private let url = CommandLine.arguments.dropFirst().first { !$0.hasPrefix("-") }
        ?? "https://media.w3.org/2010/05/sintel/trailer.mp4"

    var body: some Scene {
        WindowGroup { SampleScreen(url: url).ignoresSafeArea() }
    }
}

private struct SampleScreen: UIViewControllerRepresentable {
    let url: String

    func makeUIViewController(context: Context) -> UIViewController {
        SampleViewControllerKt.sampleViewController(url: url)
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
