package dev.stashy.data

/**
 * The observable state of a [DataSource].
 */
public sealed value class DataSourceState<out T : Any> {
    /** No value is available and a load is in progress. */
    public value object Loading : DataSourceState<Nothing>()

    /** A value is available. */
    public value class Success<T : Any>(
        public val value: T,
        /** Whether the value is being refreshed in the background. */
        public val isRefreshing: Boolean = false,
    ) : DataSourceState<T>()

    /** The last load failed. */
    public value class Failure<out T : Any>(
        public val cause: Throwable,
    ) : DataSourceState<T>()
}

/** Returns whether a load is currently in progress. */
public val DataSourceState<*>.isRefreshing: Boolean
    get() = when (this) {
        DataSourceState.Loading -> true
        is DataSourceState.Success -> isRefreshing
        is DataSourceState.Failure -> false
    }

/** Returns the successfully loaded value, or null if none is available. */
public val <T : Any> DataSourceState<T>.valueOrNull: T?
    get() = (this as? DataSourceState.Success)?.value

public inline fun <T : Any, R : Any> DataSourceState<T>.map(
    transform: (T) -> R,
): DataSourceState<R> = when (this) {
    DataSourceState.Loading -> DataSourceState.Loading
    is DataSourceState.Success -> runCatching {
        transform(value)
    }.fold(
        onSuccess = { DataSourceState.Success(it, isRefreshing) },
        onFailure = { DataSourceState.Failure(it) },
    )

    is DataSourceState.Failure -> DataSourceState.Failure(cause)
}

@PublishedApi
internal fun <T : Any> Result<T>.toDataSourceState(
    isRefreshing: Boolean = false,
): DataSourceState<T> = fold(
    onSuccess = { DataSourceState.Success(it, isRefreshing) },
    onFailure = { DataSourceState.Failure(it) },
)
