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

/**
 * Maps a successful [Result] using the suspending [transform], ensuring that cancellation is handled properly.
 *
 * @see runCatchingSuspend
 */
public suspend inline fun <T, R> Result<T>.mapCatchingSuspend(
    crossinline transform: suspend (T) -> R,
): Result<R> = fold(
    onSuccess = { value ->
        runCatchingSuspend {
            transform(value)
        }
    },
    onFailure = { cause ->
        currentCoroutineContext().ensureActive()
        Result.failure(cause)
    },
)
