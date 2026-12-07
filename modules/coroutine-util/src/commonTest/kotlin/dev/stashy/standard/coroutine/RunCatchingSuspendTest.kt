package dev.stashy.standard.coroutine

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class RunCatchingSuspendTest {
    @Test
    fun `successful suspending blocks return success`() = runTest {
        val result = runCatchingSuspend {
            delay(1.milliseconds)
            "value"
        }

        assertEquals("value", result.getOrThrow())
    }

    @Test
    fun `block failures are captured`() = runTest {
        val result = runCatchingSuspend<Int> {
            error("boom")
        }

        assertTrue(result.isFailure)
        assertEquals("boom", result.exceptionOrNull()?.message)
    }

    @Test
    fun `cancellation is rethrown instead of captured`() = runTest {
        var continued = false
        val job = launch {
            runCatchingSuspend {
                delay(Duration.INFINITE)
            }
            continued = true
        }

        runCurrent()
        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertFalse(continued)
    }
}
