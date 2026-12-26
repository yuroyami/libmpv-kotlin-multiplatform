package io.github.yuroyami.libmpv

/** What an mpv call answered. mpv errors are values here, never exceptions. */
public sealed interface MpvResult<out T> {
    /**
     * The call worked.
     *
     * @property value What mpv answered.
     */
    public data class Ok<T>(val value: T) : MpvResult<T>
    /**
     * mpv refused the call. [detail] says what was asked, when that is known.
     *
     * @property error The error of mpv.
     * @property detail What was asked, when that is known.
     */
    public data class Fail(val error: MpvError, val detail: String? = null) : MpvResult<Nothing>
}

/** The value, or null after a failure. */
public fun <T> MpvResult<T>.getOrNull(): T? = (this as? MpvResult.Ok)?.value

/** The value, or an [MpvException] after a failure. */
public fun <T> MpvResult<T>.getOrThrow(): T = when (this) {
    is MpvResult.Ok -> value
    is MpvResult.Fail -> throw MpvException(error, detail)
}

/** The result with its value changed by [transform]. A failure stays the same. */
public inline fun <T, R> MpvResult<T>.map(transform: (T) -> R): MpvResult<R> = when (this) {
    is MpvResult.Ok -> MpvResult.Ok(transform(value))
    is MpvResult.Fail -> this
}

/** Runs [action] after a failure, and returns the same result. */
public inline fun <T> MpvResult<T>.onFail(action: (MpvResult.Fail) -> Unit): MpvResult<T> {
    if (this is MpvResult.Fail) action(this)
    return this
}

/** True when the call worked. */
public val MpvResult<*>.isOk: Boolean get() = this is MpvResult.Ok

/** Ok for a non-negative mpv code, else a Fail with [detail], which names what the call was for. */
internal fun unitResult(code: Int, detail: String? = null): MpvResult<Unit> =
    if (code >= 0) MpvResult.Ok(Unit) else MpvResult.Fail(MpvError.of(code), detail)
