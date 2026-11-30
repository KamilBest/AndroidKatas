# ex15 · `SavedStateHandle`: a form that survives process death

**Difficulty:** hard · **Time:** 45 min · **Category:** Android · ViewModel and process death · **Type:** implement

## Goal
Write the ViewModel of a visit form that comes back filled in after the system kills the app in the background.

Android can kill an app in the background to free memory. When the user comes back, the screen is rebuilt, but the ViewModel is new and empty, so a half-filled form is lost. `SavedStateHandle` is a small key-value store that Android saves and restores for you.

You write the ViewModel of a "Book a visit" form whose fields survive this, while things that should not survive (a running request, its result) are not saved.

Example: the user types symptoms, the app is killed in the background, the user returns: the symptoms are still there and `isSubmitting` is `false`.

- **Code:** `src/main/kotlin/katas/ex15/VisitForm.kt`. The request, the API interface, `VisitFormState` and `VisitEvent` are given; you implement `VisitFormViewModel`.
- **Tests:** `src/test/kotlin/katas/ex15/VisitFormViewModelTest.kt`, with `FakeVisitApi` at the top.
- **Run:** `./gradlew :ex15-savedstate-viewmodel:testDebugUnitTest` (an Android module, so the task is `testDebugUnitTest`)

## Task
1. **`doctorId`**: read it from the handle under the key `"doctorId"` (navigation puts route arguments there). If it is missing, the constructor throws `IllegalStateException`.
2. **Form fields in the handle.** `symptoms: String` (default `""`), `sinceDays: Int?` (default `null`) and `urgent: Boolean` (default `false`) are stored in the `SavedStateHandle` under the keys `"symptoms"`, `"sinceDays"` and `"urgent"`. `onSymptomsChange`, `onSinceDaysChange` and `onUrgentChange` write the new value into the handle. The state reads the fields from the handle, so a new ViewModel with the same handle sees the same values.
3. **`state`** combines the fields with validation and `isSubmitting`:
   - `symptoms` is valid when it has at least 10 characters after `trim()`. `symptomsError` is `true` only when the field is not empty and not valid.
   - `sinceDays` is valid when it is set and between 0 and 365 (both included). `sinceDaysError` is `true` only when it is set and outside that range.
   - So an empty form shows no errors.
   - `canSubmit` is `true` when both fields are valid and no submit is running.
4. **`isSubmitting` is not stored in the handle.** Keep it in a normal `MutableStateFlow` in the ViewModel. After process death a request can't continue, so a new ViewModel always starts with `isSubmitting = false`.
5. **`submit()`**:
   - Do nothing when `canSubmit` is `false` (invalid form, or a submit already running; a double tap must send one request).
   - Otherwise set `isSubmitting = true` and call `api.requestVisit(VisitRequest(doctorId, symptoms.trim(), sinceDays, urgent))`.
   - On success, clear the three fields in the handle (back to `""`, `null`, `false`) and send the event `Submitted(visitId)`.
   - On error, keep the fields and send `Error(message)` with the exception's message.
   - In both cases set `isSubmitting` back to `false`.
   - `events` delivers each event once, also when it was sent while nobody collected (as in ex10).

**Extra (optional):** explain in a comment why you wouldn't keep the list of symptom suggestions from the API in the handle (hint: `TransactionTooLargeException`).

## Background

### Rotation versus process death
- **Configuration change** (rotation, dark mode, language): the Activity is recreated, but the `ViewModel` is kept. Everything in it survives.
- **Process death**: the app is in the background and the system kills its process to free memory. When the user returns, Android creates a new process, a new Activity and a new `ViewModel`. Only state saved into a `Bundle` comes back: `SavedStateHandle`, `rememberSaveable` and `onSaveInstanceState`.

You can try it on a device: open the app, go to the home screen, run `adb shell am kill <package>`, and open the app again from recent apps.

Read more: [Save UI states](https://developer.android.com/topic/libraries/architecture/saving-states), [Saved State module for ViewModel](https://developer.android.com/topic/libraries/architecture/viewmodel/viewmodel-savedstate)

### `SavedStateHandle`
The `ViewModel` gets a `SavedStateHandle` in its constructor. It is a map that Android saves when the app goes to the background and gives back to the new ViewModel after process death. Navigation also puts the screen's route arguments into it.

```kotlin
class SearchViewModel(private val handle: SavedStateHandle) : ViewModel() {
    // A required argument: throws IllegalStateException when it is missing
    private val userId: String = checkNotNull(handle["userId"]) { "userId is missing" }

    val query: StateFlow<String> = handle.getStateFlow("query", "")   // reads the key, with a default
    fun onQueryChange(value: String) {
        handle["query"] = value                                       // writes; query emits the new value
    }
}
```

- `handle.getStateFlow(key, initialValue)` returns a `StateFlow` that always shows the current value under that key.
- `handle[key] = value` writes a value. Write to the handle, not to a separate copy, so the handle is the single source of truth for the field.

Read more: [API: SavedStateHandle](https://developer.android.com/reference/androidx/lifecycle/SavedStateHandle)

### What to save, and what not
The saved state goes through a `Bundle` and must be small (the whole transaction is limited to about 1 MB, and going over it throws `TransactionTooLargeException`). Save only what the user typed or chose and what you can't load again: short strings, numbers, ids. Don't save:
- data you can load again (lists from the API or the database),
- things that make no sense in a new process, such as "a request is running" or its result.

### Combining several flows into one state
`combine(flowA, flowB, ...) { a, b, ... -> }` emits a new value whenever any of the flows changes, computed from the latest value of each. `stateIn(viewModelScope, SharingStarted.Eagerly, initialValue)` turns the result into a `StateFlow` that is always up to date.

```kotlin
private val isLoading = MutableStateFlow(false)   // not in the handle

val state: StateFlow<SearchState> = combine(query, isLoading) { q, loading ->
    SearchState(q, loading)
}.stateIn(viewModelScope, SharingStarted.Eagerly, SearchState())
```

Read more: [API: combine](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/combine.html)

### Testing process death
In a unit test you create the handle yourself, with the navigation arguments: `SavedStateHandle(mapOf("doctorId" to "dr-7"))`. "Process death" is a new ViewModel created with the same handle object: the new ViewModel must read everything it needs from it.
