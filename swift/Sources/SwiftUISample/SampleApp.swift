// A window with the video, a pause button and the position. On a Mac: swift run SwiftUISample <file or URL>
import LibmpvSwift
import SwiftUI

@main
struct SampleApp: App {
    var body: some Scene {
        WindowGroup { PlayerScreen() }
    }
}

@MainActor
final class Player: ObservableObject {
    @Published var position = 0.0
    @Published var failure: String?
    let mpv = Mpv.companion.create()

    init() {
        do {
            try mpv.initialize().get()
            let clip = CommandLine.arguments.dropFirst().first ?? "https://media.w3.org/2010/05/sintel/trailer.mp4"
            try mpv.run("loadfile", clip)
        } catch {
            failure = String(describing: error)
        }
    }

    func followPosition() async {
        do {
            for try await seconds in mpv.values(of: MpvProperties.shared.TimePos, as: Double.self) {
                position = seconds ?? 0
                print("position \(position)")
            }
        } catch {
            failure = String(describing: error)
        }
    }
}

struct PlayerScreen: View {
    @StateObject private var player = Player()

    var body: some View {
        VStack {
            if player.mpv.isInitialized { MpvVideo(player.mpv) }
            HStack {
                Button("Pause or play") { _ = try? player.mpv.run("cycle", "pause") }
                Text(player.failure ?? String(format: "%.1f s", player.position))
            }
            .padding()
        }
        .task { await player.followPosition() }
    }
}
