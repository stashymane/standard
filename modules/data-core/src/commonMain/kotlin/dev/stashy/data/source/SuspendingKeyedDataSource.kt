package dev.stashy.data.source

import dev.stashy.data.DataSource
import dev.stashy.data.KeyedDataSource

internal value class SuspendingKeyedDataSource<K, T : Any>(
    private val load: suspend (K) -> T,
) : KeyedDataSource<K, T> {
    override fun get(key: K): DataSource<T> = DataSource { load(key) }
}
