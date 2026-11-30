# ex26 · Write Compose UI tests

**Difficulty:** medium · **Time:** 40 min · **Category:** Compose · UI tests · **Type:** write tests

## Goal
Write UI tests for a ready refund claim form.

The form is ready and you write the tests. `ClaimForm` is a Compose form for a refund claim: an amount, a category, a description, and a submit button that is enabled only when the form is valid. Your tests type into fields, click, and check what is shown and what is sent. They run on the JVM with Robolectric, with no emulator.

Example test: type `123,45`, pick "Drugs", type a description, click "Submit claim": `onSubmit` gets an amount of `12345` grosze.

- **Code to test (ready, don't change it):** `src/main/kotlin/katas/ex26/ClaimForm.kt`
- **Your tests:** `src/test/kotlin/katas/ex26/ClaimFormTest.kt`. One example test is already there.
- **Run:** `./gradlew :ex26-compose-write-ui-tests:testDebugUnitTest` (an Android module, so the task is `testDebugUnitTest`)

## Task
How the form behaves:
- **Amount** (a text field with `testTag("amount")`): accepts a decimal comma or dot (`123,45` and `123.45`), at most 2 digits after it, from 0,01 zł to 10 000 zł. The error text `"Enter an amount from 0,01 to 10 000 zł"` appears only when something wrong has been typed; an empty field shows no error.
- **Category**: three chips, `"Doctor"`, `"Drugs"` and `"Rehab"`. Clicking one selects it.
- **Description** (a text field with `testTag("description")`): at most 200 characters; anything longer is cut to 200. Under the field a counter shows `"N/200"`.
- **"Submit claim"** button: enabled only when the amount is valid, a category is selected and the description is not blank. Clicking it calls `onSubmit(ClaimDraft(amountMinor, category, description.trim()))`.

Write tests in `ClaimFormTest.kt` that check, at least:
1. The initial state: the button is disabled and no error is shown.
2. A wrong amount shows the error, and the error disappears after a correct amount is typed.
3. An amount with a comma: `"123,45"` is sent as `12345`.
4. The amount limits: `0,01` and `10 000` (`10000`) are accepted; `0` and `10000,01` are not.
5. The description counter shows the number of characters.
6. A description longer than 200 characters is cut to 200 (the counter shows `200/200`).
7. `onSubmit` gets exactly the expected `ClaimDraft`, with the description after `trim()`.

Give each test a name that says what it checks, and keep one reason to fail per test.

**Extra (optional):** write all the tests through a Robot (see below), and the amount limits as one loop over (value, expected result) pairs.

## Background

### How Compose UI tests work
`createComposeRule()` gives a test rule that can draw composables without an Activity. `setContent { ... }` puts your composable on the "screen". The test then works on the *semantics tree*, the description of the UI that accessibility services also use. Every test has three parts:
- **finders** select a node: `onNodeWithTag("amount")`, `onNodeWithText("Submit claim")`,
- **actions** act on it: `performTextInput("12")`, `performTextReplacement("13")`, `performClick()`,
- **assertions** check it: `assertIsEnabled()`, `assertIsNotEnabled()`, `assertExists()`, `assertDoesNotExist()`, `assertTextContains("3/200")`.

The rule waits until Compose has finished recomposing before each finder and assertion, so you never need `Thread.sleep`.

```kotlin
@get:Rule
val rule = createComposeRule()

@Test
fun `saves the typed name`() {
    var saved: String? = null
    rule.setContent { NameForm(onSave = { saved = it }) }

    rule.onNodeWithTag("name").performTextInput("Ala")
    rule.onNodeWithText("Too short").assertDoesNotExist()
    rule.onNodeWithText("Save").assertIsEnabled().performClick()

    assertEquals("Ala", saved)
}

rule.onNodeWithTag("name").performTextReplacement("Ola")   // replaces the whole text
rule.onNodeWithTag("name").performTextClearance()
rule.onNodeWithText("Save").assertIsNotEnabled()
rule.onNodeWithText("3/20").assertExists()
rule.onNodeWithText("Error", substring = true).assertExists()
```

Read more: [Test your Compose layout](https://developer.android.com/develop/ui/compose/testing), [Compose testing cheatsheet](https://developer.android.com/develop/ui/compose/testing/testing-cheatsheet), [Semantics in tests](https://developer.android.com/develop/ui/compose/testing/semantics)

### Checking a callback
The form reports a submit through `onSubmit`. In the test, pass a lambda that saves the argument in a local `var`, then check that `var` after the click. This is a simple hand-made spy; no mocking library is needed.

### Boundary values
For a range like "0,01 to 10 000", most bugs are at the edges (`<` instead of `<=`). Test exactly on each limit and just outside it. See ex09 for more on this.

### Robots (page objects)
A test that does `onNodeWithTag("amount").performTextReplacement("12")` in every line shows *how* the form is driven, not *what* the user does. A Robot is a small class with methods named after user actions (`enterAmount("12")`, `pickCategory("Drugs")`, `submit()`) and checks (`assertSubmitDisabled()`). Tests then read like scenarios, and when the UI changes, only the Robot changes.

```kotlin
class NameFormRobot(private val rule: ComposeContentTestRule) {
    fun typeName(name: String) = apply { rule.onNodeWithTag("name").performTextReplacement(name) }
    fun assertSaveEnabled() = apply { rule.onNodeWithText("Save").assertIsEnabled() }
}
```
