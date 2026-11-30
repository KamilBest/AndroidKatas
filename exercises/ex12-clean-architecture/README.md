# ex12 · Clean Architecture: use case and dependency direction

**Difficulty:** medium · **Time:** 40 min · **Category:** Architecture · Clean Architecture · **Type:** implement + refactor

## Goal
Write the use case that refunds an invoice (dentist, physiotherapy) within a yearly limit, and keep the domain layer independent of the data layer, Retrofit and Android. A ready test, `ArchitectureTest`, reads the imports and checks these rules.

An insured person sends an invoice (for example from a dentist) and wants the money back. The policy has a yearly limit for each benefit, and a refund is paid only up to what is left of that limit this year.

Example: limit 1000 zł, already used 800 zł this year, invoice 300 zł gives `Accepted(200 zł)`.

The code is split into packages that act as layers: `domain` (business rules), `data` (API models) and `presentation` (formatting for the screen). You fix one import that points the wrong way, write the use case with its checks, and write the mapper from the API model to the domain model.

- **Code:** `src/main/kotlin/katas/ex12/`: `domain/BenefitNames.kt`, `domain/UseCases.kt`, `data/InvoiceDto.kt`. `domain/Model.kt` and `presentation/LimitsFormatter.kt` are ready.
- **Tests:** `src/test/kotlin/katas/ex12/`: `ArchitectureTest.kt` (layer rules), `StepsTest.kt` (small building blocks, start there), `UseCasesTest.kt` (the whole use case)
- **Run:** `./gradlew :ex12-clean-architecture:test`, or only the small steps: `./gradlew :ex12-clean-architecture:test --tests '*StepsTest'`

## Task
1. **Fix the dependency direction.** `ArchitectureTest` fails because `domain/BenefitNames.kt` imports `BenefitApiNames` from the `data` package. Move the display names into the `domain` package (for example a `when` over `BenefitType` inside `displayName()`) and remove the import. Keep the same texts: `Dentistry`, `Physiotherapy`, `Glasses`. The `formatLimits` test checks them.
2. **`checkInvoiceDate(issuedOn, today)`**: return `InvoiceInFuture` when the invoice date is after `today`, `InvoiceTooOld` when it is more than 90 days before `today`, and `null` when the date is fine. Exactly 90 days old is fine; 91 days is too old.
3. **`reimbursableAmount(amountMinor, annualLimitMinor, usedMinor)`**: how much to refund: what is left of the limit (`limit - used`), but not more than the invoice amount and never less than 0.
4. **`SubmitReimbursementUseCase(memberId, invoice)`**: check in this order and return the first result that applies:
   1. the date check from step 2 (`InvoiceInFuture` or `InvoiceTooOld`),
   2. the policy (`policies.benefitsFor(memberId)`) has no benefit of the invoice's type: `NotCovered`,
   3. the amount from step 3 is 0 (this year's limit is used up): `LimitExhausted`, and nothing is recorded,
   4. otherwise record the refund with `usage.record(memberId, invoice, amount)` and return `Accepted(amount)`.

   "Today" comes from the injected `clock`, in the `Europe/Warsaw` time zone. "This year" (the `year` passed to `usage.usedInYear`) is the current year in Warsaw, not the year printed on the invoice. The test sets the clock to 31 December 23:30 UTC, which is already 1 January in Warsaw.
5. **`InvoiceDto.toDomain()`** in the `data` package maps the API model to the domain `Invoice`:
   - `number` becomes `id`,
   - `category` (`"dental"`, `"physio"`, `"glasses"`) becomes the matching `BenefitType`,
   - `grossAmount` (a text like `"123.45"`, in złoty) becomes `amountMinor` in grosze (`12345`),
   - `date` (ISO text like `"2026-01-31"`) becomes a `LocalDate`.

**Extra (optional):** add `GetRemainingLimitsUseCase` (the limit minus this year's usage for each benefit) with your own test.

## Background

### Layers and the dependency rule
Clean Architecture splits code by responsibility:
- **domain**: business rules and models, in plain Kotlin. It knows nothing about where data comes from or how it is shown.
- **data**: talks to the outside world (network, database) and maps external models (DTOs) to domain models.
- **presentation**: turns domain data into what the screen shows.

The rule: dependencies point inwards, towards the domain. `data` and `presentation` may import from `domain`, but `domain` never imports from them, nor from libraries like Retrofit or Android. Then you can change the API, the database or the UI without touching the business rules, and you can test the rules with plain unit tests. In a real project the layers are often separate Gradle modules, so the compiler enforces the rule; here a test that reads imports does it (a "fitness function", like the tools Konsist or ArchUnit).

Read more: [Guide to app architecture](https://developer.android.com/topic/architecture), [Domain layer](https://developer.android.com/topic/architecture/domain-layer), [Data layer](https://developer.android.com/topic/architecture/data-layer)

### Dependency inversion: interfaces in the domain
The use case needs data from outside (policies, usage), but it must not import the data layer. So the domain defines the interfaces it needs (`PolicyRepository`, `UsageRepository` in `Model.kt`), and the data layer implements them. The use case gets them through its constructor. In tests you pass simple fakes, as `UseCasesTest` does.

### Use cases with `operator fun invoke`
A use case is one business action in its own class. With `operator fun invoke`, you can call an object like a function:

```kotlin
class GreetUserUseCase(private val users: UserRepository) {
    operator fun invoke(id: String): String = "Hi ${users.find(id).name}"
}

val greet = GreetUserUseCase(repo)
greet("42")                                    // the same as greet.invoke("42")
```

Read more: [Operator overloading: invoke](https://kotlinlang.org/docs/operator-overloading.html#invoke-operator)

### Mappers
A DTO (data transfer object) mirrors what the API sends: often only strings, with names chosen by the backend. A mapper, usually an extension function in the data layer, turns it into a domain model with proper types. The domain model doesn't change when the API format changes; only the mapper does.

```kotlin
fun UserDto.toDomain(): User = User(id = id, name = fullName.trim())
```

Money in text like `"123.45"` should not go through `Double`, because binary floating point can't store most decimal fractions exactly. `BigDecimal` parses the text exactly; `movePointRight(2)` turns złoty into grosze.

Read more: [Java: BigDecimal](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/math/BigDecimal.html)

### Time from an injected `Clock`, in the right time zone
`LocalDate.now()` reads the system clock, so a test can't control "today". Pass a `java.time.Clock` instead: production uses `Clock.systemUTC()`, tests use `Clock.fixed(...)`. A clock gives an instant, and the date depends on the time zone: 31 December 23:30 UTC is already 1 January 00:30 in Warsaw.

```kotlin
val zone = ZoneId.of("Europe/Warsaw")
val today: LocalDate = LocalDate.now(clock.withZone(zone))
val days: Long = ChronoUnit.DAYS.between(someDate, today)   // positive when someDate is before today
someDate.isAfter(today)
today.year                                                 // 2026
```

Read more: [Java: Clock](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/Clock.html), [Java: ChronoUnit.between](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/temporal/ChronoUnit.html#between(java.time.temporal.Temporal,java.time.temporal.Temporal))
