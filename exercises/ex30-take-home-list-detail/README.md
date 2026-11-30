# ex30 · Mini take-home: prescription list and details

**Difficulty:** hard · **Time:** 50 min · **Category:** Practice · take-home task · **Type:** implement

## Goal
Write the logic behind two screens, a prescription list and the details of one prescription, like in a short take-home task. Try to finish in 50 minutes.

The repository (only an interface) and the screen models are given. You write everything in between:
- small pure functions that turn a `Prescription` into what the screen shows (a title, "Valid until …", a badge) and sort the list,
- `PrescriptionListViewModel`, which handles loading, an empty list, a refresh, and errors with and without saved data,
- `PrescriptionDetailViewModel`, which shows one prescription by the id it gets from navigation.

Example: a prescription valid until yesterday and not redeemed gets the badge `EXPIRED`.

- **Code:** `src/main/kotlin/katas/ex30/ViewModels.kt` (the domain, the repository interface and the screen states are in `Domain.kt`)
- **Tests:** `StepsTest.kt` checks the small functions one by one; `TakeHomeTest.kt` checks the ViewModels.
- **Run:** `./gradlew :ex30-take-home-list-detail:testDebugUnitTest`. To run only the step tests: `./gradlew :ex30-take-home-list-detail:testDebugUnitTest --tests '*StepsTest'`

## Task
Work in `ViewModels.kt`. Don't change `Domain.kt`. Keep the names and signatures, because the tests use them. Do the steps in order; steps 1–5 are pure functions that the ViewModels then use.

1. **`todayInWarsaw(clock)`**: return today's date in the `Europe/Warsaw` time zone, read from `clock` (never from `LocalDate.now()` without a clock). The test clock is at 23:30 UTC on 11 March, which is already 00:30 on 12 March in Warsaw, so the answer is `2026-03-12`.

2. **`badgeFor(prescription, today)`**: choose the badge. Check in this order:
   - `redeemed == true` → `REDEEMED`, even when the date has already passed,
   - `validUntil` is before `today` → `EXPIRED`,
   - otherwise (valid until today or later) → `ACTIVE`. A prescription valid until today is still active.

3. **`Prescription.toItem(clock)`**: build the list row `PrescriptionItem(id, title, subtitle, badge)`:
   - `title` is the drug and the dose with a space: `"Amotaks 1000 mg"`,
   - `subtitle` is `"Valid until "` and the date as `dd.MM.yyyy`: `"Valid until 05.04.2026"`,
   - `badge` comes from step 2, with today from step 1.

4. **`sortedForList(prescriptions, today)`**: return the list in display order:
   - first the active ones, the nearest `validUntil` first,
   - then the redeemed ones,
   - then the expired ones.

5. **`listStateFor(prescriptions, refresh, clock)`**: turn the data from the database and the refresh state into one screen state. Check in this order:
   - `refresh.initialLoad` is `true` (the first refresh hasn't finished) → `Loading`,
   - the list is empty and `refresh.failed` → `Error("Could not load prescriptions")`,
   - the list is empty → `Empty`,
   - otherwise → `Content(items, isRefreshing = refresh.refreshing)`, where `items` is the list sorted with step 4 and mapped with step 3. This includes a failed refresh: when there is saved data, it is still shown.

6. **`PrescriptionListViewModel`**:
   - Keep a `MutableStateFlow<RefreshStatus>` with the current refresh state.
   - `state` combines `repository.observe()` with that refresh state through `listStateFor`, and turns the result into a `StateFlow` with `stateIn(viewModelScope, ..., ListUiState.Loading)`.
   - When the ViewModel is created, start a refresh in `viewModelScope`. When it ends, `initialLoad` becomes `false`, whether it succeeded or not.
   - `onRefresh()` starts another refresh. While it runs, `refreshing` is `true`, so the screen shows `Content(..., isRefreshing = true)`; at the end it is `false` again.
   - A refresh can throw (no network). Catch the error and set `failed = true` (or `false` after a successful refresh). Don't catch `CancellationException`.
   - When a refresh fails and the database has data, send the one-off message `"No connection, showing saved data"` through `messages` (for a snackbar). Use a `Channel` and expose it with `receiveAsFlow()`, so each message is handled once.

7. **`PrescriptionDetailViewModel`**:
   - Read the prescription id from `savedStateHandle["id"]`. Navigation puts the route arguments there.
   - `state` observes `repository.observeById(id)`: a prescription → `Found(prescription.toItem(clock))`; `null` → `NotFound`. Start with `DetailUiState.Loading` in `stateIn`.

**Extra (optional):** write the list screen in Compose (a card per prescription, the badge, pull-to-refresh and a snackbar for `messages`), and two UI tests for it.

## Background

### One screen state from several sources
The list screen depends on two things that change independently: the prescriptions in the database (a `Flow` from the repository) and the state of the refresh (running, failed, the first one done). Keep both as flows and join them with `combine`: every time either one changes, the lambda gets the newest value of both and computes the screen state. `stateIn` then turns the result into a `StateFlow` that the UI collects.

Putting the decision into a pure function (`listStateFor`) makes it easy to test every case without coroutines; the ViewModel only wires the flows together.

```kotlin
private val filter = MutableStateFlow("")

val state: StateFlow<ContactsState> =
    combine(repository.observeContacts(), filter) { contacts, text ->
        contactsStateFor(contacts, text)          // a pure function
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContactsState.Loading)
```

Read more: [combine](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/combine.html), [stateIn](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/state-in.html), [UI layer: state holders](https://developer.android.com/topic/architecture/ui-layer/stateholders)

### A sealed `UiState` instead of flags
`isLoading`, `isEmpty`, `error` and `items` as separate fields allow states that make no sense, for example loading and an error at the same time. A sealed interface lists only the states the screen can really be in, and `when` over it must handle each one. Data that only exists in one state (the items) lives only in that state.

Read more: [UI layer](https://developer.android.com/topic/architecture/ui-layer), [Sealed classes](https://kotlinlang.org/docs/sealed-classes.html)

### Two kinds of errors
"Could not load anything" and "could not refresh, but I have older data" need different UI:
- no data → a full-screen error is the screen state (`Error`),
- old data → the content stays, and a short one-off message (a snackbar) tells the user the data may be old.

A one-off message is not part of the state: it must be shown once, not again after a screen rotation. Send it through a `Channel` exposed as a `Flow` (see ex10).

```kotlin
private val _events = Channel<String>(Channel.BUFFERED)
val events: Flow<String> = _events.receiveAsFlow()

_events.send("Saved")      // inside a coroutine; or trySend(...) outside
```

Read more: [UI events](https://developer.android.com/topic/architecture/ui-layer/events)

### "Today" and time zones
`LocalDate.now()` uses the device's time zone and the real time, so a test can't control it. Pass a `Clock` and ask for the date in a given zone: `LocalDate.now(clock.withZone(ZoneId.of("Europe/Warsaw")))`. Around midnight the date in UTC and in Warsaw differ, which is exactly what the test checks.

```kotlin
val today = LocalDate.now(clock.withZone(ZoneId.of("Asia/Tokyo")))
LocalDate.of(2026, 1, 9).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))   // "09.01.2026"
date.isBefore(today)
```

Read more: [java.time.Clock](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/Clock.html), [DateTimeFormatter patterns](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/format/DateTimeFormatter.html#patterns)

### Sorting by several criteria
`sortedWith(compareBy(...).thenBy(...))` sorts by the first key, and by the next key only when the first ones are equal. For groups, map each element to a number or an enum whose order is the order you want.

```kotlin
tasks.sortedWith(compareBy<Task> { if (it.done) 1 else 0 }.thenBy { it.dueDate })
```

Read more: [Ordering](https://kotlinlang.org/docs/collection-ordering.html)

### Navigation arguments in `SavedStateHandle`
Navigation puts the route arguments into the `SavedStateHandle` of the screen's ViewModel, so the ViewModel can read the id without the UI passing it in (see ex15 and ex29). `checkNotNull(savedStateHandle["id"])` fails right away with a clear message when the argument is missing.

Read more: [Saved state module for ViewModel](https://developer.android.com/topic/libraries/architecture/viewmodel/viewmodel-savedstate)
