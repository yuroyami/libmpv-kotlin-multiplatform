// Plays one second of grey video to a null output through the Swift layer. scripts/check-swift-layer.sh runs it.
import Foundation
import LibmpvSwift

func testClip() -> String {
    let frame = Array("FRAME\n".utf8) + [UInt8](repeating: 0x80, count: 16 * 16 * 3 / 2)
    let clip = Array("YUV4MPEG2 W16 H16 F25:1 Ip A1:1 C420jpeg\n".utf8) + (0..<25).flatMap { _ in frame }
    return "hex://" + clip.map { String(format: "%02x", $0) }.joined()
}

let limit = Task {
    try await Task.sleep(nanoseconds: 60_000_000_000)
    print("nothing happened for 60 seconds")
    exit(1)
}

let mpv = Mpv.companion.create()
try mpv.initialize().get()
try mpv.setString(name: "keep-open", value: "no").get()

// A call that fails must throw, not end the app.
do {
    try mpv.setString(name: "no-such-option", value: "1").get()
    print("a wrong option did not throw")
    exit(1)
} catch let failure as MpvFailure {
    print("a wrong option throws: \(failure)")
}

let events = mpv.eventStream
let positions = mpv.values(of: MpvProperties.shared.TimePos, as: Double.self)
let lastPosition = Task { () -> Double in
    var last = -1.0
    for try await seconds in positions {
        if let seconds { last = seconds }
        if last > 0.5 { break }
    }
    return last
}
try mpv.run("loadfile", testClip())

var ended = false
for await event in events where event is MpvEventEndFile {
    ended = true
    break
}
let last = try await lastPosition.value
guard ended, last > 0.5 else {
    print("ended: \(ended), last position: \(last)")
    exit(1)
}
print("played to \(last) with \(mpv.getString(name: "mpv-version") ?? "no version")")
mpv.close()
limit.cancel()
