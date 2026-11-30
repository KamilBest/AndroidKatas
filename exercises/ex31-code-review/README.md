# ex31 · Code review: find the problems in a PR

**Difficulty:** hard · **Time:** 45 min · **Category:** Practice · code review · **Type:** review

## Goal
Review a colleague's pull request: find the problems, rank them by how serious they are, and explain each one.

A colleague opened a pull request that adds a patient profile screen. It touches 4 files. The code compiles and the happy path works, but it has more than ten problems, from security and privacy to coroutines, UI state, Compose and error handling.

You do the reviewer's job. You don't need to fix the code; you write a review that tells the author what to change and why.

- **Read:** `PR_DESCRIPTION.md` and the 4 files in `src/main/kotlin/katas/ex31/`
- **Write:** `REVIEW.md` in the module folder (`exercises/ex31-code-review/REVIEW.md`)
- **No tests.** You can compile the module with `./gradlew :ex31-code-review:compileDebugKotlin` if you want to try a fix.

## Task
1. **Read the PR description.** Note what the author says the change does and how it was tested. Claims in the description are things to check too.
2. **Read every file, line by line.** Go through the areas from the list in *Background* in that order, and note each problem with its file and line number.
3. **Write each problem as one line in `REVIEW.md`**, in this format:

   ```
   - [severity] File.kt:line – what is wrong → why it is a problem → how to fix it
   ```

   `severity` is one of `blocker`, `major`, `minor` or `nit` (see *Background*). Example with code that is not from this PR:

   ```
   - [major] CartViewModel.kt:31 – the ViewModel keeps an Activity in a field → the Activity can't be garbage collected after rotation, so it leaks → pass the data it needs, or use the application context
   ```

4. **Sort the list** from the most serious (`blocker`) to the least (`nit`).
5. **Add a short "What is good" section** with one or two things the author did well.
6. **Optional:** fix the code on a separate branch, so you can compare your fixes with your review.

Write about the code, not the person ("this line logs the PESEL", not "you log the PESEL"), give a reason for every point, and no sarcasm.

**Extra (optional):** set a 45-minute timer, and start `REVIEW.md` with one decision sentence: "Approve" or "Request changes", and why.

## Background

### What to check, in this order
Start with what hurts users most, and end with style:
1. **Security and privacy:** secrets in the code, tokens and personal data stored or logged in plain text. Health data and national IDs (like PESEL) are sensitive personal data.
2. **Memory leaks:** objects with a short life (an `Activity`, a `View`, a `Context` that is not the application context) kept by objects that live longer (a ViewModel, a singleton).
3. **Coroutines:** work started in `GlobalScope` instead of a scope tied to a lifecycle, blocking calls on the main thread, wrong dispatchers, caught `CancellationException`.
4. **UI state:** state that the UI can change from outside, mutable data in the state, several fields that can contradict each other.
5. **Compose:** side effects with wrong keys that run too often, state read in the wrong place, missing `Modifier` parameter.
6. **Error handling:** errors that are swallowed, crashes from `!!`, technical messages shown to the user.
7. **Correctness and testability:** time zones, `Date()` and other hidden dependencies that tests can't control, thread-safety of shared objects.
8. **Style and readability.**

### Severity levels
- **`blocker`**: must be fixed before merge. A data leak, a secret in the repository, a crash, data loss.
- **`major`**: should be fixed in this PR. A memory leak, work on the wrong thread, a wrong result in a common case.
- **`minor`**: worth fixing, but doesn't block the merge. Readability, a missing test, a rare edge case.
- **`nit`**: small cosmetic things, like a name or formatting. Mark them clearly so the author knows they are optional.

### Writing a good review comment
A good comment says **what** is wrong (with the exact line), **why** it matters (the effect for the user or the team), and **how** to fix it (a direction, not always ready code). Comment on the code, not the person, and ask a question when you are not sure ("Is this called from the main thread?"). Point out good solutions too: it tells the author what to keep doing.

Read more: [Google: How to do a code review](https://google.github.io/eng-practices/review/reviewer/), [Google: How to write code review comments](https://google.github.io/eng-practices/review/reviewer/comments.html)

### Android docs for this review
- [Security best practices](https://developer.android.com/privacy-and-security/security-tips): storing data, logging, keys in code.
- [Avoid memory leaks: ViewModel overview](https://developer.android.com/topic/libraries/architecture/viewmodel#lifecycle): why a ViewModel must not keep a reference to an Activity or a View.
- [Coroutines best practices](https://developer.android.com/kotlin/coroutines/coroutines-best-practices): scopes, dispatchers, `GlobalScope`.
- [Side-effects in Compose](https://developer.android.com/develop/ui/compose/side-effects): keys of `LaunchedEffect`.
- [UI layer: state production](https://developer.android.com/topic/architecture/ui-layer/state-production): exposing state from a ViewModel.
