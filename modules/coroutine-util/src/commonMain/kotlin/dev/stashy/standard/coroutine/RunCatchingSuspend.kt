package dev.stashy.standard.coroutine

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.CoroutineContext

/**
 * Runs the suspending [block] using [runCatching] and checks whether the current [CoroutineContext] is still active.
 *
 * Regular [runCatching] swallows all exceptions, including cancellation, which may break proper coroutine execution.
 */
public suspend inline fun <R> runCatchingSuspend(
    block: suspend () -> R
): Result<R> = runCatching {
    block()
}.onFailure { _ ->
    currentCoroutineContext().ensureActive()
}
