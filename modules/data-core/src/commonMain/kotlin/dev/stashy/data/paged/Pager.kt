package dev.stashy.data.paged

import dev.stashy.data.DataSource
import dev.stashy.data.PagedDataSource

internal class Pager<K, T : Any>(
    loader: PageLoader<K, T>,
) : PagedDataSource<K, T> {
    private val source = DataSource.keyed<PageRequest<K>, Page<T, K>> { request ->
        loader.load(request.key, request.size)
    }

    override fun get(key: PageRequest<K>): DataSource<Page<T, K>> = source[key]
}
