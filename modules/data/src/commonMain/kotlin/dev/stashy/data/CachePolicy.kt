package dev.stashy.data

/**
 * Determines how cached data source entries are retained when unused.
 */
public sealed interface CachePolicy {
    /**
     * Retains entries until the decorating scope completes.
     */
    public data object Unbounded : CachePolicy

    /**
     * Retains at most [maxIdleEntries] entries that currently have no consumers.
     *
     * Zero evicts an entry as soon as its final consumer leaves.
     */
    public value class Bounded(
        public val maxIdleEntries: Int = 0,
    ) : CachePolicy {
        init {
            require(maxIdleEntries >= 0) { "maxIdleEntries must not be negative" }
        }
    }
}
