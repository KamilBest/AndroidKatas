# bonus02 · PESEL validator + parameterized tests

**Difficulty:** easy · **Time:** 45 min · **Category:** Testing · parameterized tests · **Type:** implement + write tests

## Goal
Write a PESEL validator that returns a result instead of throwing, and write your own parameterized test for it.

PESEL is the Polish national ID number: 11 digits that hold the birth date, a serial number, the sex and a check digit. The validator reads the number and either returns the birth date and sex, or says exactly what is wrong with it.

Example: `44051401458` is valid: born on 14 May 1944, male. `4405140145` (10 digits) is `WRONG_LENGTH`.

A *parameterized test* is one test method that JUnit runs once for every row of a table of inputs. `PeselValidTest.kt` has two of them as examples; you write a third one.

- **Code:** `src/main/kotlin/katas/bonus02/Pesel.kt`
- **Tests:** `PeselValidTest.kt` (given), `PeselInvalidDateTest.kt` (you write it), both in `src/test/kotlin/katas/bonus02/`
- **Run:** `./gradlew :bonus02-pesel-parametrized-tests:test`

## Task

### How a PESEL is built
The 11 digits are `YYMMDDZZZZC`:
- `YY`: the last two digits of the birth year.
- `MM`: the month, with an offset that tells the century:

  | Years | Stored month |
  |---|---|
  | 1800–1899 | month + 80 (81–92) |
  | 1900–1999 | month (01–12) |
  | 2000–2099 | month + 20 (21–32) |
  | 2100–2199 | month + 40 (41–52) |
  | 2200–2299 | month + 60 (61–72) |

  For example `44 05 14` is 14 May 1944, and `02 27 08` is 8 July 2002 (27 = 7 + 20).
- `DD`: the day of the month.
- `ZZZZ`: a serial number. Its last digit (the 10th digit of the PESEL) is the sex: odd = male, even = female.
- `C`: the check digit. Multiply digits 1–10 by the weights `1 3 7 9 1 3 7 9 1 3`, add the results, and compute `C = (10 - sum % 10) % 10`. It must equal the 11th digit.

### Steps
1. **`Pesel.parse(input)`**: return `PeselResult.Valid(birthDate, sex)` for a correct number, or `PeselResult.Invalid(reason)` with the **first** problem found, checked in this order:
   1. not exactly 11 characters → `WRONG_LENGTH`,
   2. a character that is not a digit (also a space) → `NOT_DIGITS`,
   3. the date doesn't exist (month 13, 30 February, 29 February in a year that is not a leap year, a month outside all century ranges) → `INVALID_DATE`,
   4. the check digit doesn't match → `WRONG_CHECKSUM`.

   Don't throw exceptions for bad input; return `Invalid`. `PeselValidTest` and `PeselInvalidTest` check this step.

2. **`PeselInvalidDateTest`**: in the empty file, write a parameterized test (JUnit 4, `@RunWith(Parameterized::class)`) that checks that these dates give `INVALID_DATE`:
   - 31 April,
   - 29 February 1900 (1900 is not a leap year: it is divisible by 100 but not by 400),
   - month `00`,
   - day `00`,
   - month `93` (outside every century range).

   Each input must have a **correct check digit**. Otherwise you can't tell whether `parse` failed on the date or on the checksum. Add a helper in the `companion object` that takes the first 10 digits and appends the right check digit, and build the inputs with it. Give the test a `name` pattern, so the report shows which case failed.

**Extra (optional):** use a table (for example a list of month offsets and centuries) instead of a chain of `if`s for the century, and add a valid PESEL from the years 2200–2299 to the tests.

## Background

### A result type instead of exceptions
`parse` returns a `sealed interface PeselResult` with two cases, `Valid` and `Invalid`. Invalid input is an expected situation (the user made a typo), not an error in the program, so it is part of the return type. The caller has to handle both cases in a `when`, and the compiler checks that none is missing. Exceptions stay for problems the code can't expect.

```kotlin
when (val result = Pesel.parse(text)) {
    is PeselResult.Valid -> showBirthDate(result.birthDate)
    is PeselResult.Invalid -> showError(result.reason)
}
```

Read more: [Sealed classes and interfaces](https://kotlinlang.org/docs/sealed-classes.html)

### Checking a date with `LocalDate`
`LocalDate.of(year, month, day)` knows month lengths and leap years. For a date that doesn't exist it throws `DateTimeException`. You can turn that into a value with `runCatching { ... }.getOrNull()`.

```kotlin
LocalDate.of(2024, 2, 29)                                  // OK, 2024 is a leap year
runCatching { LocalDate.of(2023, 2, 29) }.getOrNull()     // null
runCatching { LocalDate.of(2023, 13, 1) }.getOrNull()     // null
```

Read more: [LocalDate (Java docs)](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/LocalDate.html)

### Working with digits
```kotlin
"12345".all { it.isDigit() }                             // true
'7'.digitToInt()                                         // 7
"123".map { it.digitToInt() }                            // [1, 2, 3]
listOf(1, 3, 7).zip(listOf(2, 2, 2)) { a, b -> a * b }   // [2, 6, 14]
"990512".substring(2, 4)                                 // "05"
```

### Parameterized tests in JUnit 4
With `@RunWith(Parameterized::class)`, JUnit 4:
1. calls the `@Parameters` function in the `companion object` (it must be `@JvmStatic`) to get a list of rows,
2. creates the test class once per row, passing the row's values to the constructor,
3. runs every `@Test` method on each instance.

The `name` in `@Parameters(name = "{index}: {0}")` builds the name of each case from the row number and the values, so a failure says which input broke. Android instrumented tests still use JUnit 4, which is why this kata uses it too.

```kotlin
@RunWith(Parameterized::class)
class IsEvenTest(private val number: Int, private val expected: Boolean) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{index}: {0} is even = {1}")
        fun data() = listOf(
            arrayOf<Any>(2, true),
            arrayOf<Any>(7, false),
        )
    }

    @Test
    fun `detects even numbers`() {
        assertEquals(expected, number % 2 == 0)
    }
}
```

Read more: [JUnit 4: Parameterized tests](https://github.com/junit-team/junit4/wiki/Parameterized-tests)
