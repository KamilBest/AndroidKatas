# ex14 · Fakes and contract tests

**Difficulty:** medium · **Time:** 35 min · **Category:** Testing · fakes and contract tests · **Type:** implement + write tests

## Goal
Write a fake repository and run one shared test suite (a contract) on every implementation. The contract will find a bug in the "production" one.

Tests often use a *fake*: a simple in-memory version of a real dependency, for example a repository built on a map instead of a database. Fakes are fast, but they can lie: if the fake behaves differently from the real implementation, tests pass and production breaks.

A *contract test* solves this: one set of tests that every implementation must pass. You write the fake `InMemoryPatientRepository`, run the ready contract on it and on `TablePatientRepository` (which pretends to be an SQL table), find the bug the contract shows in the second one, and write a small use case that registers a patient.

- **Files:** `InMemoryPatientRepository.kt`, `RegisterPatientUseCase.kt`, `TablePatientRepository.kt`, new tests in `src/test`
- **Run:** `./gradlew :ex14-fakes-contract-tests:test`

## Task
1. `InMemoryPatientRepository`: a fake built on `MutableStateFlow<Map<String, Patient>>`. Save = insert or update by id, deleting a missing id does nothing, `observeAll` is sorted by `name` and emits after every change.
2. `InMemoryPatientRepositoryTest : PatientRepositoryContract()` (3 lines). The contract is ready.
3. The same for `TablePatientRepository`. The contract finds a bug in it: find it and fix it.
4. `RegisterPatientUseCase`: a blank name → `InvalidName` (checked first, without touching the repository); a PESEL that already exists → `PeselTaken`; otherwise save the patient with the trimmed name and the id from `newId()` → `Registered`.

**Extra (optional):** add one test of your own to the contract that passes on both implementations after the fix.

## Background
- Test doubles: a **fake** is a working, simplified implementation; a **stub** returns fixed answers; a **spy** records calls; a **mock** is a library object you `verify`.
- How do you know the fake behaves like the real thing? With a **contract test**: an abstract test class with `abstract fun createRepository()`, run once per implementation.
- Fakes make tests test behaviour, not calls, so they break less when the implementation changes.

## Reference
Syntax you will likely need. The examples use other data than the task, so they show the API, not the solution.

```kotlin
val items = MutableStateFlow<Map<String, Note>>(emptyMap())

items.update { it + (note.id to note) }       // insert or replace by key
items.update { it - id }                      // remove; a missing key changes nothing
val sorted: Flow<List<Note>> = items.map { map -> map.values.sortedBy { it.title } }

// Contract: one abstract test class, one subclass per implementation
abstract class NotesRepositoryContract {
    abstract fun createRepository(): NotesRepository

    @Test
    fun `saved note can be read`() = runTest {
        val repo = createRepository()
        // given / when / then
    }
}

class FakeNotesRepositoryTest : NotesRepositoryContract() {
    override fun createRepository(): NotesRepository = FakeNotesRepository()
}
```

- [Android: test doubles (fakes vs mocks)](https://developer.android.com/training/testing/fundamentals/test-doubles)
- [Kotlin: asynchronous Flow](https://kotlinlang.org/docs/coroutines-flow.html)
