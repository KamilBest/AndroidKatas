# bonus05 · Medication schedule: time zones and DST

**Difficulty:** hard · **Time:** 60–90 min · **Category:** Kotlin · time and time zones · **Type:** implement

## Goal
Write a medication schedule that is correct also on the days when the clocks change.

A medication schedule turns a plan ("at 8:00 and 20:00", "every 8 hours", "Mondays at 9:00") into exact moments in time. Twice a year this is tricky because of daylight saving time (DST):
- when the clocks go forward (in Poland on 29 March 2026, from 02:00 to 03:00), the time 02:30 doesn't exist that night: this is a **gap**,
- when the clocks go back (on 25 October 2026, from 03:00 to 02:00), the time 02:30 happens twice: this is an **overlap**.

A schedule that simply adds 24 hours to get "the same time tomorrow" also drifts by an hour after such a day. You write functions that list the doses in a date range, find the next dose and find the missed doses, correct also on those two days.

- **Code:** `src/main/kotlin/katas/bonus05/Schedule.kt`
- **Tests:** `src/test/kotlin/katas/bonus05/DoseSchedulerTest.kt`
- **Run:** `./gradlew :bonus05-medication-schedule-time:test`

## Task
Work in `DoseScheduler` in `Schedule.kt`. `DosePlan` and its three kinds are given; don't change them. The scheduler gets the patient's time zone (`zone`) in its constructor; use it for every conversion between local dates and times and `Instant`s. The tests use `Europe/Warsaw`.

Two kinds of plans work differently:
- **Wall-clock time** (`TimesOfDay`, `Weekly`): "at 8:00" means 8:00 on the patient's clock, every day, whatever the offset from UTC is that day.
- **Elapsed time** (`EveryNHours`): "every 8 hours" means exactly 8 real hours between doses, so on a DST day the clock time of the doses shifts by an hour.

1. **`dosesBetween(plan, from, to)`**: return all doses whose local date is between `from` and `to` (both included), as `Instant`s sorted from the earliest. A plan has no doses before its `startDate`, and none after its `endDate` when it has one.
   - **`TimesOfDay`**: for every day in the range, one dose at each of `times` (the list may be unsorted). A time in the gap moves forward by the length of the gap: 02:30 on 29 March becomes 03:30. A time in the overlap gives one dose, at the earlier of the two moments.
   - **`EveryNHours`**: the first dose is at `firstDose` on `startDate`; every next dose is exactly `hours` hours after the previous one, counted on the `Instant`. Return the doses that fall on local dates in the range, also when the range starts days after `startDate`.
   - **`Weekly`**: one dose at `time` on each day in the range whose day of the week is in `days`.

2. **`nextDose(plan, now)`**: return the first dose strictly after `now` (a dose exactly at `now` doesn't count), or `null` when the plan has no more doses. Look at most 8 days ahead, which covers a whole week for `Weekly`.

3. **`missedDoses(plan, taken, now, grace)`**: return the doses of today (the local date of `now` in the zone) that are already late and not taken:
   - a dose is late when `dose + grace` is before `now`,
   - a dose is taken when its `Instant` is in `taken`.

   With doses at 08:00, 12:00 and 20:00, `now` at 12:30 and the default `grace` of 60 minutes, only the 08:00 dose is missed. With `grace` of 15 minutes, 08:00 and 12:00 are missed.

The dates in the tests: 2026-03-29 (clocks go forward, 02:00 → 03:00) and 2026-10-25 (clocks go back, 03:00 → 02:00).

**Extra (optional):** add tests for `America/New_York`, which changes the clocks on other dates, and check that nothing in your code depends on Poland.

## Background

### Types of time in `java.time`
- **`Instant`**: one point on the timeline, the same everywhere in the world (stored as seconds since 1970 in UTC). Use it to store when a dose happens and to measure real durations.
- **`LocalDate`, `LocalTime`, `LocalDateTime`**: a date and time "as written on paper", without a time zone. "8:00" means a different `Instant` in Warsaw and in Tokyo.
- **`ZoneId`**: a time zone with all its rules, including DST, for example `Europe/Warsaw`.
- **`ZonedDateTime`**: a local date and time in a given zone. It connects the two worlds: `ZonedDateTime.of(date, time, zone).toInstant()` and `instant.atZone(zone).toLocalDate()`.

Read more: [java.time package summary](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/package-summary.html), [Date-time tutorial (Oracle)](https://docs.oracle.com/javase/tutorial/datetime/iso/index.html)

### Gaps and overlaps
For most local times there is exactly one `Instant`. In a gap there is none, and in an overlap there are two. `ZonedDateTime.of(date, time, zone)` solves both on its own:
- in a gap it moves the time forward by the length of the gap (02:30 → 03:30),
- in an overlap it picks the earlier offset (the first 02:30, still in summer time). `withLaterOffsetAtOverlap()` gives the second one.

```kotlin
val zone = ZoneId.of("Europe/Berlin")   // the same DST dates as Poland

ZonedDateTime.of(LocalDate.of(2026, 3, 29), LocalTime.of(2, 15), zone)
// 2026-03-29T03:15+02:00: moved after the gap

val first = ZonedDateTime.of(LocalDate.of(2026, 10, 25), LocalTime.of(2, 15), zone)
// 2026-10-25T02:15+02:00: the earlier of the two
first.withLaterOffsetAtOverlap()
// 2026-10-25T02:15+01:00: one hour later on the timeline
```

Read more: [ZonedDateTime: gaps and overlaps (Java docs)](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/ZonedDateTime.html)

### Wall-clock time vs elapsed time
For "at 8:00 every day", build a new `ZonedDateTime` for each date: `ZonedDateTime.of(date, 8:00, zone)`. Never add 24 hours to the previous dose: a DST day has 23 or 25 hours, so after that day the dose would be at 7:00 or 9:00.

For "every 8 hours", work on `Instant`s: `instant.plus(Duration.ofHours(8))`. The real distance stays 8 hours, and the clock time shifts by an hour across a DST change, which is correct for such a plan.

```kotlin
val start = ZonedDateTime.of(LocalDate.of(2026, 3, 28), LocalTime.of(22, 0), zone).toInstant()
start.plus(Duration.ofHours(6)).atZone(zone).toLocalTime()   // 05:00, not 04:00: the night was 1 h shorter
```

### Moving through days and filtering
Go through the days of a range with `LocalDate.plusDays(1)`. `generateSequence` with `takeWhile` creates the list of days, and the same works for doses of `EveryNHours`: generate `Instant`s from the first dose, skip the ones before the range, and stop after the range.

```kotlin
val days = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList()
date.dayOfWeek                     // DayOfWeek.SATURDAY
instant.isBefore(other)            // also isAfter, compareTo
```

Read more: [Sequences](https://kotlinlang.org/docs/sequences.html), [Duration (Java docs)](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/Duration.html)
