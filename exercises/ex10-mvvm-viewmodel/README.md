# ex10 · ViewModel: one UiState and one-off events

**Difficulty:** hard · **Time:** 45 min · **Category:** Architecture · MVVM · **Type:** implement

## Goal
Write the ViewModel of a list screen: first load, pull-to-refresh, a full-screen error or a snackbar, and a click that opens details.

A list of claims with everything a real screen has: a first load with a spinner, pull-to-refresh and errors. The data comes from a repository: `observeClaims()` streams what is stored locally, and `refresh()` gets new data from the network (and on success the new data appears in `observeClaims()`).

The ViewModel turns this into one `ClaimsUiState` that the screen draws, plus one-off events (open details, show a snackbar) that must happen exactly once, also around a screen rotation.

Example: no data and no network shows a full-screen error with a Retry button. Old data and no network keeps the list and shows the snackbar "Could not refresh".

- **Code:** `src/main/kotlin/katas/ex10/ClaimsViewModel.kt`. The model, the repository interface, `ClaimsUiState`, `ClaimsEvent` and `formatPln` are ready in `Claims.kt`.
- **Tests:** `src/test/kotlin/katas/ex10/ClaimsViewModelTest.kt`, with `FakeClaimsRepository` at the top.
- **Run:** `./gradlew :ex10-mvvm-viewmodel:testDebugUnitTest` (this is an Android module, so the task is `testDebugUnitTest`, not `test`)

## Task
1. **Load on start.**
   - When the ViewModel is created, start collecting `repository.observeClaims()` and call `repository.refresh()` once.
   - Until that first refresh ends, `state.value.isLoading` is `true` (the default value in `ClaimsUiState`). After it ends, successfully or not, `isLoading` is `false`.
   - Map every `Claim` to a `ClaimUi`: the same `id` and `title`, `amount = formatPln(amountMinor)` (for example `"150,00 zł"`), and `isPaid = true` when the status is `PAID`. Each new list from `observeClaims()` updates `claims` in the state.
2. **Handle a failed refresh** (when `refresh()` throws):
   - If the list of claims is empty, set `error = "No connection"`. The screen shows a full-screen error with a Retry button.
   - If the list is not empty, keep the data, leave `error` as `null`, and send the event `ClaimsEvent.ShowSnackbar("Could not refresh")`.
3. **`onRefresh()` and `onRetry()`** both call `refresh()` again.
   - While a refresh started by `onRefresh()` runs, `isRefreshing` is `true`; when it ends, `false`. It doesn't change `isLoading`.
   - A successful refresh clears `error`.
4. **`onClaimClicked(id)`** sends the event `ClaimsEvent.OpenDetails(id)`.
   - An event sent while nobody collects `events` (for example during a rotation) must wait and be delivered when someone starts collecting.
   - Each event is delivered once. A collector that starts later doesn't get it again.

**Extra (optional):** build the state without `init { launch { ... } }`, only with `combine(...).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue)`, and write down what you gain and what you lose.

## Background

### ViewModel and `viewModelScope`
A `ViewModel` holds the state of a screen and survives configuration changes such as a rotation, while the Activity or Fragment is recreated. `viewModelScope` is a coroutine scope that belongs to the ViewModel: coroutines started in it are cancelled when the ViewModel is cleared (the screen is closed for good). It runs on `Dispatchers.Main`. The usual place to start loading is the `init` block.

Read more: [ViewModel overview](https://developer.android.com/topic/libraries/architecture/viewmodel), [Coroutines with lifecycle-aware components](https://developer.android.com/topic/libraries/architecture/coroutines#viewmodelscope)

### One immutable `UiState` in a `StateFlow`
The screen draws everything from one immutable data class, exposed as a read-only `StateFlow`. A private `MutableStateFlow` holds it inside the ViewModel. Change it with `update { it.copy(...) }`: `update` reads the current value and writes the new one atomically, so two coroutines changing different fields at the same time can't overwrite each other's change (which `_state.value = _state.value.copy(...)` can).

```kotlin
class ProfileViewModel(private val repo: ProfileRepository) : ViewModel() {
    private val _state = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = _state.asStateFlow()

    fun onSave() {
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true) }   // atomic read-modify-write
            repo.save()
            _state.update { it.copy(isSaving = false) }
        }
    }
}
```

Read more: [UI layer: state holders and UI state](https://developer.android.com/topic/architecture/ui-layer), [StateFlow and SharedFlow](https://developer.android.com/kotlin/flow/stateflow-and-sharedflow)

### One-off events
Navigation or a snackbar must happen once. If you keep them in the `UiState`, they show again after a rotation (the new screen reads the same state) unless the screen reports them as handled. A common solution is a `Channel` exposed as a `Flow`:
- `Channel(Channel.BUFFERED)` keeps an event while nobody collects (for example during a rotation, between the old screen and the new one) and delivers it when a collector comes.
- `receiveAsFlow()` gives each event to one collector only, so it isn't delivered twice.

A `SharedFlow` without replay would lose an event sent while nobody collects, and with replay a new collector would get the old event again.

```kotlin
private val _events = Channel<ProfileEvent>(Channel.BUFFERED)
val events: Flow<ProfileEvent> = _events.receiveAsFlow()

fun onSaved() {
    viewModelScope.launch { _events.send(ProfileEvent.Saved) }
}
```

Read more: [UI events](https://developer.android.com/topic/architecture/ui-layer/events), [Channels](https://kotlinlang.org/docs/channels.html)

### Errors in a coroutine
`refresh()` reports a failure by throwing. Catch it with `try`/`catch` around the call (catch the error you expect, such as `IOException` or `Exception`, but let `CancellationException` through; see ex05). Where you put the result depends on the state at that moment: decide based on `state.value.claims`.

### Testing a ViewModel
On a normal JVM (unit tests), `Dispatchers.Main` doesn't exist, so `viewModelScope` would crash. `MainDispatcherRule` (in the test folder) replaces it with a test dispatcher before each test. Coroutines started on it don't run right away: `runCurrent()` runs what is ready now, and `advanceUntilIdle()` runs everything until nothing is left. The fake repository uses a `CompletableDeferred` as a "gate": `refresh()` waits until the test calls `gate.complete(Unit)`, so the test can check the state while a refresh is still running.

```kotlin
Dispatchers.setMain(StandardTestDispatcher())     // before each test (MainDispatcherRule does this)
Dispatchers.resetMain()                           // after each test
advanceUntilIdle()                                // inside runTest: run all pending coroutines
```

Read more: [Testing Kotlin coroutines on Android](https://developer.android.com/kotlin/coroutines/test), [Setting the Main dispatcher](https://developer.android.com/kotlin/coroutines/test#setting-main-dispatcher)
