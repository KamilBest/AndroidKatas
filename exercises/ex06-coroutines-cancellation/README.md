# ex06 · Cancellation: callback to suspend, cooperative cancellation, `NonCancellable`

**Difficulty:** hard · **Time:** 45 min · **Category:** Coroutines · cancellation · **Type:** implement

## Goal
Write code that reacts correctly when its coroutine is cancelled: it removes the listener, stops the loop and still cleans up.

On Android coroutines are cancelled all the time: the user leaves the screen, a ViewModel is cleared, a newer search replaces the old one. Cancelling only *asks* a coroutine to stop. The code has to notice it and clean up, otherwise a GPS listener keeps running, a loop keeps using the CPU, or a lock is never released.

`Cancellation.kt` has four small pieces, one for each of these cases: a callback API (location), a long CPU loop, cleanup that must always run, and a retry loop that ignores cancellation by mistake. You make each one stop and clean up correctly.

- **Code:** `src/main/kotlin/katas/ex06/Cancellation.kt`
- **Tests:** `src/test/kotlin/katas/ex06/CancellationTest.kt`
- **Run:** `./gradlew :ex06-coroutines-cancellation:test`

## Task
1. **`LocationClient.awaitLocation()`: turn a callback API into a `suspend` function.**
   - Call `requestLocation(callback)` and pause until the callback is called.
   - When `onLocation(location)` is called, return that location. When `onError(error)` is called, throw that error.
   - If the coroutine is cancelled while waiting, call `cancel()` on the `RequestHandle` that `requestLocation` returned, so the client stops looking for a location. A callback that comes after cancellation must not crash.
2. **`BatchProcessor.process(items)`: stop a CPU loop on cancellation.**
   - The loop calls `onItem` for each item and has no `suspend` calls, so right now it can't notice cancellation and always runs to the end.
   - Change it so that, before each item, it checks whether the coroutine was cancelled and, if so, stops by throwing `CancellationException`. In the test the coroutine is cancelled during the 3rd item, so the 4th must never start.
3. **`Uploader.upload(file)`: always release the lock.**
   - `releaseLock()` must run after `upload(file)`, also when `upload` fails or the coroutine is cancelled during it.
   - `releaseLock()` is a `suspend` function (in the test it waits 100 ms), and in a cancelled coroutine a `suspend` call throws at once. Make sure it can still run to the end (see *Cleanup after cancellation*).
4. **`StatusPoller.pollUntilDone()`: retry on errors, but stop on cancellation.**
   - Call `api.isDone()`. When it returns `true`, return. When it returns `false`, wait `intervalMs` and ask again.
   - When `isDone()` throws `IOException`, don't stop: wait `intervalMs` and ask again.
   - When the coroutine is cancelled, stop polling. The broken version in the comment in the file catches every `Exception`, so it keeps polling after cancellation.

**Extra (optional):** write a test that shows the bug in the broken `pollUntilDone` from the comment.

## Background

### Cancellation is cooperative
`job.cancel()` doesn't stop a coroutine by force. It marks the coroutine as cancelled, and the coroutine stops the next time it checks. The checks happen:
- inside every `suspend` function from kotlinx.coroutines (`delay`, `withContext`, `await`, ...): in a cancelled coroutine they throw `CancellationException`,
- when you check yourself: `currentCoroutineContext().ensureActive()` throws `CancellationException` if the coroutine was cancelled, `isActive` returns `false`, and `yield()` checks and lets other coroutines run.

A loop that only does calculations never reaches such a check, so it ignores cancellation until it ends.

```kotlin
suspend fun crunch(items: List<Int>) {
    for (item in items) {
        currentCoroutineContext().ensureActive()   // throws if cancelled
        heavyStep(item)
    }
}
```

Read more: [Cancellation and timeouts](https://kotlinlang.org/docs/coroutines-cancellation.html), [Check for cancellation explicitly](https://kotlinlang.org/docs/coroutines-cancellation.html#check-for-cancellation-explicitly)

### Wrapping a callback API with `suspendCancellableCoroutine`
Many Android APIs report results through callbacks (location, Bluetooth, Firebase). `suspendCancellableCoroutine { cont -> ... }` pauses the coroutine and gives you a continuation `cont`. You register the callback inside the block, and the callback resumes the coroutine:
- `cont.resume(value)` makes the `suspend` function return `value`,
- `cont.resumeWithException(error)` makes it throw `error`,
- `cont.invokeOnCancellation { ... }` registers code that runs when the coroutine is cancelled while waiting. This is where you unregister the listener.

After cancellation the continuation ignores later results, so a late callback is harmless.

```kotlin
suspend fun awaitValue(): String = suspendCancellableCoroutine { cont ->
    val call = client.start(object : Callback {
        override fun onSuccess(value: String) = cont.resume(value)
        override fun onError(error: Throwable) = cont.resumeWithException(error)
    })
    cont.invokeOnCancellation { call.cancel() }
}
```

Read more: [API: suspendCancellableCoroutine](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/suspend-cancellable-coroutine.html)

### Cleanup after cancellation: `finally` and `NonCancellable`
`try { ... } finally { ... }` runs the `finally` block also when the coroutine is cancelled, because cancellation is an exception. But inside that `finally`, the coroutine is already cancelled, so any `suspend` call there throws at once and the cleanup doesn't finish. `withContext(NonCancellable) { ... }` runs a block that ignores the cancellation, so a `suspend` cleanup can complete. Use it only for short cleanup.

```kotlin
try {
    work()
} finally {
    withContext(NonCancellable) { closeSuspending() }   // can still suspend here
}
```

Read more: [Run non-cancelable blocks](https://kotlinlang.org/docs/coroutines-cancellation.html#run-non-cancelable-blocks)

### Don't catch `CancellationException` by accident
`CancellationException` is a subclass of `Exception` (through `IllegalStateException`). So `catch (e: Exception)` also catches cancellation, and a loop with such a `catch` goes on after `cancel()`. Catch only the type you expect, such as `IOException`, or rethrow `CancellationException` before a broad `catch`.

```kotlin
try {
    work()
} catch (e: CancellationException) {
    throw e
} catch (e: IOException) {
    // handle
}
```

Read more: [Exception handling](https://kotlinlang.org/docs/exception-handling.html)

### Testing with `runTest`
In `runTest`, `launch` and `async` don't start right away; `runCurrent()` runs everything that is ready now, and `advanceTimeBy(ms)` moves virtual time forward and runs what was waiting for it. `cancelAndJoin()` cancels a job and waits until it has really finished.

Read more: [Testing Kotlin coroutines on Android](https://developer.android.com/kotlin/coroutines/test)
