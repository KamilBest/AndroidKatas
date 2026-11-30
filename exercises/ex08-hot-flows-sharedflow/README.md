# ex08 · Hot flows: `StateFlow` vs `SharedFlow` vs `Channel`, `shareIn`

**Difficulty:** medium · **Time:** 45 min · **Category:** Flow · hot streams · **Type:** implement

## Goal
Pick the right hot stream for three cases: an event bus, a work queue and a shared sensor.

A hot stream sends values whether anyone collects them or not. Kotlin has three common ones, and each behaves differently: `StateFlow` always holds one current value, `SharedFlow` sends each event to everyone who is listening right now, and `Channel` is a queue where each item is taken by exactly one receiver.

You get three real cases from an app, and for each one you pick and configure the right stream: session events (like "session expired") that every open screen must see, a download queue where two workers must never take the same file, and one heart rate sensor shared by several screens.

- **Code:** `src/main/kotlin/katas/ex08/HotFlows.kt`
- **Tests:** `src/test/kotlin/katas/ex08/HotFlowsTest.kt`
- **Run:** `./gradlew :ex08-hot-flows-sharedflow:test`

## Task
1. **`SessionEvents`: an event bus.**
   - `events` sends each event to everyone who is collecting at that moment. Someone who starts collecting later doesn't get older events.
   - `publish(event)` is a normal (not `suspend`) function, because it is called from callbacks. It returns whether the event was accepted.
   - Give the stream room for 16 events waiting for a slow collector. When a 17th event comes and the room is full, drop the oldest waiting event, so `publish` still accepts the new one and returns `true`.
2. **`DownloadQueue`: a work queue.**
   - `enqueue(fileId)` adds a job. `jobs` is the stream that workers collect.
   - Each job must go to exactly one worker. With 3 workers and 9 jobs, every job is done once and all 3 workers get some of them.
3. **`HeartRateHub`: one sensor shared by many screens.**
   - `readings` shares the `sensor` flow, so that many collectors use one connection to the sensor (the test counts how many times the sensor flow starts).
   - The sensor starts when the first collector arrives and stops 2 seconds after the last one leaves. A short gap (like a screen rotation) must not restart it.
   - A new collector gets the latest reading right away, without waiting for the next one.
   - Use `scope` (passed to the constructor) for the sharing.
4. **Think before you run: the last test in `HotFlowsTest`** (`a StateFlow collector that is slow sees only the latest value`) already passes; it doesn't need any code. Before you run it, cover its `assertEquals` line, decide what list the slow collector will see, and why. Then compare with the test.

**Extra (optional):** write a test that shows that calling `shareIn` inside a function (instead of once, in a property) creates a separate upstream for each call.

## Background

### Cold and hot streams
A normal `flow { }` is *cold*: it starts again for each collector and does nothing without one. A *hot* stream exists on its own: it holds or sends values whether or not anyone collects. Which hot stream to use depends on what the values mean.

| Need | Stream | Behaviour |
|---|---|---|
| State (what the screen shows now) | `StateFlow` | always has one current value; a new collector gets it at once; skips values a slow collector didn't manage to see (conflation) |
| Events for all current listeners | `SharedFlow` | each value goes to every current collector; configurable history (`replay`) and buffer |
| Work queue | `Channel` | each value is received by exactly one receiver |

Read more: [StateFlow and SharedFlow](https://developer.android.com/kotlin/flow/stateflow-and-sharedflow)

### `MutableSharedFlow`: replay, buffer and overflow
```kotlin
val events = MutableSharedFlow<String>(
    replay = 0,                                  // how many old values a new collector gets
    extraBufferCapacity = 8,                     // extra room for values a slow collector hasn't taken yet
    onBufferOverflow = BufferOverflow.SUSPEND,   // or DROP_OLDEST, DROP_LATEST
)
events.tryEmit("hello")                          // not suspend; returns false when there is no room
val readOnly: SharedFlow<String> = events.asSharedFlow()
```

- `replay` is the history: with `replay = 0`, someone who starts collecting later gets nothing from the past.
- `emit` is a `suspend` function: when the buffer is full it waits for room. `tryEmit` is not `suspend`, so it can't wait. It returns `false` when the value doesn't fit. With no buffer (`extraBufferCapacity = 0`) it can't store anything, so it fails whenever a collector is busy.
- `onBufferOverflow` says what happens when the buffer is full: `SUSPEND` (wait, the default), `DROP_OLDEST` (throw away the oldest waiting value) or `DROP_LATEST` (throw away the new value).
- Expose the read-only type (`SharedFlow`) and keep the `MutableSharedFlow` private, so only the owner can emit.

Read more: [API: MutableSharedFlow](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/-mutable-shared-flow.html), [API: BufferOverflow](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.channels/-buffer-overflow/)

### `Channel`: each value to one receiver
A `Channel` is a queue between coroutines: `send` (or `trySend`) puts a value in, `receive` takes one out. When several coroutines receive from the same channel, each value goes to only one of them, so the work is split between them. `Channel.UNLIMITED` gives a buffer without a limit, so `send` never waits. `receiveAsFlow()` turns the channel into a `Flow` that collectors use like any other flow; several collectors of that flow share the values instead of each getting all of them.

```kotlin
val jobs = Channel<String>(Channel.UNLIMITED)
jobs.trySend("job-1")
val jobFlow: Flow<String> = jobs.receiveAsFlow()
```

Read more: [Channels](https://kotlinlang.org/docs/channels.html), [API: receiveAsFlow](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/receive-as-flow.html)

### `shareIn`: one upstream for many collectors
Each collector of a cold flow starts its own copy of it, so three screens collecting a sensor flow would open three sensor connections. `shareIn(scope, started, replay)` runs the cold flow once in `scope` and shares its values with all collectors as a `SharedFlow`:
- `started = SharingStarted.WhileSubscribed(stopTimeoutMillis)` starts the upstream when the first collector arrives and stops it `stopTimeoutMillis` after the last one leaves. The delay lets it survive short gaps such as a screen rotation.
- `replay` is how many of the latest values a new collector gets at once.

Call `shareIn` once and keep the result in a property. Calling it inside a function creates a new shared flow, with its own upstream, on every call.

```kotlin
val shared: SharedFlow<Int> = upstream.shareIn(
    scope,
    SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
    replay = 0,
)
```

Read more: [API: shareIn](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/share-in.html), [API: SharingStarted](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/-sharing-started/)

### `StateFlow` conflation
`StateFlow` keeps only the current value. If it changes several times while a collector is still busy with an older value, the collector doesn't see the values in between: when it is ready again, it gets whatever is current at that moment. This is fine for state (a screen only needs to show the newest state) but wrong for events, which is why events go to a `SharedFlow` or `Channel`.

Read more: [API: StateFlow](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/-state-flow/)
