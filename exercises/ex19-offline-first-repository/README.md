# ex19 · Offline-first repository

**Difficulty:** hard · **Time:** 50 min · **Category:** Data · offline-first · **Type:** implement

## Goal
Write a repository where the UI **always** reads from the database, and the network only updates the database.

An offline-first app works without the network: the screen always shows what is in the local database, and the network only refreshes that database. The screen never waits for the network and never goes empty when the phone is offline.

You write the repository that connects both sides: mappers between the API, database and app models, observing claims from the database, and a `refresh` that skips the network when the data is fresh, saves new data on success, keeps the old data on error, and never runs twice at the same time.

`ClaimsApi` stands in for Retrofit and `ClaimsDao` for Room, so the tests run as plain JVM tests.

- **Code:** `src/main/kotlin/katas/ex19/OfflineFirstClaimsRepository.kt`. All the models and interfaces are in `Contracts.kt`.
- **Tests:** `src/test/kotlin/katas/ex19/StepsTest.kt` (the small functions, start there) and `src/test/kotlin/katas/ex19/OfflineFirstClaimsRepositoryTest.kt` (the repository, with fakes at the top)
- **Run:** `./gradlew :ex19-offline-first-repository:test`, or only the small steps: `./gradlew :ex19-offline-first-repository:test --tests '*StepsTest'`

## Task
1. **`ClaimDto.toEntity()`**: copy `id`, `title` and `status` (as text, unchanged), and turn `amount` (złoty as text: `"123.45"`, `"7"`, `"0.05"`) into `amountMinor` in grosze (`12345`, `700`, `5`).
2. **`ClaimEntity.toDomain()`**: copy the fields and turn the `status` text into `ClaimStatus`, ignoring letter case (`"approved"` and `"APPROVED"` both give `APPROVED`). A status the app doesn't know (the backend may add new ones) gives `UNKNOWN` instead of crashing.
3. **`isFresh(lastSync, now, maxAge)`**: `false` when `lastSync` is `null` (never synced). Otherwise `true` when less than `maxAge` has passed since `lastSync`. Exactly `maxAge` is no longer fresh.
4. **`Throwable.toDataError()`**: `IOException` gives `Network`, anything else gives `Unknown`.
5. **`observeClaims()`**: `dao.observeAll()` with every row mapped with `toDomain()`. The UI reads only this; it never gets data straight from the API.
6. **`refresh(force = false)`**:
   - If `force` is `false` and the data is fresh (`isFresh(meta.lastSync(), clock.instant(), maxAge)`), return `Skipped` without calling the API.
   - Otherwise call `api.fetchClaims()`, map the result with `toEntity()`, save it with `dao.replaceAll(...)`, save the sync time with `meta.setLastSync(clock.instant())`, and return `Updated(number of claims)`.
   - If the API call throws, return `Failed(error.toDataError())`. The database and the sync time stay as they were.
7. **One refresh at a time.** When three `refresh()` calls run at the same time, only one calls the API and returns `Updated`; the other two wait for it to finish, then see fresh data and return `Skipped`.

**Extra (optional):** instead of a `Mutex`, share the running request (a `Deferred`) so that every waiting caller gets `Updated`, and describe the difference.

## Background

### Offline-first and the single source of truth
In an offline-first app the local database is the *single source of truth*: the screen observes only the database (as a `Flow`). The network is just a way to update the database. When new data arrives, it is written to the database, and the database's `Flow` updates the screen. Offline, the screen still shows the last saved data, and a failed refresh changes nothing on the screen.

Read more: [Build an offline-first app](https://developer.android.com/topic/architecture/data-layer/offline-first), [Data layer](https://developer.android.com/topic/architecture/data-layer)

### Three models and their mappers
Each layer has its own model:
- **DTO** (`ClaimDto`): exactly what the API sends, often as text,
- **entity** (`ClaimEntity`): what is stored in the database, with types the database understands,
- **domain model** (`Claim`): what the rest of the app uses, with proper types such as enums.

Mappers between them are small pure functions, easy to test alone (as `StepsTest` does).

```kotlin
BigDecimal("123.45").movePointRight(2).longValueExact()   // 12345, exactly (no Double)

enum class Status { OPEN, CLOSED, UNKNOWN }
val status = Status.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: Status.UNKNOWN

fun observe(): Flow<List<Item>> = dao.observeAll().map { rows -> rows.map { it.toDomain() } }
```

Read more: [Java: BigDecimal](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/math/BigDecimal.html), [Enum classes: working with entries](https://kotlinlang.org/docs/enum-classes.html#working-with-enum-constants)

### Freshness: don't call the network every time
A refresh on every screen opening wastes battery and data. The repository remembers when it last synced (`SyncMetaStore`) and skips the network while the data is younger than `maxAge`. `force = true` is for an explicit user action such as pull-to-refresh.

### One refresh at a time with `Mutex`
If the screen and a background job start a refresh at the same moment, both would call the API and both would write the database. A `Mutex` lets only one coroutine at a time into a block. The trick is to check freshness *inside* the lock: a caller that had to wait gets in after the first refresh is done, sees the new sync time, and skips the network.

```kotlin
val mutex = Mutex()

suspend fun sync(): SyncResult = mutex.withLock {
    if (isFresh()) SyncResult.Skipped          // checked inside the lock
    else SyncResult.Updated(download())
}
```

Read more: [Shared mutable state and concurrency: Mutex](https://kotlinlang.org/docs/shared-mutable-state-and-concurrency.html#mutual-exclusion)

### Catching errors in `suspend` code
The API can throw `IOException` (no network) or other exceptions (for example a parse error). Catch them around the API call and turn them into a `Failed` result. Be careful with a broad `catch`: in coroutines, cancellation is a `CancellationException`, which must not be turned into `Failed` (see ex05 and ex06).
