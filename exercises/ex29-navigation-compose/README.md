# ex29 · Navigation Compose: routes, arguments and results

**Difficulty:** medium · **Time:** 40 min · **Category:** Compose · navigation · **Type:** implement

## Goal
Connect a prescription list and a details screen with Navigation Compose.

The app has two screens: a list of prescriptions and the details of one prescription. Navigation Compose moves between them. It keeps a *back stack* (the screens the user went through, newest on top), passes arguments to a screen (here the prescription id), and lets a screen send a result back to the screen before it.

The screens and their routes are ready in `Screens.kt`. You write `AppNavHost`, the one place that connects them.

Example: the user clicks "Prescription rx-2", sees "Details rx-2", clicks "Redeem", and is back on the list, which now shows `"Redeemed: rx-2"`.

- **Code:** `src/main/kotlin/katas/ex29/AppNavHost.kt` (routes and screens are in `Screens.kt`)
- **Tests:** `src/test/kotlin/katas/ex29/NavigationTest.kt`
- **Run:** `./gradlew :ex29-navigation-compose:testDebugUnitTest` (an Android module; the tests run on the JVM with Robolectric)

## Task
Work in `AppNavHost.kt`. Don't change `Screens.kt`: the routes `PrescriptionList` and `PrescriptionDetail(id)` and the screens `ListScreen` and `DetailScreen` are given. Use the `navController` passed as the parameter; the test passes its own `TestNavHostController` and checks its back stack.

1. **Create the `NavHost`.** In `AppNavHost`, call `NavHost(navController, startDestination = PrescriptionList) { ... }`. The app starts on the list, which shows "Your prescriptions".
2. **Add the list destination.** Add `composable<PrescriptionList> { ... }` that shows `ListScreen`. Its `onOpen(id)` navigates to `PrescriptionDetail(id)`. For now pass `redeemedId = null`; step 5 fills it in.
3. **Add the details destination.** Add `composable<PrescriptionDetail> { entry -> ... }`. Read the route object with `entry.toRoute<PrescriptionDetail>()` and pass its `id` to `DetailScreen`. The screen then shows `"Details rx-2"` for `rx-2`.
4. **Go back.** `DetailScreen`'s `onBack` calls `navController.popBackStack()`. After that the details screen is no longer on the back stack.
5. **Return a result.** `DetailScreen`'s `onRedeem`:
   - writes the prescription id into the `SavedStateHandle` of the previous back stack entry (the list), under the key `REDEEMED_KEY`,
   - then calls `popBackStack()`.

   On the list side, read that value from the list entry's own `savedStateHandle` as a `StateFlow` (`getStateFlow<String?>(REDEEMED_KEY, null)`), collect it as Compose state, and pass it as `redeemedId`. The list then shows `"Redeemed: rx-2"`.
6. **Don't open the details twice.** A fast double click calls `onOpen` twice. Navigate with `launchSingleTop = true`, so a second `navigate` to a route that is already on top of the back stack doesn't add a second copy.

**Extra (optional):** add a deep link `https://apteka.example/rx/{id}` to the details destination, and write a test that opens it.

## Background

### Navigation Compose in short
- **`NavController`** holds the back stack and has the methods that change it: `navigate(...)`, `popBackStack()`.
- **`NavHost`** is the composable that shows the screen on top of the back stack. Inside its builder you list every destination with `composable<Route> { ... }`.
- A **destination** is one screen. Each time you navigate to it, a new **back stack entry** (`NavBackStackEntry`) is created. The entry holds the route arguments and its own `SavedStateHandle`.

Read more: [Navigation with Compose](https://developer.android.com/develop/ui/compose/navigation), [Navigation overview](https://developer.android.com/guide/navigation)

### Type-safe routes
A route is a class marked `@Serializable` (from kotlinx.serialization). A screen without arguments is a `data object`; a screen with arguments is a `data class`, and its properties are the arguments. You navigate by passing an instance, `navController.navigate(Profile("u-7"))`, and the target reads it back with `entry.toRoute<Profile>()`. The compiler checks names and types, so there are no string routes like `"profile/{id}"` that can be misspelled.

```kotlin
@Serializable data object Home
@Serializable data class Profile(val userId: String)

NavHost(navController, startDestination = Home) {
    composable<Home> {
        HomeScreen(onOpenProfile = { id -> navController.navigate(Profile(id)) })
    }
    composable<Profile> { entry ->
        val route = entry.toRoute<Profile>()
        ProfileScreen(userId = route.userId, onBack = { navController.popBackStack() })
    }
}
```

Read more: [Type safety in Kotlin DSL and Navigation Compose](https://developer.android.com/guide/navigation/design/type-safety)

### Screens don't know the `NavController`
`ListScreen` and `DetailScreen` take lambdas (`onOpen`, `onBack`, `onRedeem`), not a `NavController`. All navigation is in `AppNavHost`. Screens stay easy to preview and test, and the whole navigation graph is in one place.

### Returning a result to the previous screen
Navigation has no "return value". Instead, every back stack entry has a `SavedStateHandle`, a small key-value store. The screen that wants to return something writes into the handle of the **previous** entry (`navController.previousBackStackEntry`) and then pops itself. The previous screen observes its own handle, so it sees the new value when it is shown again.

```kotlin
// On the screen that returns a result
navController.previousBackStackEntry?.savedStateHandle?.set("picked_color", "blue")
navController.popBackStack()

// On the screen that receives it, inside its composable<...> { entry -> ... }
val pickedColor by entry.savedStateHandle
    .getStateFlow<String?>("picked_color", null)
    .collectAsState()
```

Read more: [Returning a result](https://developer.android.com/guide/navigation/use-graph/programmatic#returning_a_result)

### `launchSingleTop`
By default every `navigate` call adds a new entry, so two quick clicks open the same screen twice and the user has to press Back twice. The options lambda of `navigate` can set `launchSingleTop = true`: when the target route is already on top of the back stack, no second copy is added.

```kotlin
navController.navigate(Settings) { launchSingleTop = true }
```

Read more: [API: NavOptionsBuilder.launchSingleTop](https://developer.android.com/reference/kotlin/androidx/navigation/NavOptionsBuilder#launchSingleTop())
