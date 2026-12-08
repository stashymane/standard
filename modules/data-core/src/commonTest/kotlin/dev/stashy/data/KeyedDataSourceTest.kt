package dev.stashy.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KeyedDataSourceTest {
    @Test
    fun `keyed sources pass keys and do not cache by default`() = runTest {
        val received = mutableListOf<String>()
        val source = DataSource.keyed<String, Int> { key ->
            received += key
            key.length
        }

        assertEquals(3, source["one"].await().getOrThrow())
        assertEquals(3, source["two"].await().getOrThrow())
        assertEquals(listOf("one", "two"), received)
        assertNull(source["one"].getOrNull())
    }

    @Test
    fun `keyed sources expose their own state`() = runTest {
        val source = DataSource.keyed<String, Int> { it.length }

        assertEquals(
            DataSourceState.Success(3),
            source["one"].state.first { it is DataSourceState.Success },
        )
    }
}
