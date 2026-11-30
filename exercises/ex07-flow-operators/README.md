# ex07 · Flow: search with debounce, and callbackFlow

**Difficulty:** hard · **Time:** 45 min · **Category:** Flow · operators · **Type:** implement

## Goal
Build a drug search that doesn't call the API on every key press, and turn a sensor API with a listener into a `Flow`.

A search field: the user quickly types `i`, `ib`, `ibu`, `ibup`. Calling the API on every key press would send 4 requests, and the answers could come back in the wrong order. A good search waits until the user stops typing, skips queries that are too short or the same as the last one, and shows only the answer to the newest query.

The screen observes one `StateFlow<SearchState>`, which is `Idle`, `Loading`, `Results` or `Error`. Example: typing `ibup` within 300 ms makes one API call, for `ibup`, and the state goes from `Idle` to `Loading` to `Results`.

The second part takes a heart rate sensor that reports values to a listener and turns it into a `Flow`.

- **Code:** `src/main/kotlin/katas/ex07/Flows.kt`
- **Tests:** `src/test/kotlin/katas/ex07/StepsTest.kt` (small building blocks, start here) and `src/test/kotlin/katas/ex07/FlowsTest.kt`
- **Run:** `./gradlew :ex07-flow-operators:test`, or only the small steps: `./gradlew :ex07-flow-operators:test --tests '*StepsTest'`

## Task
1. **`normalizeQuery(raw)`**: remove spaces from the start and end of the text (`trim()`). If the result has fewer than 2 characters, return `null`; otherwise return the trimmed text. `StepsTest` checks this function alone.
2. **`DrugSearch.state`**: build a `StateFlow<SearchState>` from the `queries` flow (the text in the search field after each key press):
   - The first value, before anything is typed, is `Idle`.
   - Wait until the text hasn't changed for 300 ms and only then use it. Earlier texts are skipped.
   - Normalize the text with `normalizeQuery`. When it returns `null` (too short), the state is `Idle` and the API is not called.
   - When the normalized query is the same as the previous one (for example `apap` and then `apap `), do nothing: no new state and no API call.
   - For a new query: first `Loading`, then call `api.search(query)` and emit `Results(drugs)`. If the call throws, emit `Error(message)` with the exception's `message`.
   - When a new query comes while the previous request is still running, cancel the previous request. Only the answer to the newest query may reach the state.
   - An error ends only that one query. The next query must work normally.
   - Use `scope` (passed to the constructor) to turn the flow into a `StateFlow`.
3. **`HeartRateSensor.readings()`**: return a `Flow<Int>` that, when someone starts collecting it, registers a `HeartRateListener` on the sensor and emits every `bpm` the listener gets. When the collector stops (is cancelled), the listener must be unregistered. Use `callbackFlow`.

**Extra (optional):** add `retryWhen` that retries a query once after 1 s on `IOException`, and test it with virtual time.

## Background

### Flow: cold streams of values
A `Flow<T>` is a stream of values that arrive over time. A normal `flow { }` is *cold*: it doesn't do anything until someone calls `collect`, and each collector runs it again from the start. You transform a flow with operators, much like a list: `map`, `filter`, and others below. Each operator returns a new flow, and nothing runs until the end of the chain is collected.

Read more: [Asynchronous Flow](https://kotlinlang.org/docs/coroutines-flow.html), [Kotlin flows on Android](https://developer.android.com/kotlin/flow)

### Operators for a search field
```kotlin
// debounce needs @OptIn(FlowPreview::class), flatMapLatest needs @OptIn(ExperimentalCoroutinesApi::class)
query.debounce(300)                              // emits a value only after 300 ms with no newer value
query.map { it.trim() }                          // changes each value
flowOf("a", "ab", "ab").distinctUntilChanged()   // a, ab: skips a value equal to the previous one
```

- `debounce(ms)` waits until the source stays quiet for `ms`, then emits the last value. Values that are replaced sooner are dropped.
- `distinctUntilChanged()` skips a value that is equal to the one right before it. Where you put it in the chain matters: before or after normalizing gives different results for `apap` and `apap `.
- Steps that emit more than one state for one query (`Loading` and then the result) need an inner `flow { emit(...); emit(...) }`.

Read more: [API: debounce](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/debounce.html), [API: distinctUntilChanged](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/distinct-until-changed.html)

### `flatMapLatest`: only the newest request counts
`flatMapLatest { value -> innerFlow }` starts a new inner flow for each value. When the next value arrives, it cancels the inner flow that is still running and starts a new one. For a search this means a slow answer to an old query is thrown away instead of overwriting the newer results.

```kotlin
ids.flatMapLatest { id -> flow { emit(load(id)) } }   // a new id cancels the old load
```

Read more: [API: flatMapLatest](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/flat-map-latest.html)

### Errors in a flow: `catch`
An exception thrown in a flow ends the whole flow. The `catch { e -> ... }` operator catches exceptions from the operators *above* it in the chain (upstream), and it can `emit` a value instead. After `catch`, the flow it wraps is finished. So if `catch` sits on the outer search flow, the first error stops the whole search. If it sits on the inner flow of one query (inside `flatMapLatest`), only that query ends and the search keeps working.

```kotlin
flow { emit(api.call()) }
    .onStart { emit(Placeholder) }               // emitted before the first value
    .catch { e -> emit(Failed(e.message)) }      // catches errors from the flow above
```

Read more: [Handle exceptions in flows](https://kotlinlang.org/docs/coroutines-flow.html#handle-exceptions-in-flows)

### From a cold flow to `StateFlow`: `stateIn`
A screen wants a `StateFlow`: it always has a current value and new collectors get it at once. `stateIn(scope, started, initialValue)` runs the cold flow in `scope` and keeps its latest value. `SharingStarted` decides when it runs: `Eagerly` starts at once, and `WhileSubscribed(5_000)` runs while someone collects and stops 5 s after the last collector leaves (long enough to survive a screen rotation).

```kotlin
val state: StateFlow<String> = query.stateIn(scope, SharingStarted.WhileSubscribed(5_000), "")
```

Read more: [StateFlow and SharedFlow](https://developer.android.com/kotlin/flow/stateflow-and-sharedflow), [API: stateIn](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/state-in.html)

### `callbackFlow`: a listener as a flow
`callbackFlow { ... }` builds a flow from a callback API. Inside the block you register a listener that sends values with `trySend(value)`. At the end you must call `awaitClose { ... }`: it keeps the flow open while someone collects, and runs its block when the collector stops. That is where you unregister the listener. Without `awaitClose` the flow would end right away (and `callbackFlow` throws an error to remind you).

```kotlin
fun values(): Flow<Int> = callbackFlow {
    val listener = Listener { value -> trySend(value) }
    source.register(listener)
    awaitClose { source.unregister(listener) }   // runs when the collector stops
}
```

Read more: [API: callbackFlow](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/callback-flow.html)

### Testing flows with Turbine
The tests use [Turbine](https://github.com/cashapp/turbine): `flow.test { ... }` collects the flow, `awaitItem()` waits for the next value, and `expectNoEvents()` fails if anything was emitted. Together with `runTest` and virtual time (`advanceTimeBy`), a test can type, wait 300 ms and check exactly which states came out.

Read more: [Testing Kotlin flows on Android](https://developer.android.com/kotlin/flow/test)
