# data-core

Composable data source API.

## Usage

### Basic

The entry point for DataSources is defining a basic source:

```kotlin
val user = DataSource { api.getUser("42") }
val value = user.await()
```

These sources are equivalent to cold flows, therefore they load on every call and do not retain their values.

### Keyed

Keyed data sources allow supplying parameters while fetching data.

```kotlin
val users = DataSource.keyed<Id, User> { id ->
    api.getUser(id)
}

val source: DataSource<User> = users[Id("42")]
val user: User = source.await()
```

Only one parameter can be provided to the DataSource as a key, so for multiple parameters you will have to create a
value/data class.

### Paged

Paged data sources are an extension of keyed ones, providing a quick way to support paged data.

```kotlin
val pages = DataSource.paged<String, User> { key, size ->
    api.getUsers(cursor = key, limit = size)
}

val firstPage = pages.page(size = 20).await().getOrThrow()
val nextPage = pages.page(key = firstPage.next, size = 20)
```

## Caching

Caching allows sharing one data source across multiple consumers, only needing to fetch it once.
The cache is in-memory only, kept as long as the scope is active.

```kotlin
val users = DataSource
    .keyed { id: String -> api.getUser(id) }
    .cached(
        scope = applicationScope,
        policy = CachePolicy.Bounded(maxIdleEntries = 64),
    )
```

Entries are kept in the cache while they are being used. Unused entries are evicted based on the selected policy:

- `CachePolicy.Bounded(0)` evicts an entry as soon as its final consumer leaves.
- `CachePolicy.Bounded(n)` additionally retains at most `n` idle entries, evicting the least recently used when over the
  threshold.
- `CachePolicy.Unbounded` retains entries until the decorating scope completes.

