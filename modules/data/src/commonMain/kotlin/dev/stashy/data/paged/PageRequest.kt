package dev.stashy.data.paged

/**
 * Identifies a requested page by its size and continuation key.
 */
public value class PageRequest<K>(
    /** The page key, or null for the first page. */
    public val key: K?,
    /** The size of the page. */
    public val size: Int,
)
