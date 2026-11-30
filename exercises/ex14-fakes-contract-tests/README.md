# ex14 · Fakes and contract tests

**Difficulty:** medium · **Time:** 35 min · **Category:** Testing · fakes and contract tests · **Type:** implement + write tests

## Goal
Write a fake repository and run one shared set of tests (a contract) on every implementation. The contract finds a bug in the "production" implementation.

Tests often use a *fake*: a simple in-memory version of a real dependency, for example a repository built on a map instead of a database. Fakes are fast, but they can lie: if the fake behaves differently from the real implementation, the tests pass and production breaks.

A *contract test* solves this: one set of tests that every implementation must pass. You write the fake `InMemoryPatientRepository`, run the ready contract on it and on `TablePatientRepository` (which pretends to be an SQL table), find and fix the bug the contract shows in the second one, and write a small use case that registers a patient.

- **Code:** `src/main/kotlin/katas/ex14/`: `InMemoryPatientRepository.kt`, `TablePatientRepository.kt`, `RegisterPatientUseCase.kt`. `Patients.kt` has the model and the `PatientRepository` interface with its rules.
- **Tests:** `src/test/kotlin/katas/ex14/`: `PatientRepositoryContract.kt` (the contract, ready), `RegisterPatientUseCaseTest.kt` (ready), and two small test classes you create.
- **Run:** `./gradlew :ex14-fakes-contract-tests:test`

## Task
1. **Implement `InMemoryPatientRepository`.** Keep the data in a `MutableStateFlow<Map<String, Patient>>` (patient id to patient). The rules are in the comments of `PatientRepository`:
   - `save(patient)` adds the patient, or replaces the one with the same `id`.
   - `findById(id)` and `findByPesel(pesel)` return the patient, or `null` when there is none.
   - `delete(id)` removes the patient. Deleting an id that doesn't exist does nothing.
   - `observeAll()` emits the list of all patients sorted by `name`: the current list right away, and a new list after every change (save, update, delete).
2. **Create `InMemoryPatientRepositoryTest`** in `src/test/kotlin/katas/ex14/`. It extends `PatientRepositoryContract` and only overrides `createRepository()` to return a new `InMemoryPatientRepository()`. It is about 3 lines, and it runs all the contract tests on your fake.
3. **Do the same for `TablePatientRepository`** (`TablePatientRepositoryTest`). One contract test fails for it. Read which one, find the bug in `TablePatientRepository`, and fix it. Don't change the contract.
4. **Implement `RegisterPatientUseCase(pesel, name)`**, checking in this order:
   - the name is empty or only spaces: return `InvalidName`, without calling the repository at all,
   - a patient with this PESEL already exists (`findByPesel`): return `PeselTaken`,
   - otherwise save `Patient(id = newId(), pesel, name.trim())` and return `Registered(patient)`.

**Extra (optional):** add one test of your own to the contract that passes on both implementations after the fix.

## Background

### Test doubles
A *test double* is anything that stands in for a real dependency in a test. The common kinds:
- **fake**: a working but simplified implementation, like a repository on a map instead of a database,
- **stub**: returns fixed answers and does nothing else,
- **spy**: records how it was called, so the test can check it,
- **mock**: an object made by a library (MockK, Mockito), set up with expected calls and checked with `verify`.

Fakes make tests check behaviour ("after saving, the patient can be found") instead of calls ("`insert` was called once"). Such tests break less when the implementation changes, and one fake can be reused by many tests.

Read more: [Test doubles in Android](https://developer.android.com/training/testing/fundamentals/test-doubles)

### Contract tests
How do you know a fake behaves like the real thing? Write the expected behaviour once, as an `abstract` test class with an abstract function that creates the implementation. Each implementation gets a tiny subclass that only provides `createRepository()`. JUnit runs all inherited tests for each subclass, so both implementations are checked against the same rules.

```kotlin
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

Read more: [Abstract classes](https://kotlinlang.org/docs/classes.html#abstract-classes)

### An in-memory store with `MutableStateFlow`
A `MutableStateFlow` holding an immutable `Map` is a simple observable store: every change replaces the whole map with a new one, and everyone who collects the flow gets the new value. `update { }` makes each change atomic. Mapping the flow (`map { ... }`) turns the map into the list the interface needs.

```kotlin
val items = MutableStateFlow<Map<String, Note>>(emptyMap())

items.update { it + (note.id to note) }       // insert or replace by key
items.update { it - id }                      // remove; a missing key changes nothing
val sorted: Flow<List<Note>> = items.map { map -> map.values.sortedBy { it.title } }
```

Read more: [StateFlow and SharedFlow](https://developer.android.com/kotlin/flow/stateflow-and-sharedflow), [Asynchronous Flow](https://kotlinlang.org/docs/coroutines-flow.html)

### How the "table" notifies observers
`TablePatientRepository` imitates how Room works: data sits in a table, and a separate *invalidation tracker* (here the `version` counter) tells observers that something changed, so they read the table again.
