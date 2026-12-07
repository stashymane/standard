package dev.stashy.data.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import dev.stashy.data.DataSource
import dev.stashy.data.DataSourceState

/**
 * Observes this data source for the lifetime of the current composition.
 *
 * Collecting state starts any necessary load. Leaving composition or collecting a different source
 * releases the previous collection.
 */
@Composable
public fun <T : Any> DataSource<T>.collectAsState(): State<DataSourceState<T>> {
    val source = this
    val initial = remember(source) { source.currentState }
    val states = remember(source) { source.state }
    return states.collectAsState(initial = initial)
}
