package dev.stashy.data.source.cache

import dev.stashy.data.DataSource
import dev.stashy.data.DataSourceState
import dev.stashy.data.KeyedDataSource
import dev.stashy.data.PagedDataSource
import dev.stashy.data.paged.Page
import dev.stashy.data.paged.PageRequest
import kotlinx.coroutines.flow.Flow

internal class CachedDataSource<K, T : Any>(
    private val key: K,
    private val cache: DataSourceCache<K, T>,
) : DataSource<T> {
    override val currentState: DataSourceState<T>
        get() = cache.currentState(key)

    override val state: Flow<DataSourceState<T>> = cache.state(key)

    override fun getOrNull(): T? = cache.getOrNull(key)

    override suspend fun await(): Result<T> = cache.await(key)

    override suspend fun refresh(): Result<T> = cache.refresh(key)
}

internal class CachedKeyedDataSource<K, T : Any>(
    private val cache: DataSourceCache<K, T>,
) : KeyedDataSource<K, T> {
    override fun get(key: K): DataSource<T> = CachedDataSource(key, cache)
}

internal class CachedPagedDataSource<K, T : Any>(
    private val source: KeyedDataSource<PageRequest<K>, Page<T, K>>,
) : PagedDataSource<K, T> {
    override fun get(key: PageRequest<K>): DataSource<Page<T, K>> = source[key]
}
