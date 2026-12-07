package dev.stashy.data

/**
 * Provides [DataSource]s selected by a key.
 */
public fun interface KeyedDataSource<K, out T : Any> {
    /** Returns the source for [key]. */
    public operator fun get(key: K): DataSource<T>
}
