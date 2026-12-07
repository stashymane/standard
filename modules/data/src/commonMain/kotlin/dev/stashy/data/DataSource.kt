package dev.stashy.data

import dev.stashy.data.paged.PageLoader
import dev.stashy.data.paged.Pager
import dev.stashy.data.source.SuspendingDataSource
import dev.stashy.data.source.SuspendingKeyedDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Lazy data source.
 */
public interface DataSource<out T : Any> {
    /**
     * Returns a value if one is available without suspending, otherwise null.
     */
    public fun getOrNull(): T?

    /**
     * Retrieves the DataSource, suspending until a [Result] is available.
     */
    public suspend fun await(): Result<T>

    /**
     * Loads a fresh value, even if one is already available.
     */
    public suspend fun refresh(): Result<T> = await()

    /**
     * The most recent state available without suspending.
     */
    public val currentState: DataSourceState<T>
        get() = getOrNull()?.let { DataSourceState.Success(it) } ?: DataSourceState.Loading

    /**
     * Observes the state of this source.
     */
    public val state: Flow<DataSourceState<T>>
        get() = flow {
            emit(DataSourceState.Loading)
            emit(await().toDataSourceState())
        }

    public companion object {
        public operator fun <T : Any> invoke(load: suspend () -> T): DataSource<T> = SuspendingDataSource(load)

        /** Creates a source whose value is selected by [load] for each key. */
        public fun <K, T : Any> keyed(load: suspend (K) -> T): KeyedDataSource<K, T> =
            SuspendingKeyedDataSource(load)

        public fun <K, T : Any> paged(loader: PageLoader<K, T>): PagedDataSource<K, T> = Pager(loader)
    }
}

public inline fun <T : Any, R> DataSource<T>.getOrElse(transform: (T) -> R, orElse: () -> R): R =
    getOrNull()?.let(transform) ?: orElse()
