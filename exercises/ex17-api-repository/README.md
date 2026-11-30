# ex17 · Repository over an API: mapping, errors, cache

**Difficulty:** medium · **Time:** 40 min · **Category:** Data · network repository · **Type:** implement

## Goal
Write a repository that only talks to the network (no database): it maps DTOs to the domain, turns exceptions into domain errors, caches results and sends only one request when several callers ask for the same pharmacy at once. `PharmacyApi` fakes Retrofit, so tests are plain JVM.

A "Pharmacy details" screen loads its data straight from the network. Between the API and the screen sits a repository that:
- turns the API model (opening hours as text, `"08:00-20:00"`) into the app model (two times),
- turns exceptions into a few results the UI can show: `Offline`, `NotFound`, `Server`,
- remembers a successful answer for a while, so going back and forth is instant,
- makes sure three screens asking for the same pharmacy at the same moment cause only one request.

- **File:** `PharmacyRepository.kt` (types in `Contracts.kt`)
- **Run:** `./gradlew :ex17-api-repository:test`
- **Small steps:** `StepsTest.kt` tests single building blocks, start there: `./gradlew :ex17-api-repository:test --tests '*StepsTest'`

## Task
1. `PharmacyDto.toDomain()`: `"08:00-20:00"` → `opensAt`, `closesAt`. Spaces around the dash are fine (`"07:30 - 22:00"`). Missing hours or a strange format → both `null`.
2. `pharmacy(id)` returns an `Outcome`:
   - success → `Outcome.Success(pharmacy)`,
   - `IOException` → `Failure(Offline)`, `HttpError(404)` → `Failure(NotFound)`, other `HttpError` → `Failure(Server)`.
3. Keep a successful result in memory for `ttl` (measured with `Clock`); an entry exactly `ttl` old is stale. Don't cache errors.
4. Several calls for the same `id` at the same time make **one** API request.

**Extra (optional):** add `invalidate(id)` and describe how this cache differs from the HTTP cache in OkHttp.

## Background
- DTO = the shape of the API, domain model = the shape your app needs. A mapper is a pure function between them.
- Upper layers should see domain errors (`Offline`, `NotFound`), not HTTP exceptions.
- Request deduplication: keep the running request (`CompletableDeferred` or `async`) in a map; later callers `await()` it.
- Guard the maps with a `Mutex`, but make the network call **outside** the lock.

## Reference
Syntax you will likely need. The examples use other data than the task, so they show the API, not the solution.

```kotlin
sealed interface LoadResult {
    data class Ok(val user: User) : LoadResult
    data object Offline : LoadResult
    data object Missing : LoadResult
}

suspend fun load(id: String): LoadResult = try {
    LoadResult.Ok(api.user(id).toDomain())
} catch (e: IOException) {
    LoadResult.Offline
} catch (e: HttpError) {
    when (e.code) {
        404 -> LoadResult.Missing
        else -> throw e
    }
}

"10:30-18:00".split("-")                              // [10:30, 18:00]
runCatching { LocalTime.parse("10:30") }.getOrNull()  // 10:30, or null for bad text

val isFresh = Duration.between(savedAt, clock.instant()) < ttl

val mutex = Mutex()
mutex.withLock { cache[id] = entry }                  // guard shared maps

val pending = CompletableDeferred<User>()
pending.complete(user)            // or pending.completeExceptionally(error)
pending.await()                   // every waiter gets the same result
```

- [Android: data layer](https://developer.android.com/topic/architecture/data-layer)
- [Kotlin: shared mutable state (Mutex)](https://kotlinlang.org/docs/shared-mutable-state-and-concurrency.html)
- [Java: Duration](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/Duration.html)
