package dev.stashy.data.source.cache

import dev.stashy.data.DataSource
import dev.stashy.data.DataSourceState
import dev.stashy.data.toDataSourceState
import kotlinx.atomicfu.atomic
import kotlinx.atomicfu.getAndUpdate
import kotlinx.atomicfu.update
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

internal class CacheEntry<K, T : Any>(
    val key: K,
    private val source: DataSource<T>,
    private val scope: CoroutineScope,
) {
    val state: MutableStateFlow<DataSourceState<T>> = MutableStateFlow(DataSourceState.Loading)
    val lastUsed = atomic(0L)

    private val inFlight = atomic<Deferred<Result<T>>?>(null)

    /** Number of active consumers. Guarded by the owning cache's mutex. */
    var active: Int = 0

    fun touch(tick: Long) {
        lastUsed.value = tick
    }

    suspend fun await(): Result<T> {
        val cached = state.value
        if (cached is DataSourceState.Success) return Result.success(cached.value)

        inFlight.value?.let { return it.await() }
        return startLoad(force = false).await()
    }

    suspend fun refresh(): Result<T> {
        inFlight.value?.let { return it.await() }
        return startLoad(force = true).await()
    }

    fun cancelInFlight() {
        inFlight.getAndSet(null)?.cancel()
    }

    fun cancel() {
        cancelInFlight()
        scope.cancel()
    }

    private fun startLoad(force: Boolean): Deferred<Result<T>> {
        while (true) {
            inFlight.value?.let { return it }

            val job: Deferred<Result<T>> = scope.async(start = CoroutineStart.LAZY) {
                runLoad(force)
            }

            val existing = inFlight.getAndUpdate { current -> current ?: job }
            if (existing != null) {
                job.cancel()
                continue
            }

            job.invokeOnCompletion {
                inFlight.update { current ->
                    if (current === job) null else current
                }
            }
            job.start()
            return job
        }
    }

    private suspend fun runLoad(force: Boolean): Result<T> {
        val previous = state.value
        state.value = when (previous) {
            is DataSourceState.Success -> DataSourceState.Success(
                value = previous.value,
                isRefreshing = true,
            )

            else -> DataSourceState.Loading
        }

        return try {
            val result = if (force) source.refresh() else source.await()
            state.value = result.toDataSourceState()
            result
        } catch (e: CancellationException) {
            state.value = previous
            throw e
        } catch (e: Throwable) {
            val result = Result.failure<T>(e)
            state.value = DataSourceState.Failure(e)
            result
        }
    }
}
