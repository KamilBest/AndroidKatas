# ex18 · Repository over Room: Flow from the database and mapping

**Difficulty:** medium · **Time:** 40 min · **Category:** Data · local database repository · **Type:** implement

## Goal
Write a repository over a local database only (a dose diary). The UI observes a `Flow`, and the repository turns database rows into the model the screen needs.

A dose diary: the user sees today's medicine doses and marks them as taken. Everything is stored only in a local database, and the screen observes it as a `Flow`, so the list updates by itself after every change.

The repository turns database rows (times as `Instant`, a "taken at" field) into what the screen shows: the name and dose, the local time, and a status `TAKEN`, `MISSED` or `PENDING`.

Example: a dose planned for 08:00, now 09:30, `missedAfter` 1 hour, not taken: `MISSED`.

`DoseDao` stands in for a Room `@Dao`: an interface with the same behaviour (its `Flow` emits again after every change), so the tests run as plain JVM tests.

- **Code:** `src/main/kotlin/katas/ex18/DoseRepository.kt`. The entity, the DAO interface and the domain model are in `Contracts.kt`.
- **Tests:** `src/test/kotlin/katas/ex18/StepsTest.kt` (the small functions, start there) and `src/test/kotlin/katas/ex18/DoseRepositoryTest.kt` (the repository, with `FakeDoseDao`)
- **Run:** `./gradlew :ex18-room-repository:test`, or only the small steps: `./gradlew :ex18-room-repository:test --tests '*StepsTest'`

## Task
1. **`todayRange(clock, zone)`**: return the start of today and the start of tomorrow, as `Instant`s, where "today" is the current date of `clock` in `zone`. On the day of a clock change the range is 23 or 25 hours long, so build both ends from dates; don't add 24 hours.
2. **`doseStatus(dose, now, missedAfter)`**:
   - `TAKEN` when `takenAt` is set,
   - otherwise `MISSED` when more than `missedAfter` has passed since `scheduledAt`,
   - otherwise `PENDING`. Exactly `missedAfter` late is still `PENDING`, and so is a dose planned for later.
3. **`DoseEntity.toDomain(now, zone, missedAfter)`**: `label` is the name and the dose, like `"Ibuprom 200 mg"`; `time` is `scheduledAt` as a local time in `zone`; `status` comes from `doseStatus`.
4. **`DoseRepository.todayDoses()`**: observe `dao.observeBetween(...)` for today's range in the repository's `zone`, and map each list of rows to a list of `Dose`, using `clock.instant()` as "now".
5. **`DoseRepository.pendingCount()`**: the number of `PENDING` doses today. Emit only when the number changes: a database change that doesn't change the count must not emit.
6. **`DoseRepository.take(id)`**: call `dao.markTaken(id, clock.instant())`. It returns the number of changed rows: 1 means `Taken`, 0 means the dose was already taken, so return `AlreadyTaken`. Don't change any list yourself; the DAO's `Flow` emits the new data.

**Extra (optional):** what happens to `todayDoses()` at midnight while the screen is open? Propose (and test) a version that switches to the new day by itself.

## Background

### Room and `Flow`
Room is Android's library over SQLite. A DAO (data access object) is an interface with annotated queries, and Room generates the code. A query that returns `Flow<List<T>>` is observable: Room runs it once, and runs it again and emits the new result every time one of the tables it reads changes. The UI then never asks "is there new data?"; it just collects the flow.

Read more: [Save data in a local database using Room](https://developer.android.com/training/data-storage/room), [Write asynchronous DAO queries (Flow)](https://developer.android.com/training/data-storage/room/async-queries)

### The database as the single source of truth
When the database is the source of truth, every write goes to the database, and every read comes from its `Flow`. After `take(id)` you don't update a list in memory; the DAO's flow emits the new rows by itself, and everything built on it (the list, the pending count) updates. There is only one copy of the data, so the screen can't show something different from what is stored.

Read more: [Data layer: source of truth](https://developer.android.com/topic/architecture/data-layer#source-of-truth)

### Mapping a flow
`map { }` on a flow changes every emitted value, here a list of rows into a list of `Dose`. `distinctUntilChanged()` drops a value equal to the previous one, so collectors aren't told about changes that don't matter to them.

```kotlin
dao.observeBetween(dayStart, dayEnd)
    .map { rows -> rows.map { it.toUi() } }
    .distinctUntilChanged()                           // only when the value really changes
```

Read more: [Asynchronous Flow: intermediate operators](https://kotlinlang.org/docs/coroutines-flow.html#intermediate-flow-operators)

### Days, time zones and clock changes
A database usually stores moments as `Instant` (a point on the UTC time line). "Today" depends on the time zone: 23:30 UTC on 31 May is already 1 June in Warsaw. Compute the day in the user's zone, then turn its boundaries back into `Instant`s with `atStartOfDay(zone)`. Not every day has 24 hours: on the day the clocks go forward (in Poland, the last Sunday of March) a day has 23 hours, and in October 25. That is why "start of tomorrow" must come from the date plus one day, not from "start of today plus 24 hours".

```kotlin
val zone = ZoneId.of("Europe/Warsaw")
val today: LocalDate = LocalDate.now(clock.withZone(zone))
val dayStart: Instant = today.atStartOfDay(zone).toInstant()
val dayEnd: Instant = today.plusDays(1).atStartOfDay(zone).toInstant()

instant.atZone(zone).toLocalTime()                    // 08:00
Duration.between(plannedAt, now) > Duration.ofMinutes(30)
```

Read more: [Java: LocalDate.atStartOfDay(ZoneId)](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/LocalDate.html#atStartOfDay(java.time.ZoneId)), [Java: ZonedDateTime](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/ZonedDateTime.html)

### Atomic updates
"Mark as taken unless it is already taken" must be one database operation: `UPDATE doses SET takenAt = :at WHERE id = :id AND takenAt IS NULL`. Room returns the number of changed rows: 0 means the condition didn't match, because the dose was already taken. Reading first and then writing would leave a gap in which two taps could both succeed.

```kotlin
val changed: Int = dao.markDone(id, clock.instant())  // number of updated rows
if (changed == 0) { /* someone did it already */ }
```

Read more: [Room: convenience @Update methods](https://developer.android.com/training/data-storage/room/accessing-data#convenience-update), [Room: @Query methods](https://developer.android.com/training/data-storage/room/accessing-data#query)
