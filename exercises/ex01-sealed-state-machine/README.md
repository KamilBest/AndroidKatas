# ex01 · Claim state machine

**Difficulty:** easy · **Time:** 30 min · **Category:** Kotlin · state machine (reducer) · **Type:** implement

## Goal
Write the state machine of a refund claim as one pure function: it takes the current state and an event, and returns what happens next. An event that is not allowed in the current state must never change the state.

A refund claim goes through fixed steps: the patient writes it, sends it, a reviewer checks it, and in the end it is paid or rejected. A state machine describes this as a list of states plus rules that say which event moves the claim from one state to another. Events can come at the wrong time (a double click, a late message from the server), so for every pair of state and event the machine decides: move to a new state, or ignore the event and say why.

Example: in `Submitted`, the event `AssignReviewer("Anna")` moves the claim to `UnderReview("Anna")`. In `Submitted`, the event `Pay` gives `Ignored("Waiting for a reviewer")` and the claim stays `Submitted`.

- **Code:** `src/main/kotlin/katas/ex01/ClaimMachine.kt`. The states (`ClaimState`), events (`ClaimEvent`) and results (`Transition`) are already declared there.
- **Tests:** `src/test/kotlin/katas/ex01/ClaimMachineTest.kt`
- **Run:** `./gradlew :ex01-sealed-state-machine:test`

## Task
The allowed moves:

```
Draft ─Submit→ Submitted ─AssignReviewer→ UnderReview ─Approve→ Approved ─Pay→ Paid
                                           │  ▲    └─Reject→ Rejected
                                RequestInfo│  │ProvideInfo
                                           ▼  │
                                         NeedsInfo
```

1. **Implement `ClaimMachine.reduce(state, event)`.**
   - For every allowed move from the diagram, return `Transition.Moved(newState)`. The table in *Background* lists each state, its allowed events and the new state.
   - For every other pair of state and event, return `Transition.Ignored(reason)` with a short reason. The tests only check that it is `Ignored`, so the exact text is up to you (the table has examples).
   - `RequestInfo(question)` moves `UnderReview(reviewer)` to `NeedsInfo(reviewer, question)`, so the reviewer is kept. `ProvideInfo` moves `NeedsInfo` back to `UnderReview` with the same reviewer.
   - `Approve(amount)` with an amount of 0 or less is `Ignored`. `Reject(reason)` with an empty or blank reason (only spaces) is `Ignored`.
   - `Rejected` and `Paid` are final states: they ignore every event.
   - The `when` over the states must have **no `else` branch**. List every state, so the compiler can tell you when a new state is missing (see *Exhaustive `when`* below).
2. **Implement `ClaimState.isTerminal`.** It is `true` for `Rejected` and `Paid`, and `false` for every other state.
3. **Implement `ClaimMachine.replay(events)`.** Start from `Draft`, apply the events one by one with `reduce`, and return the state after the last one. An ignored event leaves the state as it was. With no events the result is `Draft`.

**Extra (optional):** add an `Appealed` state (an appeal after `Rejected`) only in your local code, look at every place where the compiler now reports an error, then undo the change.

## Background

### States and transitions
| State | Meaning | Allowed events | Example `Ignored` reason |
|---|---|---|---|
| `Draft` | the patient is still writing the claim | `Submit` moves it to `Submitted` | "A draft can only be submitted" |
| `Submitted` | sent, waiting for a reviewer | `AssignReviewer(name)` moves it to `UnderReview(name)` | "Waiting for a reviewer" |
| `UnderReview(reviewer)` | a reviewer checks the claim | `RequestInfo` moves it to `NeedsInfo`, `Approve` to `Approved`, `Reject` to `Rejected` | "Amount must be greater than 0", "Rejection needs a reason", "Only Approve, Reject or RequestInfo here" |
| `NeedsInfo(reviewer, question)` | the reviewer asked the patient a question | `ProvideInfo` moves it back to `UnderReview(same reviewer)` | "Waiting for an answer" |
| `Approved(amount)` | the refund is accepted | `Pay` moves it to `Paid` | "An approved claim can only be paid" |
| `Rejected(reason)` | final | none | "The claim is closed" |
| `Paid` | final | none | "The claim is closed" |

### Sealed classes and interfaces
A `sealed interface` (or `sealed class`) is a type with a closed list of subtypes: all of them must be declared in the same module and package, and nobody else can add more. The compiler knows the full list, so it can check that you handled every case. This is a good fit for states and events: a claim is always in exactly one of seven known states.

Inside a sealed hierarchy you usually use:
- `data object` for a case without data (`Draft`, `Paid`). There is only one instance, and it prints its name in `toString()`.
- `data class` for a case with data (`UnderReview(reviewer)`). Two instances with equal data are equal, which is what the tests compare.

Read more: [Sealed classes and interfaces](https://kotlinlang.org/docs/sealed-classes.html), [Data classes](https://kotlinlang.org/docs/data-classes.html), [Data objects](https://kotlinlang.org/docs/object-declarations.html#data-objects)

### Exhaustive `when`
When `when` is used as an expression (its result is returned or assigned), it must cover every possible value. For a sealed type you can do that by listing every subtype, without `else`. Use `is` for subtypes that are classes (it also smart casts, so you can read their properties) and plain equality for objects. If someone later adds a new subtype, every such `when` stops compiling until the new case is handled. With an `else` branch the new state would silently fall into `else`, and that is how bugs in state machines start.

```kotlin
sealed interface Light {
    data object Off : Light
    data class On(val brightness: Int) : Light
}

fun describe(light: Light): String = when (light) {
    Light.Off -> "off"
    is Light.On -> "on at ${light.brightness}%"   // smart cast: light is Light.On here
}
```

You can also match on a pair of values, for example `when (state) { is A -> when (event) { ... } }`, nesting a second `when` for the event.

Read more: [Conditions and loops: `when`](https://kotlinlang.org/docs/control-flow.html#when-expressions-and-statements), [Smart casts](https://kotlinlang.org/docs/typecasts.html#smart-casts)

### The reducer pattern and `fold`
A reducer is a pure function `(state, event) -> new state`. "Pure" means it reads nothing but its arguments and changes nothing outside: no I/O, no coroutines, no fields that remember something between calls. The same input always gives the same output, so you can test it with plain values and no setup. The same idea is the core of MVI (see ex11) and of Redux.

`replay` rebuilds the current state from the list of everything that happened. This is called event sourcing. In Kotlin, "start from a value and apply a function to each element in turn" is `fold`:

```kotlin
listOf(1, 2, 3).fold(0) { sum, n -> sum + n }   // ((0 + 1) + 2) + 3 = 6
```

Read more: [Fold and reduce](https://kotlinlang.org/docs/collection-aggregate.html#fold-and-reduce)
