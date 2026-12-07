package dev.stashy.data.source.cache

import dev.stashy.data.CachePolicy
import dev.stashy.data.DataSourceState
import dev.stashy.data.KeyedDataSource
import dev.stashy.data.valueOrNull
import kotlinx.atomicfu.atomic
import kotlinx.atomicfu.update
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class DataSourceCache<K, T : Any>(
    scope: CoroutineScope,
    private val policy: CachePolicy,
    private val upstream: KeyedDataSource<K, T>,
) {
    private val parentJob = scope.coroutineContext.job
    private val entryContext = scope.coroutineContext.minusKey(Job)

    private val mutex = Mutex()
    private val entries = atomic<Map<K, CacheEntry<K, T>>>(emptyMap())
    private val ticks = atomic(0L)
    private val closed = atomic(false)

    init {
        parentJob.invokeOnCompletion { close() }
    }

    fun getOrNull(key: K): T? = currentState(key).valueOrNull

    fun currentState(key: K): DataSourceState<T> {
        if (closed.value) return DataSourceState.Loading
        val entry = entries.value[key] ?: return DataSourceState.Loading
        entry.touch(ticks.getAndIncrement())
        return entry.state.value
    }

    suspend fun await(key: K): Result<T> = withEntry(key) { it.await() }

    suspend fun refresh(key: K): Result<T> = withEntry(key) { it.refresh() }

    fun state(key: K): Flow<DataSourceState<T>> = flow {
        val entry = acquire(key)
        try {
            coroutineScope {
                launch { entry.await() }
                emitAll(entry.state)
            }
        } finally {
            release(entry)
        }
    }

    private suspend fun <R> withEntry(
        key: K,
        block: suspend (CacheEntry<K, T>) -> R,
    ): R {
        val entry = acquire(key)
        return try {
            block(entry)
        } finally {
            release(entry)
        }
    }

    private suspend fun acquire(key: K): CacheEntry<K, T> = mutex.withLock {
        ensureOpen()

        val current = entries.value
        val entry = current[key] ?: CacheEntry(
            key = key,
            source = upstream[key],
            scope = CoroutineScope(SupervisorJob(parentJob) + entryContext),
        ).also { created ->
            entries.value = current + (key to created)
        }

        entry.active++
        entry.touch(ticks.getAndIncrement())

        if (closed.value) {
            entry.active--
            entries.update { currentEntries ->
                if (currentEntries[key] === entry) currentEntries - key else currentEntries
            }
            entry.cancel()
            throw closedException()
        }

        entry
    }

    private suspend fun release(entry: CacheEntry<K, T>) {
        withContext(NonCancellable) {
            mutex.withLock {
                entry.active--
                entry.touch(ticks.getAndIncrement())

                if (entry.active == 0) {
                    entry.cancelInFlight()
                    evictIdle()
                }
            }
        }
    }

    private fun evictIdle() {
        val limit = (policy as? CachePolicy.Bounded)?.maxIdleEntries ?: return

        var idle = entries.value.values.filter { it.active == 0 }
        while (idle.size > limit) {
            val oldest = idle.minByOrNull { it.lastUsed.value } ?: return
            val current = entries.value

            if (current[oldest.key] !== oldest) {
                idle = current.values.filter { it.active == 0 }
                continue
            }

            entries.value = current - oldest.key
            oldest.cancel()
            idle = entries.value.values.filter { it.active == 0 }
        }
    }

    private fun ensureOpen() {
        if (closed.value || !parentJob.isActive) throw closedException()
    }

    private fun close() {
        if (!closed.compareAndSet(expect = false, update = true)) return
        entries.getAndSet(emptyMap()).values.forEach { it.cancel() }
    }

    private fun closedException(): CancellationException =
        CancellationException("The data source cache scope is no longer active")
}
