# ex11 · MVI: a pure reducer

**Difficulty:** medium · **Time:** 40 min · **Category:** Architecture · MVI (reducer) · **Type:** implement

## Goal
Write the reducer of a visit booking screen (pick a doctor, then a time slot, then confirm). In MVI all the logic of a screen lives in one pure function, `reduce(state, intent)`, which you test without coroutines and without mocks.

Booking a visit takes three steps: pick a doctor, pick a time slot, confirm. The screen sends *intents* that describe what happened, for example "doctor d1 selected". The reducer takes the current state and an intent and returns the new state plus a list of *effects*: work that someone else must do outside, for example "fetch the slots of d1". The reducer itself does no I/O, so you test it with plain values.

Example: `SelectDoctor("d1")` gives step `PICK_SLOT`, doctor `d1`, `isLoading = true`, and the effect `FetchSlots("d1")`.

- **Code:** `src/main/kotlin/katas/ex11/BookingReducer.kt`. All types (`BookingState`, `Intent`, `Effect`, `Next`) are ready in `Contract.kt`.
- **Tests:** `src/test/kotlin/katas/ex11/BookingReducerTest.kt`
- **Run:** `./gradlew :ex11-mvi-reducer:test`

## Task
Implement `reduce(state, intent)`. It returns `Next(newState, effects)`; `effects` is empty unless the table says otherwise. Change only the fields the table mentions and keep the rest of the state as it was (use `copy`).

| Intent | New state | Effects |
|---|---|---|
| `LoadDoctors` | `isLoading = true`, `error = null` | `FetchDoctors` |
| `DoctorsLoaded(doctors)` | `doctors` set, `isLoading = false` | none |
| `LoadFailed(message)` | `error = message`, `isLoading = false` | none |
| `SelectDoctor(id)` | `step = PICK_SLOT`, `selectedDoctorId = id`, `slots` empty, `selectedSlot = null`, `isLoading = true` | `FetchSlots(id)` |
| `SlotsLoaded(doctorId, slots)` | `slots` set and `isLoading = false`, **only if** `doctorId` is the selected doctor; otherwise nothing changes | none |
| `SelectSlot(slot)` | `selectedSlot = slot`, **only if** `slot` is in `slots`; otherwise nothing changes | none |
| `Confirm` | **only if** a slot is selected and `isSubmitting` is `false`: `isSubmitting = true`; otherwise nothing changes | `Book(selectedDoctorId, selectedSlot)` |
| `Booked(code)` | `isSubmitting = false` | `ShowConfirmation(code)` |
| `BookingFailed(message)` | `isSubmitting = false`, `error = message` | none |
| `Back` in step `PICK_SLOT` | `step = PICK_DOCTOR`, `selectedDoctorId = null`, `slots` empty, `selectedSlot = null` | none |
| `Back` in step `PICK_DOCTOR` | nothing changes | `Close` |

Two more rules:
- "Nothing changes" means: return the same state and no effects, `Next(state)`.
- While a booking is being sent (`isSubmitting = true`), `SelectDoctor`, `SelectSlot` and `Back` change nothing.

**Extra (optional):** write `BookingStore(api, scope)` with `dispatch(intent)`: it calls the reducer, exposes the state as a `StateFlow` and runs the effects (for example `FetchDoctors` calls `api.doctors()` and then dispatches `DoctorsLoaded`).

## Background

### MVI and unidirectional data flow
MVI (Model-View-Intent) is a way of organising a screen where data goes in one direction only:
1. the UI sends an intent (a user action or a result that came back),
2. the reducer computes the new state and the effects,
3. the UI draws the new state, and a store runs the effects, which later send new intents (for example `FetchSlots` ends with `SlotsLoaded`).

Because every change goes through one function, you can tell how the screen got into any state, and the rules live in one place.

Read more: [UI layer and unidirectional data flow](https://developer.android.com/topic/architecture/ui-layer#udf)

### A pure reducer, effects as data
A pure function depends only on its arguments and changes nothing outside: no `suspend`, no coroutine scopes, no network or database calls. An effect like `FetchSlots("d1")` is just a value that says "this should happen"; the reducer doesn't do it. That is why the tests are plain `assertEquals` calls on values. It is the same idea as the claim state machine in ex01.

```kotlin
data class CounterState(val count: Int = 0, val isSaving: Boolean = false)

sealed interface CounterIntent {
    data object Increment : CounterIntent
    data object Save : CounterIntent
}

sealed interface CounterEffect {
    data class Persist(val count: Int) : CounterEffect
}

data class Next(val state: CounterState, val effects: List<CounterEffect> = emptyList())

fun reduce(state: CounterState, intent: CounterIntent): Next = when (intent) {
    CounterIntent.Increment -> Next(state.copy(count = state.count + 1))
    CounterIntent.Save ->
        if (state.isSaving) Next(state)   // not allowed: same state, no effects
        else Next(state.copy(isSaving = true), listOf(CounterEffect.Persist(state.count)))
}
```

### `copy` on data classes
A `data class` has a `copy(...)` function that returns a new object with the fields you name changed and all other fields the same. The state stays immutable: you never change a field, you create a new state.

Read more: [Data classes: copying](https://kotlinlang.org/docs/data-classes.html#copying)

### Races handled in the reducer
Answers from the network can come late or twice. Two typical cases, both handled with a simple condition in the reducer:
- **A late answer for an old request.** The user picks doctor d1, then quickly d2. The slots of d1 arrive after that. They must not be shown as the slots of d2, so `SlotsLoaded` is applied only for the doctor that is selected now.
- **A double click.** The user taps "Confirm" twice. The second `Confirm` comes while the first booking is being sent and must not book again, so `Confirm` is ignored while `isSubmitting` is `true`.
