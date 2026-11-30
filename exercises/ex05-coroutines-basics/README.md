# ex05 · Coroutines: parallel loading, errors, timeout

**Difficulty:** medium · **Time:** 40 min · **Category:** Coroutines · structured concurrency · **Type:** implement

## Goal
Load three things in parallel for a "My insurance" screen, and decide what happens when one of them fails or is too slow.

The "My insurance" screen needs data from three endpoints: the profile, the list of policies and the list of claims. Loading them one after another takes the sum of the three times. Loading them in parallel takes only as long as the slowest one.

The interesting part is failure. Should one failed request break the whole screen, or only its own part? And what if the network is just slow? You write three functions that answer this in three ways: all or nothing, each request on its own, and a cached value when the request takes too long.

- **Code:** `src/main/kotlin/katas/ex05/Loading.kt`. The models and `InsuranceApi` are given; you implement the three functions of `Loader`.
- **Tests:** `src/test/kotlin/katas/ex05/LoadingTest.kt`. `FakeApi` at the top of the file waits a fixed time in each call (profile 300 ms, policies 500 ms, claims 200 ms, one policy 100 ms) and records which calls completed.
- **Run:** `./gradlew :ex05-coroutines-basics:test`

## Task
1. **`loadDashboard()`: all or nothing.**
   - Call `api.profile()`, `api.policyIds()` and `api.claims()` at the same time, not one after another, and put the results into a `Dashboard`. With the fake API this takes 500 ms in total (the slowest call), not 1000 ms.
   - If one of the calls throws, `loadDashboard()` throws the same exception, and the other calls are cancelled right away. They must not finish in the background.
2. **`loadPolicies(ids)`: each request on its own.**
   - Call `api.policy(id)` for every id, all at the same time.
   - Return a map from each id to its `Result`: `Result.success(policy)` when the call worked, `Result.failure(exception)` when it threw. One failed policy must not cancel or break the others.
3. **`policyOrCached(id, timeoutMs)`: a fallback for a slow network.**
   - Call `api.policy(id)`, but wait at most `timeoutMs` milliseconds.
   - If the API answers in time, return its policy. If not, stop waiting and return the policy from `cache` (the map passed to `Loader`), or `null` if the cache doesn't have it.

The tests use virtual time (see *Testing coroutines* below): `delay(1000)` finishes immediately, and `currentTime` says how much time "passed". The tests check `currentTime` to see that the calls really ran in parallel and that the timeout was respected.

**Extra (optional):** add `retryWithBackoff(times, initialDelay)` that retries a failing call with a growing delay, and test it with virtual time. It must never retry after a `CancellationException`.

## Background

### Coroutines and `suspend` functions
A coroutine is a piece of work that can pause without blocking a thread. A `suspend` function can pause, for example while it waits for the network, and the thread is free for other work in the meantime. Calling `suspend` functions one after another runs them one after another, so to run them at the same time you start a new coroutine for each.

Read more: [Coroutines basics](https://kotlinlang.org/docs/coroutines-basics.html)

### `async`/`await` and `coroutineScope`
`async { ... }` starts a new coroutine and immediately returns a `Deferred<T>`, a handle to a result that will come later. `await()` pauses until that result is ready. Starting several `async` blocks first and awaiting them afterwards runs them in parallel. `awaitAll()` waits for a whole list of `Deferred`.

`async` must be called inside a scope. `coroutineScope { ... }` creates one inside a `suspend` function and waits until all coroutines started in it finish. This is *structured concurrency*: no coroutine outlives the function that started it. In a `coroutineScope`, if one child fails, the scope cancels all its other children and then rethrows the error to the caller.

```kotlin
suspend fun loadBoth(): Pair<User, Feed> = coroutineScope {
    val user = async { api.user() }      // starts now
    val feed = async { api.feed() }      // starts now too, in parallel with user
    user.await() to feed.await()         // if one fails, the other is cancelled
}

val items: List<Item> = coroutineScope {
    ids.map { id -> async { api.item(id) } }.awaitAll()
}
```

Read more: [Composing suspending functions (`async`)](https://kotlinlang.org/docs/composing-suspending-functions.html), [Structured concurrency](https://kotlinlang.org/docs/coroutines-basics.html#coroutine-scope-and-structured-concurrency)

### `supervisorScope`: children that fail on their own
`supervisorScope { ... }` works like `coroutineScope`, with one difference: a failing child does not cancel its siblings or the scope. With `async`, the exception stays inside the `Deferred` and is thrown only when you call `await()` on it, so you can catch it there for that one child.

```kotlin
supervisorScope {
    val a = async { api.item("a") }
    val b = async { api.item("b") }
    val first = try { a.await() } catch (e: IOException) { null }  // b keeps running
}
```

Read more: [Exception handling and supervision](https://kotlinlang.org/docs/exception-handling.html#supervision)

### Don't swallow `CancellationException`
Cancellation in coroutines works by throwing `CancellationException`. If you catch every exception (`catch (e: Exception)`, or `runCatching { }` around a `suspend` call), you also catch the cancellation, and the coroutine keeps running when it was asked to stop. Catch a narrower type, or rethrow `CancellationException` first.

```kotlin
try {
    api.item("1")
} catch (e: CancellationException) {
    throw e                               // let cancellation through
} catch (e: IOException) {
    null
}
```

Read more: [Cancellation and timeouts](https://kotlinlang.org/docs/coroutines-cancellation.html)

### Timeouts
`withTimeout(ms) { ... }` cancels the block when it takes longer than `ms` and throws `TimeoutCancellationException`. `withTimeoutOrNull(ms) { ... }` does the same but returns `null` instead of throwing, which fits well with `?:` for a fallback value.

```kotlin
val item: Item = withTimeoutOrNull(500) { api.item("1") } ?: Item.Placeholder
```

Read more: [Timeout](https://kotlinlang.org/docs/coroutines-cancellation.html#timeout)

### Testing coroutines with virtual time
`runTest { ... }` runs a test with a test scheduler. `delay` inside it does not really wait: the scheduler jumps straight to the moment when the delay ends, so a test with `delay(10_000)` runs in milliseconds. `currentTime` returns how much virtual time has passed, which lets a test check timing: three calls of 300, 500 and 200 ms that ran in parallel end at 500, and one after another at 1000.

Read more: [Testing Kotlin coroutines on Android](https://developer.android.com/kotlin/coroutines/test), [kotlinx-coroutines-test](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-test/)
