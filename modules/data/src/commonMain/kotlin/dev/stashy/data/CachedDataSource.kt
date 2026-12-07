package dev.stashy.data

import dev.stashy.data.paged.Page
import dev.stashy.data.paged.PageRequest
import dev.stashy.data.source.cache.CachedDataSource
import dev.stashy.data.source.cache.CachedKeyedDataSource
import dev.stashy.data.source.cache.CachedPagedDataSource
import dev.stashy.data.source.cache.DataSourceCache
import kotlinx.coroutines.CoroutineScope

/**
 * Caches values from this source for the lifetime of [scope].
 */
public fun <T : Any> DataSource<T>.cached(
    scope: CoroutineScope,
    policy: CachePolicy = CachePolicy.Bounded(maxIdleEntries = 0),
): DataSource<T> {
    val source = this
    val cache = DataSourceCache(
        scope = scope,
        policy = policy,
        upstream = KeyedDataSource<Unit, T> { source },
    )
    return CachedDataSource(Unit, cache)
}

/**
 * Caches values from this source per key for the lifetime of [scope].
 */
public fun <K, T : Any> KeyedDataSource<K, T>.cached(
    scope: CoroutineScope,
    policy: CachePolicy = CachePolicy.Bounded(maxIdleEntries = 0),
): KeyedDataSource<K, T> {
    val cache = DataSourceCache(
        scope = scope,
        policy = policy,
        upstream = this,
    )
    return CachedKeyedDataSource(cache)
}

/**
 * Caches pages per [PageRequest] for the lifetime of [scope].
 *
 * @see KeyedDataSource.cached
 */
public fun <K, T : Any> PagedDataSource<K, T>.cached(
    scope: CoroutineScope,
    policy: CachePolicy = CachePolicy.Bounded(maxIdleEntries = 0),
): PagedDataSource<K, T> {
    val keyed: KeyedDataSource<PageRequest<K>, Page<T, K>> = this
    return CachedPagedDataSource(keyed.cached(scope, policy))
}
