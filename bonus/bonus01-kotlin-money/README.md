# bonus01 · Money: `value class`, operators, rounding

**Difficulty:** easy · **Time:** 30–45 min · **Category:** Kotlin · domain types · **Type:** implement

## Goal
Write a `Money` type that counts money exactly and never loses a grosz.

Money is easy to get wrong in code. With `Double`, `0.1 + 0.2` is `0.30000000000000004`, and splitting 100 zł into 3 parts can lose a grosz. `Money` avoids this by storing the amount as a whole number of grosze in a `Long` (12.34 zł is `1234`). On top of that it parses text like `"12.34"`, does arithmetic that fails loudly on overflow, computes percentages with a clear rounding rule, and splits an amount into parts that always add up to the total.

Example: 100.00 zł split into 3 gives `[33.34, 33.33, 33.33]`, which adds up to 100.00 again.

- **Code:** `src/main/kotlin/katas/bonus01/Money.kt`
- **Tests:** `src/test/kotlin/katas/bonus01/MoneyTest.kt`
- **Run:** `./gradlew :bonus01-kotlin-money:test`

## Task
Work in `Money.kt` and replace each `TODO()`. `Money` is already a value class with a private constructor; `ZERO` and `ofMinor(...)` are done. Keep the names, because the tests use them.

1. **`Money.of(text)`: parse an amount.**
   - Accept an optional minus sign, then digits, then optionally a dot with 1 or 2 digits: `"12.34"` → `1234`, `"-0.5"` → `-50`, `"7"` → `700`.
   - Reject everything else with `IllegalArgumentException`: `"1.234"` (3 decimals), `"1,50"` (a comma), `"1."` (a dot with no digits), `"abc"` and `""`.
   - A regular expression or `toBigDecimalOrNull()` plus a check of `scale()` both work. Use `BigDecimal` to turn the text into grosze, never `Double`.

2. **Operators.**
   - `a + b`, `a - b`, `a * 3` (times an `Int`) and `-a` (`unaryMinus`) return a new `Money`.
   - When the result doesn't fit in a `Long`, throw `ArithmeticException` instead of silently wrapping around. Use `Math.addExact`, `Math.subtractExact`, `Math.multiplyExact` and `Math.negateExact`.
   - `compareTo` compares the grosze, so `<` and `>` work.

3. **`percent(p)`: a percentage of the amount, rounded with `HALF_EVEN` to a whole grosz.**
   - 3% of 10.50 zł is 31.5 gr, which rounds to 32 gr (`0.32`). 2% of 1.25 zł is 2.5 gr, which rounds to 2 gr; 2% of 1.75 zł is 3.5 gr, which rounds to 4 gr. A half always goes to the even number.
   - Calculate with `BigDecimal` and round once, at the end.

4. **`split(n)`: split into `n` equal instalments.**
   - Return a list of `n` amounts whose sum is exactly the original amount. The parts differ by at most 1 grosz, and the extra grosze go to the first parts: 100.00 / 3 → `[33.34, 33.33, 33.33]`, and 0.02 / 3 → `[0.01, 0.01, 0.00]`.
   - It must also work for 0 and for negative amounts.
   - `n` ≤ 0 → `IllegalArgumentException`.

5. **`allocate(ratios)`: split by ratios.**
   - `1.00` with `[70, 30]` → `[0.70, 0.30]`. A ratio of `0` gets `0.00`.
   - When the division isn't exact, hand out the leftover grosze one by one, so the parts always add up to the amount: `0.05` with `[1, 1, 1]` gives parts whose sum is 5 grosze.
   - An empty list → `IllegalArgumentException`.

6. **`toString()`**: the amount with a dot, always two decimals, and `" PLN"`: `"12.34 PLN"`, `"-0.50 PLN"`, `"0.00 PLN"`, `"1000.05 PLN"`. Be careful with amounts between -1 and 0: `-50` grosze is `"-0.50"`, not `"0.-50"`.

**Extra (optional):** make `split` and `allocate` share one function that hands out the remainder, and explain why the parts always add up to the amount.

## Background

### Why not `Double`
`Double` stores numbers in binary, and most decimal fractions (like 0.1) have no exact binary form. Every operation adds a tiny error, and after enough operations the error shows up as a wrong grosz. For money, use whole numbers of the smallest unit (grosze, cents) in a `Long`, and `BigDecimal` where you need decimal math, such as parsing text or computing percentages.

```kotlin
0.1 + 0.2                                  // 0.30000000000000004
BigDecimal("0.1") + BigDecimal("0.2")      // 0.3
```

Read more: [BigDecimal (Java docs)](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/math/BigDecimal.html)

### `BigDecimal` basics
A `BigDecimal` is an exact decimal number: digits plus a *scale*, the number of digits after the dot. Always create it from a `String` (`BigDecimal("12.34")`), because `BigDecimal(12.34)` copies the `Double` error.

```kotlin
val price = BigDecimal("19.99")
price.scale()                                    // 2
price.movePointRight(2).longValueExact()         // 1999 (throws if it doesn't fit or isn't whole)
BigDecimal.valueOf(1999).movePointLeft(2)        // 19.99
BigDecimal("2.675").setScale(2, RoundingMode.HALF_EVEN)   // 2.68
"9.9x".toBigDecimalOrNull()                      // null
```

### Rounding modes
`RoundingMode` decides what happens with a value exactly in the middle (like 2.5):
- `HALF_UP` rounds it away from zero: 2.5 → 3, 3.5 → 4. This is the school rule.
- `HALF_EVEN` (banker's rounding) rounds it to the even neighbour: 2.5 → 2, 3.5 → 4. Over many operations half of the middle cases go up and half go down, so the errors cancel out instead of adding up.

Read more: [RoundingMode (Java docs)](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/math/RoundingMode.html)

### Overflow
`Long` has a maximum value. `Long.MAX_VALUE + 1` in Kotlin doesn't fail: it silently becomes `Long.MIN_VALUE`, a huge negative number. For money that is a silent disaster. `Math.addExact(a, b)` and the other `...Exact` functions do the same math but throw `ArithmeticException` when the result doesn't fit.

```kotlin
Long.MAX_VALUE + 1                    // -9223372036854775808, no error
Math.addExact(Long.MAX_VALUE, 1L)     // ArithmeticException
Math.multiplyExact(5L, 3.toLong())    // 15
```

Read more: [Math.addExact (Java docs)](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/lang/Math.html#addExact(long,long))

### Splitting without losing a grosz
Integer division drops the remainder: `100 / 3` is `33`, and `3 * 33 = 99`. The remainder (`100 % 3 = 1`) is exactly the number of grosze that got lost. To split correctly, give every part the result of the division, then hand out the remainder, one grosz each, to the first parts. For ratios it works the same way: compute each part with integer division, then hand out what is missing.

```kotlin
7 / 3      // 2
7 % 3      // 1  → one part gets 2 + 1
-7 / 3     // -2 (rounds toward zero)
-7 % 3     // -1 (the remainder has the sign of the dividend)
```

### Operators and value classes
Kotlin turns `a + b` into `a.plus(b)`, `a * 3` into `a.times(3)`, `-a` into `a.unaryMinus()`, and `a < b` into `a.compareTo(b) < 0`. You define them as `operator fun` members. A value class wraps one value without an extra object at runtime, and gets `equals` and `hashCode` based on that value (see ex04).

Read more: [Operator overloading](https://kotlinlang.org/docs/operator-overloading.html), [Inline value classes](https://kotlinlang.org/docs/inline-classes.html)
