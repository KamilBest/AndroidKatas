# ex13 · Refactor to testable code

**Difficulty:** medium · **Time:** 45 min · **Category:** Testability · refactoring · **Type:** refactor

## Goal
Turn an untestable booking service into a class that gets all its dependencies through the constructor, so the ready tests pass. What the service does must not change.

`BookingService` books a doctor's visit and works in production, but you can't test it. It reads the real clock, makes random ids, calls a global HTTP singleton and starts background work in `GlobalScope`. A test can't say "it is Wednesday 9:00", can't know the id in advance, and can't replace the network.

You refactor it into a class that receives all of these through its constructor. The ready tests pass fakes: a fixed clock, a fixed id, a fake API and fake analytics.

- **Code:** `src/main/kotlin/katas/ex13/BookingService.kt`. The KDoc on `BookingService` describes what it does; that behaviour stays the same.
- **Tests:** `src/test/kotlin/katas/ex13/BookingServiceTest.kt` (ready; it describes the API after the refactor)
- **Run:** `./gradlew :ex13-make-it-testable:test :ex13-make-it-testable:detektMain`

**The tests don't compile with the starter code.** They use types that don't exist yet (`BookingApi`, `Analytics`) and create `BookingService(...)` with constructor arguments, while it is now an `object`. They compile once you have done step 2.

## Task
1. **Find the hidden dependencies.** In `BookingService.kt`, find every place that a test can't control: `LocalDateTime.now()`, `UUID.randomUUID()`, `HttpClient` (a global singleton), `AnalyticsSdk`, `GlobalScope` and `Dispatchers.IO`, and `println`. For each one, think about what it makes impossible in a test.
2. **Change `object BookingService` into a class with a constructor**, in this order, because the tests call it like this: `BookingService(clock, ids, api, analytics, appScope)`.
   - `clock: java.time.Clock`: the source of "now".
   - `ids`: a `fun interface` (you choose its name, for example `IdGenerator`) with one function that takes no arguments and returns a `String`. The test passes a lambda: `{ "abc123-def" }`.
   - `api: BookingApi`, a new interface: `interface BookingApi { suspend fun reserve(request: BookingRequest) }`. It replaces the call to `HttpClient.post(...)`.
   - `analytics: Analytics`, a new interface: `interface Analytics { suspend fun track(event: String, params: Map<String, String>) }`. It replaces `AnalyticsSdk.send(...)`.
   - `appScope: kotlinx.coroutines.CoroutineScope`: the scope for background work, instead of `GlobalScope`.

   You can keep `HttpClient` and `AnalyticsSdk` in the file (in a real app they would be wrapped by production implementations of the new interfaces), but `BookingService` must not use them.
3. **Keep the same behaviour** (`book(patientId, slot)`):
   - "Now" is the current time of `clock` in the `Europe/Warsaw` time zone. A slot less than 2 hours from now gives `TooLate`. Exactly 2 hours is fine.
   - A slot on Saturday or Sunday gives `ClinicClosed`, and the API is not called.
   - The id comes from `ids`. The request sent with `api.reserve(...)` is `BookingRequest(id, patientId, slot)`.
   - If `reserve` throws `IOException`, return `Failed(retryable = true)`. Any other exception gives `Failed(retryable = false)`.
   - On success, start `analytics.track("booking_created", mapOf("id" to id))` in `appScope` without waiting for it (fire-and-forget), and return `Booked(id, "WAW-" + the first 6 characters of id in upper case)`.
4. **Make `detektMain` pass.** The project's [detekt](https://detekt.dev/) rules report `GlobalScope` and a hard-coded `Dispatchers.IO`, among others. Run the command from the top of this README and fix what it reports.

**Extra (optional):** add your own test for the 2-hour limit across a daylight saving time change (for example the night of 29 March 2026 in Warsaw).

## Background

### Hidden dependencies
A hidden dependency is anything a piece of code uses without receiving it from outside, so a test can't replace it:
- the current time (`now()`): the result depends on when the test runs,
- random values (`UUID.randomUUID()`): the test can't know the expected id,
- global singletons (`object HttpClient`): real network calls, shared state between tests,
- `GlobalScope`: work that lives longer than the test and that the test can't wait for,
- `println` and other direct side effects: nothing to check in a test.

### Constructor injection and seams
The fix is to make each dependency a constructor parameter, typed as an interface (or an abstract type like `Clock`). Production code passes the real implementation; a test passes a fake. Such a parameter is a *seam*: a place where you can change behaviour without editing the class. This is what "dependency injection" means at its simplest, with no library needed.

```kotlin
fun interface IdGenerator { fun newId(): String }
interface Analytics { suspend fun track(name: String) }

class Greeter(
    private val clock: Clock,
    private val ids: IdGenerator,
    private val analytics: Analytics,
    private val appScope: CoroutineScope,               // instead of GlobalScope
) {
    fun greet(): String {
        val now = LocalDateTime.now(clock.withZone(ZoneId.of("Europe/Warsaw")))
        appScope.launch { analytics.track("greeted") }   // fire-and-forget
        return "${ids.newId()} at $now"
    }
}

// In a test
val clock = Clock.fixed(Instant.parse("2026-03-02T10:00:00Z"), ZoneOffset.UTC)
val greeter = Greeter(clock, ids = { "id-1" }, analytics = FakeAnalytics(), appScope = this)
```

Read more: [Dependency injection in Android](https://developer.android.com/training/dependency-injection), [Test doubles](https://developer.android.com/training/testing/fundamentals/test-doubles)

### `fun interface`
A `fun interface` is an interface with exactly one abstract function. Kotlin lets you create it from a lambda, so a test can write `{ "abc123-def" }` instead of an `object : IdGenerator { override fun newId() = "abc123-def" }`.

Read more: [Functional (SAM) interfaces](https://kotlinlang.org/docs/fun-interfaces.html)

### Time with a `Clock`
`java.time.Clock` gives the current instant. `LocalDateTime.now(clock.withZone(zone))` gives the local date and time in a time zone. In production you pass `Clock.systemUTC()`, in tests `Clock.fixed(instant, zone)`. The test clock is 08:00 UTC, which is 09:00 in Warsaw in March, so a slot at 10:59 local time is less than 2 hours away.

```kotlin
Duration.between(start, end) < Duration.ofHours(2)
slot.isBefore(now.plusHours(2))
date.dayOfWeek in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
"abcdef1234".take(6).uppercase()                        // ABCDEF
```

Read more: [Java: Clock](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/Clock.html)

### An injected scope instead of `GlobalScope`
Fire-and-forget work, like sending analytics, must not delay the result, so it is started with `launch` and not awaited. In `GlobalScope` nobody can cancel it or wait for it, and a test can't check it. An application scope passed in the constructor fixes this: in the app it is a scope that lives as long as the app, and in a test it is the `TestScope`, so `advanceUntilIdle()` runs the background work and the test can check it. The dispatcher is part of the scope, so the class doesn't need to name `Dispatchers.IO` itself.

Read more: [Coroutines best practices: inject dispatchers, avoid GlobalScope](https://developer.android.com/kotlin/coroutines/coroutines-best-practices)
