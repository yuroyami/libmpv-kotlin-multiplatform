package io.github.yuroyami.libmpv

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** A running [watch]. [close] ends it. */
public class FlowWatch internal constructor(private val job: Job) : AutoCloseable {
    /** Stops the calls. One call that already runs can still end after this returns. */
    override fun close() {
        job.cancel()
    }
}

/**
 * Calls [onEach] for each value of this flow, for Swift, which cannot collect a flow and stop. Kotlin code collects the flow.
 *
 * The flow is collected from before this function returns, so an event that a later command causes is not lost. The calls come
 * from a background thread, one at a time. [onEnd] gets null when the flow ends, and the failure when it fails. It is not called
 * after [FlowWatch.close].
 */
public fun <T> Flow<T>.watch(onEach: (T) -> Unit, onEnd: (Throwable?) -> Unit): FlowWatch =
    FlowWatch(
        CoroutineScope(Dispatchers.Default).launch(start = CoroutineStart.UNDISPATCHED) {
            val failure = try {
                collect { onEach(it) }
                null
            } catch (stopped: CancellationException) {
                throw stopped
            } catch (failure: Throwable) {
                failure
            }
            onEnd(failure)
        },
    )
