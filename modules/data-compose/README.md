# data-compose

Compose state adapters for `data` sources.

```kotlin
val source: DataSource<User> = repository.users(userId)
val user: User by source.collectAsState()
```
