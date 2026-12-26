import LibmpvKmp

// Each stream listens from the moment you ask for it. So take the stream first, then run the command that causes an event.

public extension Mpv {
    /// Every event of the core from now on, as `Mpv.events` in Kotlin. It ends with the task that reads it.
    var eventStream: AsyncStream<any MpvEvent> { stream(of: events) }

    /// The log lines, after `requestLogMessages(minLevel:)`.
    var logStream: AsyncStream<MpvEventLogMessage> { stream(of: logs) }

    /// The playback state now, then each change of it.
    var playbackStream: AsyncStream<MpvPlaybackState> { stream(of: playback) }

    /// The value of `property` now, then each change of it. `nil` means that mpv has no value for it at the moment.
    ///
    ///     for try await seconds in mpv.values(of: MpvProperties.shared.TimePos, as: Double.self) { ... }
    func values<Value>(of property: any MpvReadable, as type: Value.Type) -> AsyncThrowingStream<Value?, Error> {
        AsyncThrowingStream { continuation in
            let watch = FlowWatchKt.watch(
                observe(property: property),
                onEach: { value in
                    if value == nil {
                        continuation.yield(nil)
                    } else if let typed = value as? Value {
                        continuation.yield(typed)
                    } else {
                        continuation.finish(throwing: MpvFailure(description: "\(property) has a value that is no \(type)"))
                    }
                },
                onEnd: { failure in continuation.finish(throwing: failure.map { MpvFailure(description: $0.description()) }) }
            )
            continuation.onTermination = { _ in watch.close() }
        }
    }

    private func stream<Value>(of flow: any Kotlinx_coroutines_coreFlow) -> AsyncStream<Value> {
        AsyncStream { continuation in
            let watch = FlowWatchKt.watch(
                flow,
                onEach: { value in if let typed = value as? Value { continuation.yield(typed) } },
                onEnd: { _ in continuation.finish() }
            )
            continuation.onTermination = { _ in watch.close() }
        }
    }
}
