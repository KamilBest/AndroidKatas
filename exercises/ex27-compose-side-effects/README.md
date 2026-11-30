# ex27 · Compose: side effects and lifecycle

**Difficulty:** hard · **Time:** 45 min · **Category:** Compose · side effects · **Type:** implement

## Goal
Write four small composables. Each one needs a different side effect API.

A composable function can run many times: Compose calls it again (recomposes it) every time the state it reads changes. Work that must not repeat on every run, like loading data, registering a listener or starting a timer, is a *side effect*. Compose has special functions that tie this work to the life of the composable: they start it when the composable appears on screen, restart it when a key changes, and stop it when the composable leaves the screen.

- **Code:** `src/main/kotlin/katas/ex27/SideEffects.kt`
- **Tests:** `src/test/kotlin/katas/ex27/SideEffectsTest.kt`
- **Run:** `./gradlew :ex27-compose-side-effects:testDebugUnitTest` (an Android module; the tests run on the JVM with Robolectric)

## Task
Work in `SideEffects.kt`. Keep the function signatures, because the tests call them. `HeartRateSensor` and `HeartRateListener` are given; don't change them.

1. **`DrugInfo(drugId, load)`: load data for the current id.**
   - While loading, show the text `"Loading…"` (with the single `…` character, not three dots).
   - Call `load(drugId)` in a coroutine and show the text it returns.
   - When `drugId` changes, cancel the load that is still running and start a new one for the new id. Show `"Loading…"` again until the new result arrives.
   - Use `LaunchedEffect` with `drugId` as the key, and keep the result in `remember { mutableStateOf(...) }`.

2. **`SensorReadout(sensor)`: register a listener and always unregister it.**
   - When the composable appears, create a `HeartRateListener` and pass it to `sensor.register(...)`.
   - Each value from the listener updates the text: `"72 bpm"` for 72. Before the first value, show `"—"` (an em dash).
   - When the composable leaves the screen, call `sensor.unregister(...)` with the same listener object. Otherwise the sensor keeps a reference to it, and the listener leaks.
   - Use `DisposableEffect` with `sensor` as the key.

3. **`AutoLogout(timeoutMs, onTimeout)`: a timer that calls the newest callback.**
   - Wait `timeoutMs` milliseconds once, then call `onTimeout`.
   - The parent can pass a new `onTimeout` lambda while the timer runs. The timer must not start again from zero, but at the end it must call the **newest** lambda, not the one it got at the start.
   - Use `rememberUpdatedState(onTimeout)` together with `LaunchedEffect`. Think about which key makes the effect start only once.

4. **`EventsCollector(events, onEvent)`: handle events only while the screen is visible.**
   - Collect `events` and call `onEvent` for each one, but only while the lifecycle is at least `STARTED`.
   - When the app goes to the background (the lifecycle drops to `CREATED`), stop collecting. An event sent then stays in the channel and is handled after the app comes back.
   - Get the lifecycle owner from `LocalLifecycleOwner.current` and use `repeatOnLifecycle(Lifecycle.State.STARTED)` inside a `LaunchedEffect`. Use the `LocalLifecycleOwner` from `androidx.lifecycle.compose`, because the test provides its own owner through that one.

**Extra (optional):** write `DrugInfo` again with `produceState`, and explain how it differs from `LaunchedEffect` + `remember`.

## Background

### Recomposition and side effects
Compose builds the UI by calling composable functions. When state that a composable reads changes, Compose calls the function again; this is *recomposition*. It can happen many times per second, in any order, and Compose may skip calls. So the body of a composable should only describe the UI. If you call `load(id)` or `sensor.register(...)` directly in the body, it runs again on every recomposition: the data loads many times and listeners pile up.

The side effect APIs solve this. Each one is tied to the composable's place in the UI tree: it starts when the composable enters the composition and is cleaned up when it leaves.

Read more: [Side-effects in Compose](https://developer.android.com/develop/ui/compose/side-effects), [Lifecycle of composables](https://developer.android.com/develop/ui/compose/lifecycle)

### `LaunchedEffect`: a coroutine with keys
`LaunchedEffect(key1, key2, ...) { ... }` starts a coroutine when the composable appears. When any key changes, Compose cancels that coroutine and starts a new one with the new values. When the composable leaves the screen, the coroutine is cancelled. A key that never changes, like `Unit` or `true`, means "run once while on screen".

```kotlin
@Composable
fun Price(productId: String, fetchPrice: suspend (String) -> Int) {
    var price by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(productId) {
        price = null                    // show the loading state again for the new id
        price = fetchPrice(productId)   // cancelled if productId changes in the meantime
    }
    Text(price?.let { "$it zł" } ?: "Loading…")
}
```

### `DisposableEffect`: register and clean up
`DisposableEffect(key) { ... onDispose { ... } }` runs its block when the composable appears (or the key changes), and runs `onDispose` when it leaves the screen (or before running again for a new key). It is the right place for APIs that need a pair of calls: register/unregister, add/remove, start/stop. The block must end with `onDispose`.

```kotlin
DisposableEffect(locationSource) {
    val listener = LocationListener { location -> lastLocation = location }
    locationSource.addListener(listener)
    onDispose { locationSource.removeListener(listener) }   // the same listener object
}
```

### `rememberUpdatedState`: the newest value in a long effect
A lambda inside `LaunchedEffect(Unit)` captures the values from the moment the effect started. If the parent later passes a new callback, the running effect still holds the old one. You could add the callback as a key, but then every new callback restarts the effect, and a timer would start from zero.

`val current by rememberUpdatedState(value)` keeps a state that is updated on every recomposition. The effect reads `current` at the moment it needs it, so it always gets the newest value, and the effect itself doesn't restart.

```kotlin
@Composable
fun Splash(onDone: () -> Unit) {
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {          // runs once, the countdown is never restarted
        delay(2_000)
        currentOnDone()             // the lambda passed most recently
    }
}
```

### Lifecycle-aware collecting: `repeatOnLifecycle`
An Android screen has a lifecycle: `CREATED` → `STARTED` (visible) → `RESUMED` (in focus), and back down when the app goes to the background. A plain `flow.collect { }` in `LaunchedEffect` keeps working in the background too. For one-off events like "show a snackbar" or "navigate", that means handling them when the user can't see the result.

`lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { ... }` runs the block when the lifecycle reaches `STARTED`, cancels it when the lifecycle drops below `STARTED`, and runs it again from the start when it comes back. Events sent through a `Channel` while nothing collects simply wait in the channel. In Compose, the lifecycle owner of the current screen comes from `LocalLifecycleOwner.current`.

```kotlin
val lifecycleOwner = LocalLifecycleOwner.current     // androidx.lifecycle.compose.LocalLifecycleOwner
LaunchedEffect(messages, lifecycleOwner) {
    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
        messages.collect { message -> showToast(message) }
    }
}
```

Read more: [Use Kotlin coroutines with lifecycle-aware components](https://developer.android.com/topic/libraries/architecture/coroutines), [Handling lifecycles](https://developer.android.com/topic/libraries/architecture/lifecycle)

### `produceState` (for the Extra)
`produceState(initialValue, key) { value = ... }` combines `remember { mutableStateOf(initialValue) }` and `LaunchedEffect(key)` into one call that returns a `State`. Inside the block you set `value`. See [produceState](https://developer.android.com/develop/ui/compose/side-effects#producestate).
