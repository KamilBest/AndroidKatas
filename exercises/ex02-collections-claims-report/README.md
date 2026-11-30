# ex02 · Claims report with collection operators

**Difficulty:** easy · **Time:** 35 min · **Category:** Kotlin · collections · **Type:** implement

## Goal
Build a small report from a list of claims with Kotlin collection operators (`groupBy`, `sumOf`, `sortedWith`, `take` and others) instead of `for` loops and mutable lists.

An insurance back office has a list of claims. Each `Claim` has an id, a patient, a provider (clinic), a category, an amount in grosze and a date. The report answers four questions: how much was claimed in each category, which providers cost the most, which claims look like they were entered twice, and which are the first big claims in a stream that never ends.

Example: claims `DENTAL 100`, `DENTAL 50` and `PHARMACY 30` give `totalByCategory` = `{DENTAL=150, PHARMACY=30}`.

- **Code:** `src/main/kotlin/katas/ex02/ClaimsReport.kt`. Each function has a KDoc with its exact rules. `Claim.kt` has the data and must not be changed.
- **Tests:** `src/test/kotlin/katas/ex02/ClaimsReportTest.kt`
- **Run:** `./gradlew :ex02-collections-claims-report:test`

## Task
Implement the four functions of `ClaimsReport`. Each one fits in 1 to 4 lines. Don't use `for` loops or `mutableListOf`/`mutableMapOf`; chain collection operators instead.

1. **`totalByCategory(claims)`**: return a map from each category to the sum of `amountMinor` of its claims. A category with no claims is not in the map, so an empty list gives an empty map.
2. **`topProviders(claims, n)`**: sum the amounts for each provider and return the `n` providers with the biggest sums as pairs `provider to sum`, biggest first. When two providers have the same sum, sort them by name from A to Z. When there are fewer than `n` providers, return all of them.
3. **`suspectedDuplicates(claims)`**: find claims that have the same patient, provider, amount and date (the `id` and category don't matter). Return each such group as a list, and only groups with 2 or more claims. Keep the order in which the claims appear in the input, both for the groups and inside each group.
4. **`firstLargeClaims(claims, thresholdMinor, n)`**: return the first `n` claims whose amount is at least `thresholdMinor`. The input is a `Sequence` that may never end, so the function must stop reading as soon as it has `n` claims. The test checks how many elements were read.

**Extra (optional):** rewrite `totalByCategory` so it creates no lists in between, and count how many passes over the data each version makes.

## Background

### Collection operators
Kotlin collections have functions that take a lambda and return a new collection, so most data transformations are a short chain instead of a loop with temporary variables. A useful way to pick an operator is to look at the shape of the input and the output:

- List to Map: `groupBy` (each key gets a list of elements), `associate`/`associateBy` (each key gets one value).
- Map to List: `map { (key, value) -> ... }`, `toList()` (gives pairs), `.values`, `.keys`.
- Many values to one: `sumOf`, `count`, `fold`, `maxBy`.
- Order and size: `sortedWith`, `sortedBy`, `take(n)`, `filter`.

```kotlin
val words = listOf("apple", "avocado", "banana")

words.groupBy { it.first() }              // {a=[apple, avocado], b=[banana]}
words.sumOf { it.length }                 // 18
mapOf("a" to 2, "b" to 1).toList()        // [(a, 2), (b, 1)]
words.filter { it.length > 5 }.take(1)    // [avocado]
```

`groupBy` keeps the keys in the order in which they first appear (it returns a `LinkedHashMap`), and the elements inside each list keep their input order. You don't need extra sorting to keep "the order of first appearance".

Read more: [Collection operations overview](https://kotlinlang.org/docs/collection-operations.html), [Grouping](https://kotlinlang.org/docs/collection-grouping.html), [Aggregate operations (`sumOf`, `fold`)](https://kotlinlang.org/docs/collection-aggregate.html), [API reference: kotlin.collections](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.collections/)

### `groupBy` versus `groupingBy`
`groupBy` builds a full list for every key, even when you only need a count or a sum. `groupingBy { key }` returns a lazy `Grouping`, and functions like `eachCount()` or `fold(...)` compute the result for each key in one pass, without the lists in between.

```kotlin
words.groupingBy { it.first() }.eachCount()                              // {a=2, b=1}
words.groupingBy { it.first() }.fold(0) { total, w -> total + w.length } // {a=12, b=6}
```

### Sorting by more than one rule
`sortedWith` takes a `Comparator`. You build one with `compareBy` / `compareByDescending` for the first rule and add more rules with `thenBy` / `thenByDescending`. A later rule is used only when the earlier ones say "equal".

```kotlin
// Longest first; words of the same length alphabetically
words.sortedWith(compareByDescending<String> { it.length }.thenBy { it })  // [avocado, banana, apple]
```

Read more: [Ordering](https://kotlinlang.org/docs/collection-ordering.html)

### Composite keys
To group by several fields at once, the key must be one value that is equal when all the fields are equal. A `data class` (or `Pair`/`Triple`) gives you this for free, because it generates `equals` and `hashCode` from all its properties.

```kotlin
data class NameAndSize(val first: Char, val length: Int)
words.groupBy { NameAndSize(it.first(), it.length) }
words.groupBy { it.first() to it.length }   // the same with a Pair
```

Read more: [Data classes](https://kotlinlang.org/docs/data-classes.html)

### Sequences: lazy processing
A `List` operation runs on all elements before the next operation starts: `filter` builds a whole new list, then `take` reads from it. A `Sequence` works element by element: each element goes through the whole chain before the next one is read, and `take(n)` stops reading once it has `n` results. That is why a sequence can be infinite, and why it reads only as much as needed.

```kotlin
// Reads only 1..6, stops after the third even number
generateSequence(1) { it + 1 }.filter { it % 2 == 0 }.take(3).toList()  // [2, 4, 6]
```

Remember to end the chain with a terminal operation such as `toList()`; until then nothing is computed.

Read more: [Sequences](https://kotlinlang.org/docs/sequences.html)
