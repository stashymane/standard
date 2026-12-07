package dev.stashy.standard.coroutine

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.*
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class MapCatchingSuspendTest {
    @Test
    fun `successful values are mapped by a suspending transform`() = runTest {
        val result = Result.success(1).mapCatchingSuspend {
            delay(1.milliseconds)
            it + 1
        }

        assertEquals(2, result.getOrThrow())
    }

    @Test
    fun `transform failures are captured`() = runTest {
        val result = Result.success(1).mapCatchingSuspend<Int, Int> {
            error("boom")
        }

        assertTrue(result.isFailure)
        assertEquals("boom", result.exceptionOrNull()?.message)
    }

    @Test
    fun `existing failures are preserved`() = runTest {
        val cause = IllegalStateException("boom")

        val result = Result.failure<Int>(cause).mapCatchingSuspend { it + 1 }

        assertSame(cause, result.exceptionOrNull())
    }

    @Test
    fun `cancellation during a transform is not captured`() = runTest {
        var continued = false
        val job = launch {
            Result.success(1).mapCatchingSuspend {
                delay(Duration.INFINITE)
                it
            }
            continued = true
        }

        runCurrent()
        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertFalse(continued)
    }

    @Test
    fun `cancellation is not hidden by an existing failure`() = runTest {
        var continued = false
        val job = launch {
            delay(Duration.INFINITE)
            Result.failure<Int>(IllegalStateException("boom")).mapCatchingSuspend { it }
            continued = true
        }

        runCurrent()
        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertFalse(continued)
    }
}
