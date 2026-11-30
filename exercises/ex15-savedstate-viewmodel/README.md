# ex15 · `SavedStateHandle`: a form that survives process death

**Difficulty:** hard · **Time:** 45 min · **Category:** Android · ViewModel and process death · **Type:** implement

## Goal
Write the ViewModel of a visit form that comes back filled in after the system kills the app.

Android can kill an app in the background to free memory. When the user comes back, the screen is rebuilt, but the ViewModel is new and empty, so a half-filled form is lost. `SavedStateHandle` is a small key-value store that Android saves and restores for you.

You write the ViewModel of a "Book a visit" form whose fields survive this, while things that should not survive (a running request, its result) are not saved.

Example: the user types symptoms, the app is killed in the background, the user returns: the symptoms are still there and `isSubmitting` is `false`.

- **File:** `VisitForm.kt`
- **Run:** `./gradlew :ex15-savedstate-viewmodel:testDebugUnitTest`

## Task
1. `doctorId` comes from the navigation arguments (`savedStateHandle["doctorId"]`); missing → `IllegalStateException`.
2. Fields `symptoms`, `sinceDays: Int?`, `urgent` live in `SavedStateHandle` (`getStateFlow` + write). Use the field names as keys: `"symptoms"`, `"sinceDays"`, `"urgent"`.
3. `state`: the fields + validation (`symptoms` ≥ 10 characters after `trim`, `sinceDays` in 0..365) + `isSubmitting`. An error shows only for a field that is filled in, so an empty form shows no errors. `canSubmit` needs both fields valid (`sinceDays` set) and no submit running.
4. `isSubmitting` and the submit result are **not** in the handle.
5. `submit()`: only when the form is valid and nothing is running, with `symptoms` after `trim`; on success clear the fields in the handle and send `Submitted(visitId)`; on error send `Error(message)`.

**Extra (optional):** explain in a comment why you don't keep the list of symptom suggestions from the API in the handle (~1 MB limit, `TransactionTooLargeException`).

## Background
- A rotation keeps the ViewModel. Process death kills it; only `SavedStateHandle` (and `rememberSaveable`) come back, restored from a `Bundle`.
- `handle.getStateFlow(key, initial)` gives a `StateFlow`, `handle[key] = value` writes. The handle is the single source of truth for the fields.
- Keep only small, serializable values there. A running request cannot be resumed after process death, so don't save it.
- Navigation puts route arguments into the same `SavedStateHandle`. A "process death" test = a new ViewModel with the same handle.

## Reference
Syntax you will likely need. The examples use other data than the task, so they show the API, not the solution.

```kotlin
class SearchViewModel(private val handle: SavedStateHandle) : ViewModel() {
    // Throws IllegalStateException when the argument is missing
    private val userId: String = checkNotNull(handle["userId"]) { "userId is missing" }

    val query: StateFlow<String> = handle.getStateFlow("query", "")
    fun onQueryChange(value: String) {
        handle["query"] = value
    }

    private val isLoading = MutableStateFlow(false)   // not in the handle

    val state: StateFlow<SearchState> = combine(query, isLoading) { q, loading ->
        SearchState(q, loading)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SearchState())
}

// "Process death" in a test: a new ViewModel with the same handle
val handle = SavedStateHandle(mapOf("userId" to "u1"))
```

- [Android: Saved State module for ViewModel](https://developer.android.com/topic/libraries/architecture/viewmodel/viewmodel-savedstate)
- [Android: ViewModel overview](https://developer.android.com/topic/libraries/architecture/viewmodel)
