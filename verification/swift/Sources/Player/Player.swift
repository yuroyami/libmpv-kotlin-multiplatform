import Foundation
import Libmpv

public struct PlaybackError: Error {
    public let message: String
}

/// Plays one second of grey video to a null output and returns the version of mpv.
public func playTestClip() throws -> String {
    func check(_ status: Int32, _ what: String) throws {
        if status < 0 { throw PlaybackError(message: "\(what): \(String(cString: mpv_error_string(status)))") }
    }
    guard let mpv = mpv_create() else { throw PlaybackError(message: "mpv_create failed") }
    defer { mpv_terminate_destroy(mpv) }
    try check(mpv_set_option_string(mpv, "vo", "null"), "vo")
    try check(mpv_set_option_string(mpv, "ao", "null"), "ao")
    try check(mpv_initialize(mpv), "mpv_initialize")

    let frame = Array("FRAME\n".utf8) + [UInt8](repeating: 0x80, count: 16 * 16 * 3 / 2)
    let clip = Array("YUV4MPEG2 W16 H16 F25:1 Ip A1:1 C420jpeg\n".utf8) + (0..<25).flatMap { _ in frame }
    let digits = Array("0123456789abcdef".utf8)
    let hex = String(decoding: clip.flatMap { [digits[Int($0 >> 4)], digits[Int($0 & 15)]] }, as: UTF8.self)
    let words: [UnsafeMutablePointer<CChar>?] = [strdup("loadfile"), strdup("hex://\(hex)")]
    defer { words.forEach { free($0) } }
    var command: [UnsafePointer<CChar>?] = [UnsafePointer(words[0]), UnsafePointer(words[1]), nil]
    try check(mpv_command(mpv, &command), "loadfile")

    while let event = mpv_wait_event(mpv, 30)?.pointee, event.event_id != MPV_EVENT_NONE {
        guard event.event_id == MPV_EVENT_END_FILE else { continue }
        let ended = event.data.assumingMemoryBound(to: mpv_event_end_file.self).pointee
        try check(ended.error, "playback")
        guard ended.reason == MPV_END_FILE_REASON_EOF else { throw PlaybackError(message: "ended with reason \(ended.reason)") }
        guard let version = mpv_get_property_string(mpv, "mpv-version") else { throw PlaybackError(message: "no version") }
        defer { mpv_free(version) }
        return String(cString: version)
    }
    throw PlaybackError(message: "no event for 30 seconds")
}
