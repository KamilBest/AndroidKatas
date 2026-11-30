# ex17 · Repository over an API: mapping, errors, cache

**Difficulty:** medium · **Time:** 40 min · **Category:** Data · network repository · **Type:** implement

## Goal
Write a repository that only talks to the network (no database): it maps the API model to the domain model, turns exceptions into domain errors, keeps results in memory for a while, and sends only one request when several callers ask for the same pharmacy at once.

A "Pharmacy details" screen loads its data straight from the network. Between the API and the screen sits a repository that:
- turns the API model (opening hours as text, `"08:00-20:00"`) into the app model (two times),
- turns exceptions into a few results the UI can show: `Offline`, `NotFound`, `Server`,
- remembers a successful answer for a while, so going back and forth is instant,
- makes sure three screens asking for the same pharmacy at the same moment cause only one request.

`PharmacyApi` stands in for a Retrofit interface: it throws `IOException` when there is no network and `HttpError(code)` for an HTTP error, like Retrofit does. So the tests run as plain JVM tests.

- **Code:** `src/main/kotlin/katas/ex17/PharmacyRepository.kt`. The API model, the domain model, `DataError` and `Outcome` are in `Contracts.kt`.
- **Tests:** `src/test/kotlin/katas/ex17/StepsTest.kt` (the small functions, start there) and `src/test/kotlin/katas/ex17/PharmacyRepositoryTest.kt` (the repository)
- **Run:** `./gradlew :ex17-api-repository:test`, or only the small steps: `./gradlew :ex17-api-repository:test --tests '*StepsTest'`

## Task
1. **`parseOpeningHours(text)`**: turn `"08:00-20:00"` into the pair `(08:00, 20:00)` of `LocalTime`. Spaces around the dash are allowed (`"07:30 - 22:00"`). Return `null` when the text is `null` or doesn't have exactly two valid times separated by a dash (for example `"all day"` or `"8-20-22"`).
2. **`PharmacyDto.toDomain()`**: copy `id`, `name` and `rating`, and fill `opensAt` and `closesAt` from `parseOpeningHours(openingHours)`. When the hours can't be parsed, both are `null`.
3. **`HttpError.toDataError()`**: code 404 gives `NotFound`, any other code gives `Server`.
4. **`isFresh(fetchedAt, now, ttl)`**: `true` when less than `ttl` has passed between `fetchedAt` and `now`. An entry exactly `ttl` old is no longer fresh.
5. **`PharmacyRepository.pharmacy(id)`** returns an `Outcome`:
   - On success, `Outcome.Success(dto.toDomain())`.
   - On `IOException`, `Outcome.Failure(DataError.Offline)`. On `HttpError`, `Outcome.Failure(error.toDataError())`.
   - **Cache:** keep each successful result in memory together with the time it was fetched (`clock.instant()`). While it is fresh (step 4, with the repository's `ttl`), return it without calling the API. Never keep failures: the next call tries the API again.
   - **One request at a time per id:** when a call for an `id` comes while a request for the same `id` is still running, don't start a second request; wait for the running one and return its result. Requests for different ids run independently.

**Extra (optional):** add `invalidate(id)` and describe how this cache differs from the HTTP cache in OkHttp.

## Background

### The repository and the data layer
In Android's recommended architecture, a repository is the single entry point to some data. The UI and the domain don't know whether the data comes from the network, a database or memory; they call the repository. The repository hides the details: the API format, the exceptions, the caching.

Read more: [Data layer](https://developer.android.com/topic/architecture/data-layer)

### DTOs and mappers
A DTO (data transfer object) mirrors what the API sends: often text, optional fields, names chosen by the backend. The domain model is what the app needs, with proper types (`LocalTime` instead of `"08:00"`). A mapper is a pure function from one to the other, usually an extension function like `toDomain()`, easy to test on its own.

```kotlin
"10:30-18:00".split("-")                              // [10:30, 18:00]
" 18:00 ".trim()                                      // "18:00"
runCatching { LocalTime.parse("10:30") }.getOrNull()  // 10:30, or null for bad text
```

Read more: [Java: LocalTime.parse](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/LocalTime.html#parse(java.lang.CharSequence))

### Domain errors instead of exceptions
The screen shouldn't need to know HTTP codes or `IOException`. The repository catches them and returns a small set of results that mean something to the user: "you are offline", "this pharmacy doesn't exist", "something is wrong on the server". A sealed type like `Outcome` makes the caller handle both success and failure.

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
    if (e.code == 404) LoadResult.Missing else throw e
}
```

### An in-memory cache with a TTL
TTL (time to live) is how long a cached value counts as fresh. Store the value with the instant it was fetched; on the next call, compare that with the current time from the injected `Clock`. Using a `Clock` (not `Instant.now()`) lets the test move time forward.

```kotlin
val isFresh = Duration.between(savedAt, clock.instant()) < ttl
```

Read more: [Java: Duration](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/Duration.html)

### Request deduplication with `CompletableDeferred`
To share one running request between callers, keep it in a map by id. The first caller starts the request and puts a `CompletableDeferred` (a result that will be filled in later) into the map. Later callers find it and `await()` it, so they all get the same result. When the request ends, the first caller completes the deferred and removes it from the map. A coroutine started with `async` gives a `Deferred` that works the same way.

```kotlin
val pending = CompletableDeferred<User>()
pending.complete(user)            // or pending.completeExceptionally(error)
pending.await()                   // every waiter gets the same result
```

Read more: [API: CompletableDeferred](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-completable-deferred/)

### Guarding shared maps with `Mutex`
Several coroutines read and write the cache and the map of running requests, so these changes must not overlap. `Mutex.withLock { }` lets one coroutine at a time into the block. Unlike `synchronized`, it suspends instead of blocking a thread. Keep only the map changes inside the lock and make the network call outside it; otherwise every request, even for other ids, waits for the one in progress.

```kotlin
val mutex = Mutex()
mutex.withLock { cache[id] = entry }
```

Read more: [Shared mutable state and concurrency: Mutex](https://kotlinlang.org/docs/shared-mutable-state-and-concurrency.html#mutual-exclusion)
