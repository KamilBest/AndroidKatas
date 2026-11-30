# ex28 · Compose: fix the performance

**Difficulty:** hard · **Time:** 40 min · **Category:** Compose · performance · **Type:** refactor

## Goal
Make three working composables recompose less, without changing what they show.

*Recomposition* means Compose calls a composable function again to update the UI. One call is cheap, but a composable that recomposes on every scrolled pixel or every animation frame makes a screen slow and drains the battery.

The three composables in `Performance.kt` work and look right, but each one recomposes (or recomputes) far more often than it needs to. The tests count this with "sensors", `counter.hit(...)` calls placed in the code, and they fail until you remove the cause.

- **Code:** `src/main/kotlin/katas/ex28/Performance.kt`
- **Tests:** `src/test/kotlin/katas/ex28/PerformanceTest.kt`
- **Run:** `./gradlew :ex28-compose-performance:testDebugUnitTest` (an Android module; the tests run on the JVM with Robolectric)

## Task
Work in `Performance.kt`. Keep the function signatures and every `counter.hit(...)` line: the tests read those counters. `RecompositionCounter` and `Dose` are given; don't change them.

1. **`DoseList`: don't recompose on every scroll step.**
   - Now: the function reads `listState.firstVisibleItemIndex` directly in its body. That index changes on every item scrolled past, so the whole `DoseList` recomposes each time. The test scrolls 10 items and counts 10 or more recompositions.
   - Goal: `DoseList` recomposes at most once more after the first draw, when "Back to top" appears. The test allows at most 2 in total.
   - Wrap the check `firstVisibleItemIndex > 0` in `derivedStateOf`, inside `remember`, so that a change reaches `DoseList` only when the `Boolean` result changes.

2. **`SortedDoses`: don't sort again when only the highlight changes.**
   - Now: `doses.sortedBy { it.time }` runs on every recomposition, also when only `highlighted` changes and the list is the same.
   - Goal: the sort runs once for a given list. The test flips the highlight 3 times and expects exactly 1 sort.
   - Remember the sorted list with `remember(doses) { ... }`. Keep the `.also { counter.hit("sort") }` inside the remembered block, so the counter counts real sorts.

3. **`SlidingBanner`: move the banner without recomposing it.**
   - Now: `Modifier.offset(x = offsetX())` calls `offsetX()` during composition. The offset changes on every animation frame, so the banner recomposes on every frame.
   - Goal: no recomposition after the first one (the test expects exactly 1), and the banner still moves: after the last change it must be 40 dp from the left.
   - Use the lambda version of the modifier, `Modifier.offset { IntOffset(...) }`, and call `offsetX()` inside the lambda. Convert `Dp` to pixels with `roundToPx()`, which is available inside that lambda.

**Extra (optional):** in Android Studio, open *Layout Inspector*, turn on *Show recomposition counts*, and look at any screen of your own app. Describe one thing you would fix.

## Background

### The three phases of a frame
Compose draws each frame in three phases:
1. **Composition**: runs composable functions and decides *what* to show.
2. **Layout**: measures elements and decides *where* each one goes.
3. **Drawing**: paints the pixels.

Compose remembers in which phase each piece of state was read. When that state changes, Compose runs that phase again, and the phases after it. State read in a composable body causes a recomposition. State read only inside a layout lambda causes only a new layout, and state read only in a draw lambda causes only a new drawing. The later the read, the less work a change costs.

Read more: [Jetpack Compose phases](https://developer.android.com/develop/ui/compose/phases)

### `derivedStateOf`: pass on only real changes
Sometimes a value changes often, but you only care about a condition based on it. The scroll position changes on every pixel, but "is the list scrolled at all?" changes only twice. `derivedStateOf { ... }` creates a state that runs its block whenever the states read inside change, and notifies readers **only when the result is different**. It must be wrapped in `remember`, otherwise a new derived state is created on every recomposition.

```kotlin
val gridState = rememberLazyGridState()
val showFab by remember {
    derivedStateOf { gridState.firstVisibleItemIndex == 0 }
}
// Code that reads showFab recomposes when the Boolean flips, not on every scroll step.
```

Use it when the input changes more often than the result. When both change together, for example `"$firstName $lastName"`, `derivedStateOf` gives nothing and only adds cost.

Read more: [derivedStateOf](https://developer.android.com/develop/ui/compose/side-effects#derivedstateof)

### `remember(key)`: cache a computation
Code in a composable body runs on every recomposition. An expensive calculation there (sorting, filtering, parsing) is repeated even when its input is the same. `remember(key) { calculation }` stores the result and calculates it again only when `key` changes (compared with `equals`).

```kotlin
@Composable
fun Contacts(contacts: List<Contact>, selectedId: String?) {
    val byName = remember(contacts) { contacts.sortedBy { it.name } }   // sorted again only for a new list
    // selectedId can change many times without sorting again
}
```

Read more: [Follow best practices: use remember to minimize expensive calculations](https://developer.android.com/develop/ui/compose/performance/bestpractices#use-remember)

### Defer state reads with lambda modifiers
Many modifiers come in two versions. `Modifier.offset(x = 10.dp)` takes a value, so the value must be known during composition, and any state used to compute it is read in composition. `Modifier.offset { IntOffset(x, y) }` takes a lambda that Compose calls in the layout phase. State read inside that lambda causes only a new layout, with no recomposition. In the same way, `Modifier.graphicsLayer { ... }` and `Modifier.drawBehind { ... }` read state only in the drawing phase.

The lambda of `offset` works in pixels, not dp. Inside it you are in a `Density` scope, so you can call `someDp.roundToPx()`.

```kotlin
val shiftY by animateDpAsState(targetValue = target, label = "shift")

Box(Modifier.offset(y = shiftY))                              // read in composition: recomposes every frame
Box(Modifier.offset { IntOffset(0, shiftY.roundToPx()) })    // read in layout: no recomposition
```

Read more: [Follow best practices: defer reads as long as possible](https://developer.android.com/develop/ui/compose/performance/bestpractices#defer-reads), [Compose performance](https://developer.android.com/develop/ui/compose/performance)
