# ex09 · Write Flow tests (Turbine) and kill the mutants

**Difficulty:** medium · **Time:** 45 min · **Category:** Testing · Flow tests and mutation testing · **Type:** write tests

## Goal
Write tests for a heart rate monitor that are precise enough to catch 11 hidden bugs (mutants).

This time the code is ready and you write the tests. `VitalsMonitor` reads heart rate values (bpm) as a `Flow` and emits alerts (`HIGH`, `LOW`) and a moving average. Your tests should describe its rules so precisely that any small change in the code makes at least one test fail.

To check that, the build has 11 copies of the code, each with one small bug (a *mutant*), for example `>` changed to `>=`. The `mutationTest` task runs your tests against each copy. A copy where all your tests still pass has "survived": your tests didn't notice that bug.

Example rule: the readings `121, 121, 121` produce one `HIGH` alert.

- **Code to test (ready, don't change it):** `src/main/kotlin/katas/ex09/VitalsMonitor.kt`
- **Your tests:** `src/test/kotlin/katas/ex09/VitalsMonitorTest.kt`. Two example tests are already there.
- **Run:** `./gradlew :ex09-flow-testing-mutants:test` to run your tests, then `./gradlew :ex09-flow-testing-mutants:mutationTest` to see how many mutants your tests catch. The goal is 11/11.

## Task
Write tests in `VitalsMonitorTest.kt` for the rules below, until `mutationTest` reports `Killed mutants: 11/11`.

1. **Always create the monitor with `vitalsMonitor()`** (the test class already does this in the `monitor` field). `mutationTest` uses this function to swap in the buggy copies, so a test that creates `DefaultVitalsMonitor()` directly doesn't check anything.
2. **Cover these rules of `alerts(readings)`:**
   - **HIGH:** after 3 *consecutive* readings above 120, emit `HIGH`. The next `HIGH` can come only after a reading of 120 or less has ended the streak.
   - **LOW:** after a reading below 40, emit `LOW`. The next `LOW` can come only after a reading of 40 or more.
   - Readings outside the range 20..250 are **ignored**: they don't break a HIGH streak and don't trigger anything.
3. **Cover this rule of `averages(readings)`:** after each valid reading, emit the average of the last 5 valid readings, rounded to the nearest whole number with `Math.round`. Ignored readings (outside 20..250) are not part of the average and don't emit anything.
4. **Run `mutationTest`.** When a mutant survives, the task prints its short description. Add a test that fails for that bug, and run it again.

Don't look into `src/mutants`: reading the bugs first defeats the exercise.

**Extra (optional):** get to 11/11 with at most 10 tests, each with a name that describes one rule.

## Background

### Mutation testing
Code coverage tells you which lines ran during the tests, not whether the tests would notice if those lines were wrong. Mutation testing checks exactly that: it makes a small change in the code (a *mutant*: `>` to `>=`, 3 to 2, a removed line), runs your tests, and expects at least one to fail. If all tests still pass, the mutant "survived" and your tests have a gap. Tools like [PIT](https://pitest.org/) generate mutants automatically; in this kata they are written by hand.

Read more: [Mutation testing (Wikipedia)](https://en.wikipedia.org/wiki/Mutation_testing)

### Boundary values
Most bugs that mutants simulate sit at the edges of a rule: `>` instead of `>=`, a window of 4 instead of 5, a counter that doesn't reset. A test with values far from the edge (like 150 for "above 120") passes for both versions. Test exactly on the threshold and right next to it: for "above 120", check both 120 and 121. Do the same for every number in the rules.

Rules of the form "the next X only after Y" need a test with two streaks: one that shows the second alert doesn't come too early, and one that shows it does come after Y.

Read more: [Boundary-value analysis (Wikipedia)](https://en.wikipedia.org/wiki/Boundary-value_analysis)

### Testing a flow
For a flow that ends by itself (like `flowOf(...)`), the simplest test collects everything into a list with `toList()` and compares it with the expected list. Comparing the whole list checks both what was emitted and that nothing else was.

```kotlin
@Test
fun `doubles every value`() = runTest {
    val result = flowOf(1, 2, 3).map { it * 2 }.toList()
    assertEquals(listOf(2, 4, 6), result)
}
```

[Turbine](https://github.com/cashapp/turbine) lets you check a flow step by step: `test { }` collects it, `awaitItem()` returns the next value, `awaitComplete()` checks that the flow ended, and the test fails if an event is left that you didn't check. It is most useful for flows with timing or flows that never end.

```kotlin
@Test
fun `emits two values and completes`() = runTest {
    flowOf(1, 2).test {
        assertEquals(1, awaitItem())
        assertEquals(2, awaitItem())
        awaitComplete()
    }
}
```

Read more: [Testing Kotlin flows on Android](https://developer.android.com/kotlin/flow/test), [kotlin.test API](https://kotlinlang.org/api/core/kotlin-test/)

### Good test names
A test name should state the rule it checks, so a failing test explains itself: `` `HIGH needs three readings above 120 in a row` `` says more than `` `test high 2` ``. Kotlin allows spaces in function names inside backticks, which is common in tests.
