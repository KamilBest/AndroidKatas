# bonus04 · Write unit tests for a premium calculator (mutation testing)

**Difficulty:** medium · **Time:** 60 min · **Category:** Testing · unit tests and mutation testing · **Type:** write tests

## Goal
Write unit tests for an insurance premium calculator that are good enough to catch 13 hidden bugs.

The calculator is ready and works; you only write tests. `PremiumCalculator` computes the price of health insurance for a month or a year from the plan, the applicant's age, smoking, the number of family members and the years with the company. The rules are in the table below.

How do you know your tests are good? There are 13 copies of the calculator, each with one small bug (a *mutant*), for example a boundary moved by one year. The `mutationTest` task runs your tests against each copy. A good test suite fails on every one of them ("kills the mutant").

Example: plan STANDARD for a 30-year-old with nothing else costs 90.00 zł a month, so `quote` returns `9000` (grosze).

- **Code to test (ready, don't change it):** `src/main/kotlin/katas/bonus04/PremiumCalculator.kt`
- **Your tests:** `src/test/kotlin/katas/bonus04/PremiumCalculatorTest.kt`. One example test is already there.
- **Run your tests:** `./gradlew :bonus04-write-unit-tests:test`
- **Check them against the bugs:** `./gradlew :bonus04-write-unit-tests:mutationTest`. The goal is 13 of 13 mutants killed.

## Task

### The rules
`quote(plan, applicant, billing)` returns the premium in grosze (1 zł = 100 grosze).

| Rule | Value |
|---|---|
| Base price per month | BASIC 50 zł, STANDARD 90 zł, PREMIUM 150 zł |
| Age of the holder | under 18 → `IllegalArgumentException` · 18–25 → × 0.8 · 26–45 → × 1.0 · 46–60 → × 1.4 · 61 and more → × 2.0 |
| Smoker | the holder's part × 1.25 |
| Family members (`dependents`) | + 40% of the **base price** for each person, counted for at most 4 people; a negative number → `IllegalArgumentException` |
| Loyalty (`loyaltyYears`) | 3–4 years → −5%, 5 or more years → −10%, from the **whole** monthly amount (holder and family) |
| Yearly billing (`Billing.ANNUAL`) | 12 × the monthly amount × 0.95 |
| Rounding | to a whole grosz, `HALF_UP`, only once at the end |

So the monthly amount is: `(base × age factor × smoker factor + base × 0.40 × family members) × (1 − loyalty discount)`.

### Steps
1. **Create the calculator with `premiumCalculator()`** (it is already in the example test). Never write `DefaultPremiumCalculator()` in a test: `mutationTest` makes `premiumCalculator()` return a buggy copy, and a test that creates the class directly would always test the correct one.
2. **Write one test per rule.** For each row of the table, write a test that would fail if that rule changed. Compute the expected number yourself and write the calculation in a comment, like `// 90 zł × 1.4 = 126.00 zł`.
3. **Test both sides of every boundary.** For age: 17 and 18, 25 and 26, 45 and 46, 60 and 61. For loyalty: 2 and 3, 4 and 5 years. For family members: 4 and 5 people. A boundary bug (`<` instead of `<=`) only shows up exactly at the boundary.
4. **Test the error cases** with `assertFailsWith<IllegalArgumentException>`.
5. **Test the combinations** where the order of operations matters: family members together with an age factor or smoking (the family part comes from the base price, not from the holder's price), and family members together with loyalty (the discount covers the family part too).
6. **Test the rounding** with a case where the exact result ends in exactly half a grosz, so `HALF_UP` gives a different result than other rounding modes.
7. **Run `mutationTest`.** For every mutant that survives, read its name in the report, think which rule it breaks, and add a test that fails for it.

Give each test a name that says which rule it checks, and keep one reason to fail per test.

**Extra (optional):** kill all 13 mutants with at most 12 tests, and write the age boundaries as one parameterized test.

## Background

### Equivalence classes and boundary values
You can't test every input, so you group inputs that the code treats the same way into *equivalence classes* (for example: ages 26–45 all have the factor 1.0) and test one representative of each class. Most bugs, however, are at the edges between classes: `age < 26` vs `age <= 26`. So for every boundary, test the last value on one side and the first value on the other.

### Compute the expected value by hand
A test that computes its expected value with the same formula as the code (or copies a number printed by the code) only checks that the code agrees with itself. Compute the value from the rules, on paper or in your head, and write the calculation in a comment. Then the test checks the rules, not the implementation.

```kotlin
@Test
fun `a 70-year-old pays double for a museum ticket`() {
    // 20.00 zł × 2.0 = 40.00 zł = 4000 grosze
    assertEquals(4000, ticketPrice(age = 70))
}

@Test
fun `a negative age is rejected`() {
    assertFailsWith<IllegalArgumentException> { ticketPrice(age = -1) }
}
```

Read more: [kotlin.test](https://kotlinlang.org/api/core/kotlin-test/), [Boundary-value analysis (Wikipedia)](https://en.wikipedia.org/wiki/Boundary-value_analysis)

### Rounding `HALF_UP`
`HALF_UP` rounds a value that is exactly in the middle away from zero: 12.5 gr → 13 gr. `HALF_DOWN` would give 12 gr and `HALF_EVEN` 12 gr too. Most inputs never land exactly on a half, so a rounding bug stays hidden unless one test is built to produce a half. Look for a combination of base price and factors that gives exactly half a grosz.

Read more: [RoundingMode (Java docs)](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/math/RoundingMode.html)

### Mutation testing
Code coverage tells you which lines ran during the tests, not whether the tests would notice a mistake in them. Mutation testing checks exactly that: it makes small changes to the code (moves a boundary, changes a constant, removes a check), runs your tests against each changed version, and reports the ones that still pass. A surviving mutant means a rule that no test really pins down. Here the mutants are prepared by hand; tools like PIT do the same automatically (see ex09).

Read more: [Mutation testing (Wikipedia)](https://en.wikipedia.org/wiki/Mutation_testing), [PIT mutation testing](https://pitest.org/)
