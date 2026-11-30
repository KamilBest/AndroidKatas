# ex25 · Compose: a stateless screen and state hoisting

**Difficulty:** medium · **Time:** 45 min · **Category:** Compose · state and UI · **Type:** implement

## Goal
Write the "Today's doses" screen as a stateless composable that passes ready UI tests. The tests run on the JVM with Robolectric, with no emulator.

A screen with today's medicine doses. The user can tick a dose as taken and hide the doses that are already taken. The composable gets the whole state as a parameter and reports user actions through lambdas; it keeps no state of its own. This is called *state hoisting*.

The ready UI tests find elements by text and by test tag, click them and check the result.

Example: 3 doses, 1 taken: the header says `"Today: 1/3 taken"`.

- **Code:** `src/main/kotlin/katas/ex25/DoseScreen.kt`. The state (`DoseItem`, `DoseListUiState` with `takenCount` and `visible`) is ready in `DoseUiState.kt`.
- **Tests:** `src/test/kotlin/katas/ex25/DoseScreenTest.kt`
- **Run:** `./gradlew :ex25-compose-state-ui:testDebugUnitTest` (an Android module, so the task is `testDebugUnitTest`)

## Task
Implement `DoseListScreen(state, onToggle, onOnlyPendingChange, modifier)`. It doesn't use `remember` for its own state: everything it shows comes from `state`, and every user action calls one of the lambdas. Pass `modifier` to the outermost element.

1. **Header**: the text `"Today: X/Y taken"`, where X is `state.takenCount` and Y is the number of all doses (not only the visible ones).
2. **Filter row**: a row with the text `"Show only not taken"` and a `Switch` that shows `state.onlyPending`. The whole row is one toggleable element (clicking anywhere on it calls `onOnlyPendingChange(!state.onlyPending)`), with `testTag("only-pending")`.
3. **List of doses**: a `LazyColumn` of `state.visible`, using the dose `id` as the item key. Each row shows the text `"<name> <doseMg> mg · <time as HH:mm>"`, for example `"Ibuprom 200 mg · 08:00"`, and a checkbox or switch that shows `taken`. The whole row is one toggleable element: clicking it calls `onToggle(id)`. Give each row `testTag("dose-<id>")`, for example `dose-d1`.
4. **Empty state**: when `state.visible` is empty, show the text `"No doses to show"` instead of the rows.
5. **Previews**: add two `@Preview` functions, one with an empty state and one with a few doses.

**Extra (optional):** add a stateful `ExpandableNote(text)` with "Show more/less" that keeps its expanded state across a rotation (`rememberSaveable`), and test it with `StateRestorationTester`.

## Background

### Composables and state
A composable is a function that describes the UI for the given data. When the data changes, Compose calls it again (*recomposition*) and updates only what changed. A composable can keep its own state with `remember { mutableStateOf(...) }`, but a screen that keeps state inside is hard to preview, test and reuse.

Read more: [Thinking in Compose](https://developer.android.com/develop/ui/compose/mental-model), [State and Jetpack Compose](https://developer.android.com/develop/ui/compose/state)

### State hoisting
*State hoisting* means moving state up to the caller: the composable gets the current value as a parameter and reports changes through a lambda (`value` + `onValueChange`). The state lives in one place (usually a ViewModel), and the composable is stateless. A stateless composable is easy to preview with any data, easy to test (give it a state, check what it shows, check which lambda was called), and can't get out of sync with the real data. The usual signature puts the state first, then the callbacks, then `modifier: Modifier = Modifier` as the first optional parameter, passed to the root element.

```kotlin
@Composable
fun TodoList(
    state: TodoState,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) { /* ... */ }
```

Read more: [State hoisting](https://developer.android.com/develop/ui/compose/state-hoisting), [Compose API guidelines: Modifier parameter](https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/docs/compose-component-api-guidelines.md#parameter)

### Lists: `LazyColumn` and keys
`LazyColumn` composes only the rows that are on screen. Items are added with `item { }` (one element) and `items(list, key = { ... }) { }` (many). The `key` tells Compose which row is which; without it, rows are matched by position, so after a filter or a reorder Compose may reuse the wrong row's state and animate the wrong row.

```kotlin
LazyColumn(modifier) {
    item { Text("Header") }
    items(state.items, key = { it.id }) { todo ->
        TodoRow(todo, onToggle)
    }
}
```

Read more: [Lists and grids](https://developer.android.com/develop/ui/compose/lists), [Item keys](https://developer.android.com/develop/ui/compose/lists#item-keys)

### Toggleable rows and semantics
Compose builds a *semantics tree* next to the UI: a description of the screen for accessibility services (TalkBack) and for tests. A row with a text and a checkbox, where only the checkbox is clickable, gives a small touch target and two separate elements. Better: make the whole row `toggleable(value, onValueChange)`, and give the checkbox or switch inside `onCheckedChange = null`, so it only shows the value. The row then becomes one element that TalkBack reads as "Ibuprom 200 mg, checked" and that a test can check with `assertIsOn()` and click with `performClick()`. `Modifier.testTag("...")` gives the element an id for tests.

```kotlin
Row(
    Modifier
        .fillMaxWidth()
        .toggleable(value = todo.done, onValueChange = { onToggle(todo.id) })
        .testTag("todo-${todo.id}"),
) {
    Text("${todo.title} · ${todo.time}")
    Checkbox(checked = todo.done, onCheckedChange = null)   // the row handles clicks
}
```

Read more: [Semantics in Compose](https://developer.android.com/develop/ui/compose/accessibility/semantics), [API: Modifier.toggleable (selection package)](https://developer.android.com/reference/kotlin/androidx/compose/foundation/selection/package-summary)

### Formatting the time
`LocalTime` prints as `08:00` with `toString()` only when the seconds are zero; a formatter is explicit:

```kotlin
LocalTime.of(8, 0).format(DateTimeFormatter.ofPattern("HH:mm"))   // "08:00"
```

### Previews
A function annotated with `@Preview` and `@Composable` (usually `private`) is drawn in Android Studio's design view. With a stateless screen you can preview any state, for example empty, full, or with an error.

```kotlin
@Preview
@Composable
private fun TodoListPreview() {
    TodoList(TodoState(items = emptyList()), onToggle = {})
}
```

Read more: [Preview your UI with composable previews](https://developer.android.com/develop/ui/compose/tooling/previews)
