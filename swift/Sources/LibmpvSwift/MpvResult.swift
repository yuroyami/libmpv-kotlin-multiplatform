import Foundation
@_exported import LibmpvKmp

/// An error of mpv, as the Kotlin type `MpvError` describes it.
public struct MpvFailure: Error, CustomStringConvertible {
    public let description: String
}

public extension MpvResult {
    /// The value of the call, or a thrown `MpvFailure`. Use it in place of the exported `getOrThrow`, which ends the app.
    @discardableResult
    func get() throws -> Any? {
        guard MpvResultKt.isOk(self) else { throw MpvFailure(description: String(describing: self)) }
        return MpvResultKt.getOrNull(self)
    }

    /// The value of the call as `type`. It throws when the call failed or the value has another type.
    func get<Value>(as type: Value.Type) throws -> Value {
        let value = try get()
        guard let typed = value as? Value else { throw MpvFailure(description: "\(String(describing: value)) is no \(type)") }
        return typed
    }
}

public extension Mpv {
    /// Runs one command, such as `try mpv.run("loadfile", url)`, and returns its result.
    @discardableResult
    func run(_ words: String...) throws -> Any? {
        let args = KotlinArray<NSString>(size: Int32(words.count)) { index in words[index.intValue] as NSString }
        return try command(cmd: MpvCommand.companion.of(args: args)).get()
    }
}
