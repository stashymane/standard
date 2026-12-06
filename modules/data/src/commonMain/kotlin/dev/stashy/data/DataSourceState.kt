package dev.stashy.data

/**
 * The last completed state of a [DataSource].
 */
public sealed value class DataSourceState<out T : Any> {
    /** No value is available yet and a load has not completed. */
    public value object Loading : DataSourceState<Nothing>()

    /** A value is available. */
    public value class Success<T : Any>(
        public val value: T,
    ) : DataSourceState<T>()

    /** The last load failed. */
    public value class Failure<out T : Any>(
        public val cause: Throwable,
    ) : DataSourceState<T>()
}

/** Returns the successfully loaded value, or null if none is available. */
public val <T : Any> DataSourceState<T>.valueOrNull: T?
    get() = (this as? DataSourceState.Success)?.value

public inline fun <T : Any, R : Any> DataSourceState<T>.map(
    transform: (T) -> R,
): DataSourceState<R> = when (this) {
    DataSourceState.Loading -> DataSourceState.Loading
    is DataSourceState.Success -> runCatching { transform(value) }.toDataSourceState()
    is DataSourceState.Failure -> DataSourceState.Failure(cause)
}

@PublishedApi
internal fun <T : Any> Result<T>.toDataSourceState(): DataSourceState<T> = fold(
    onSuccess = { DataSourceState.Success(it) },
    onFailure = { DataSourceState.Failure(it) },
)
