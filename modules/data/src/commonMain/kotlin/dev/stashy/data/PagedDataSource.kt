package dev.stashy.data

import dev.stashy.data.paged.Page
import dev.stashy.data.paged.PageRequest

/**
 * Provides [DataSource]s of [T] based on their page [Key].
 */
public interface PagedDataSource<Key, T : Any> :
    KeyedDataSource<PageRequest<Key>, Page<T, Key>> {

    /**
     * Returns a data source for the page at [key], or the first page when [key] is null.
     *
     * @param size the size of the page
     * @param key the key of the page - usually an ID or record offset. `null` for the first page.
     */
    public fun page(key: Key? = null, size: Int): DataSource<Page<T, Key>> =
        get(PageRequest(key = key, size = size))
}
