package dev.stashy.data

import dev.stashy.data.source.map
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CachedDataSourceTest {
    @Test
    fun `cached source loads once`() = runTest {
        var loads = 0
        val source = cachedSource(CachePolicy.Unbounded) {
            ++loads
        }

        assertEquals(DataSourceState.Loading, source.currentState)

        assertEquals(1, source.await().getOrThrow())
        assertEquals(DataSourceState.Success(1), source.currentState)
        assertEquals(1, source.await().getOrThrow())
        assertEquals(1, source.getOrNull())
        assertEquals(1, loads)
    }

    @Test
    fun `refresh bypasses the cached value`() = runTest {
        var loads = 0
        val source = cachedSource(CachePolicy.Unbounded) { ++loads }

        assertEquals(1, source.await().getOrThrow())
        assertEquals(2, source.refresh().getOrThrow())
        assertEquals(2, source.getOrNull())
        assertEquals(2, loads)
    }

    @Test
    fun `refresh reports the previous value while loading`() = runTest {
        var loads = 0
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val source = cachedSource(CachePolicy.Unbounded) {
            loads++
            if (loads == 2) {
                started.complete(Unit)
                gate.await()
            }
            loads
        }

        source.await()
        assertEquals(DataSourceState.Success(1), source.state.first())

        val refreshing = async { source.refresh() }
        started.await()

        assertEquals(1, source.getOrNull())
        assertEquals(DataSourceState.Success(1, isRefreshing = true), source.currentState)
        assertEquals(DataSourceState.Success(1, isRefreshing = true), source.state.first())

        gate.complete(Unit)
        assertEquals(2, refreshing.await().getOrThrow())
        assertEquals(DataSourceState.Success(2), source.state.first())
    }

    @Test
    fun `all state observers see one refresh`() = runTest {
        var loads = 0
        val source = cachedSource(CachePolicy.Unbounded) { ++loads }
        source.await()

        val first = async { source.state.first { it.valueOrNull == 2 } }
        val second = async { source.state.first { it.valueOrNull == 2 } }
        runCurrent()

        source.refresh()

        assertEquals(2, first.await().valueOrNull)
        assertEquals(2, second.await().valueOrNull)
        assertEquals(2, loads)
    }

    @Test
    fun `refresh failure discards the previous value`() = runTest {
        var loads = 0
        val source = cachedSource(CachePolicy.Unbounded) {
            loads++
            if (loads == 2) error("boom")
            loads
        }

        assertEquals(1, source.await().getOrThrow())

        val result = source.refresh()

        assertTrue(result.isFailure)
        assertEquals("boom", result.exceptionOrNull()?.message)
        assertNull(source.getOrNull())
        assertEquals(
            "boom",
            assertIs<DataSourceState.Failure<Int>>(source.currentState).cause.message,
        )
        val failure = source.state.first { it is DataSourceState.Failure }
        assertEquals("boom", assertIs<DataSourceState.Failure<Int>>(failure).cause.message)

        assertEquals(3, source.await().getOrThrow())
    }

    @Test
    fun `failed loads are not cached`() = runTest {
        var loads = 0
        val source = cachedSource(CachePolicy.Unbounded) {
            loads++
            if (loads == 1) error("temporary")
            "ok"
        }

        assertTrue(source.await().isFailure)
        assertNull(source.getOrNull())
        assertEquals("ok", source.await().getOrThrow())
        assertEquals("ok", source.getOrNull())
        assertEquals("ok", source.await().getOrThrow())
        assertEquals(2, loads)
    }

    @Test
    fun `mapping failure retries without caching`() = runTest {
        var loads = 0
        var maps = 0
        val source = DataSource {
            loads++
            "payload"
        }.map {
            maps++
            if (maps == 1) error("parse failed")
            it.uppercase()
        }.cached(backgroundScope, CachePolicy.Unbounded)

        val failed = source.await()
        assertTrue(failed.isFailure)
        assertEquals("parse failed", failed.exceptionOrNull()?.message)
        assertNull(source.getOrNull())
        assertEquals(1, loads)
        assertEquals(1, maps)

        assertEquals("PAYLOAD", source.await().getOrThrow())
        assertEquals("PAYLOAD", source.getOrNull())
        assertEquals(2, loads)
        assertEquals(2, maps)
    }

    @Test
    fun `concurrent awaits share one load`() = runTest {
        var loads = 0
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val source = cachedSource(CachePolicy.Unbounded) {
            loads++
            started.complete(Unit)
            gate.await()
            "shared"
        }

        coroutineScope {
            val first = async { source.await() }
            val second = async { source.await() }
            started.await()
            gate.complete(Unit)

            assertEquals("shared", first.await().getOrThrow())
            assertEquals("shared", second.await().getOrThrow())
        }

        assertEquals(1, loads)
        assertEquals("shared", source.getOrNull())
    }

    @Test
    fun `concurrent refresh calls share one forced load`() = runTest {
        var loads = 0
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val source = cachedSource(CachePolicy.Unbounded) {
            loads++
            if (loads == 2) {
                started.complete(Unit)
                gate.await()
            }
            loads
        }

        source.await()

        coroutineScope {
            val first = async { source.refresh() }
            started.await()
            val second = async { source.refresh() }
            gate.complete(Unit)

            assertEquals(2, first.await().getOrThrow())
            assertEquals(2, second.await().getOrThrow())
        }

        assertEquals(2, loads)
    }

    @Test
    fun `cancelling one awaiter does not cancel another`() = runTest {
        var loads = 0
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val source = cachedSource(CachePolicy.Unbounded) {
            loads++
            started.complete(Unit)
            gate.await()
            "ok"
        }

        val first = async { source.await() }
        started.await()
        val second = async { source.await() }
        runCurrent()

        first.cancel(CancellationException("stop"))
        assertFailsWith<CancellationException> { first.await() }

        gate.complete(Unit)
        assertEquals("ok", second.await().getOrThrow())
        assertEquals(1, loads)
    }

    @Test
    fun `cancelling the final awaiter stops the in-flight load`() = runTest {
        var loads = 0
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val source = cachedSource(CachePolicy.Unbounded) {
            loads++
            if (loads == 1) {
                started.complete(Unit)
                gate.await()
            }
            "ok"
        }

        val inFlight = async { source.await() }
        started.await()
        inFlight.cancel(CancellationException("stop"))
        assertFailsWith<CancellationException> { inFlight.await() }

        assertNull(source.getOrNull())
        assertEquals(1, loads)

        assertEquals("ok", source.await().getOrThrow())
        assertEquals(2, loads)
    }

    @Test
    fun `bounded zero evicts immediately when unused`() = runTest {
        var loads = 0
        val source = cachedSource(CachePolicy.Bounded(maxIdleEntries = 0)) { ++loads }

        assertEquals(1, source.await().getOrThrow())
        assertNull(source.getOrNull())
        assertEquals(DataSourceState.Loading, source.currentState)

        assertEquals(2, source.await().getOrThrow())
        assertEquals(2, loads)
    }

    @Test
    fun `bounded zero evicts after the final state collector leaves`() = runTest {
        var loads = 0
        val source = cachedSource(CachePolicy.Bounded(maxIdleEntries = 0)) { ++loads }

        val observer = backgroundScope.launch {
            source.state.collect {}
        }
        runCurrent()

        assertEquals(1, source.getOrNull())

        observer.cancel()
        runCurrent()

        assertNull(source.getOrNull())
        assertEquals(2, source.await().getOrThrow())
        assertEquals(2, loads)
    }

    @Test
    fun `bounded policy evicts the least recently used idle entry`() = runTest {
        val loads = mutableMapOf<String, Int>()
        val source = DataSource.keyed<String, Int> { key ->
            loads[key] = (loads[key] ?: 0) + 1
            key.length
        }.cached(backgroundScope, CachePolicy.Bounded(maxIdleEntries = 1))

        assertEquals(1, source["a"].await().getOrThrow())
        assertEquals(1, source["b"].await().getOrThrow())
        assertNull(source["a"].getOrNull())
        assertEquals(1, source["b"].getOrNull())

        assertEquals(1, source["a"].await().getOrThrow())
        assertNull(source["b"].getOrNull())
        assertEquals(2, loads["a"])
        assertEquals(1, loads["b"])
    }

    @Test
    fun `active entries are not evicted to satisfy the idle bound`() = runTest {
        val source = DataSource.keyed<String, Int> { it.length }
            .cached(backgroundScope, CachePolicy.Bounded(maxIdleEntries = 0))

        val firstObserver = backgroundScope.launch {
            source["a"].state.collect {}
        }
        val secondObserver = backgroundScope.launch {
            source["bb"].state.collect {}
        }
        runCurrent()

        assertEquals(1, source["a"].getOrNull())
        assertEquals(2, source["bb"].getOrNull())

        firstObserver.cancel()
        runCurrent()
        assertEquals(2, source["bb"].getOrNull())

        secondObserver.cancel()
        runCurrent()
        assertNull(source["a"].getOrNull())
        assertNull(source["bb"].getOrNull())
    }

    @Test
    fun `cache scope cancellation clears entries`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        var loads = 0
        val source = DataSource { ++loads }.cached(scope, CachePolicy.Unbounded)

        assertEquals(1, source.await().getOrThrow())
        scope.cancel()

        assertNull(source.getOrNull())
        assertFailsWith<CancellationException> { source.await() }
    }

    @Test
    fun `keyed cache loads each key independently`() = runTest {
        val loads = mutableMapOf<String, Int>()
        val source = DataSource.keyed<String, Int> { key ->
            loads[key] = (loads[key] ?: 0) + 1
            key.length
        }.cached(backgroundScope, CachePolicy.Unbounded)

        assertEquals(1, source["a"].await().getOrThrow())
        assertEquals(1, source["a"].await().getOrThrow())
        assertEquals(2, source["bb"].await().getOrThrow())
        assertEquals(3, source["ccc"].await().getOrThrow())
        assertEquals(mapOf("a" to 1, "bb" to 1, "ccc" to 1), loads)
    }

    @Test
    fun `compound keys use value equality`() = runTest {
        data class Query(val id: String, val locale: String)

        var loads = 0
        val source = DataSource.keyed<Query, String> {
            loads++
            "${it.locale}:${it.id}"
        }.cached(backgroundScope, CachePolicy.Unbounded)

        assertEquals("en:1", source[Query("1", "en")].await().getOrThrow())
        assertEquals("en:1", source[Query("1", "en")].await().getOrThrow())
        assertEquals(1, loads)
    }

    private fun <T : Any> TestScope.cachedSource(
        policy: CachePolicy,
        load: suspend () -> T,
    ): DataSource<T> = DataSource(load).cached(backgroundScope, policy)
}
