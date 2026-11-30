package katas.bonus05

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Checks the schedule in Europe/Warsaw. DST in 2026: on 29.03 clocks go 02:00 → 03:00,
 * on 25.10 they go 03:00 → 02:00. Expected values are either UTC Instants or local times.
 */
class DoseSchedulerTest {
    private val warsaw = ZoneId.of("Europe/Warsaw")
    private val scheduler = DoseScheduler(warsaw)
    private fun d(s: String) = LocalDate.parse(s)
    private fun t(s: String) = LocalTime.parse(s)
    private fun i(s: String) = Instant.parse(s)
    /** The doses as local date-times in Warsaw, easier to read than UTC. */
    private fun localTimes(instants: List<Instant>) = instants.map { it.atZone(warsaw).toLocalDateTime().toString() }

    @Test fun `TimesOfDay gives one dose per time, sorted, on a normal day`() {
        val plan = DosePlan.TimesOfDay(listOf(t("20:00"), t("08:00")), startDate = d("2026-01-01"))
        // In winter Warsaw is UTC+1, so 08:00 local is 07:00 UTC.
        assertEquals(listOf(i("2026-03-10T07:00:00Z"), i("2026-03-10T19:00:00Z")), scheduler.dosesBetween(plan, d("2026-03-10"), d("2026-03-10")))
    }

    @Test fun `TimesOfDay moves a time in the DST gap to after the gap`() {
        val plan = DosePlan.TimesOfDay(listOf(t("02:30")), startDate = d("2026-01-01"))
        assertEquals(
            listOf("2026-03-28T02:30", "2026-03-29T03:30", "2026-03-30T02:30"),
            localTimes(scheduler.dosesBetween(plan, d("2026-03-28"), d("2026-03-30"))),
        )
    }

    @Test fun `TimesOfDay gives one dose for a time in the DST overlap, the earlier one`() {
        val plan = DosePlan.TimesOfDay(listOf(t("02:30")), startDate = d("2026-01-01"))
        // 02:30 summer time (UTC+2) is 00:30 UTC; the second 02:30 (UTC+1) would be 01:30 UTC.
        assertEquals(listOf(i("2026-10-25T00:30:00Z")), scheduler.dosesBetween(plan, d("2026-10-25"), d("2026-10-25")))
    }

    @Test fun `EveryNHours keeps exactly N hours between doses, so the clock time shifts across DST`() {
        val plan = DosePlan.EveryNHours(8, t("08:00"), startDate = d("2026-03-28"))
        assertEquals(
            listOf("2026-03-28T08:00", "2026-03-28T16:00", "2026-03-29T00:00", "2026-03-29T09:00", "2026-03-29T17:00"),
            localTimes(scheduler.dosesBetween(plan, d("2026-03-28"), d("2026-03-29"))),
        )
        val doses = scheduler.dosesBetween(plan, d("2026-03-28"), d("2026-03-29"))
        doses.zipWithNext().forEach { (a, b) -> assertEquals(Duration.ofHours(8), Duration.between(a, b)) }
    }

    @Test fun `EveryNHours counts from the start date also when the range starts later`() {
        val plan = DosePlan.EveryNHours(12, t("09:00"), startDate = d("2026-05-01"))
        assertEquals(listOf("2026-05-03T09:00", "2026-05-03T21:00"), localTimes(scheduler.dosesBetween(plan, d("2026-05-03"), d("2026-05-03"))))
    }

    @Test fun `Weekly gives doses on the chosen days only between startDate and endDate`() {
        val plan = DosePlan.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY), t("09:00"), startDate = d("2026-06-02"), endDate = d("2026-06-11"))
        assertEquals(
            listOf("2026-06-04T09:00", "2026-06-08T09:00", "2026-06-11T09:00"),
            localTimes(scheduler.dosesBetween(plan, d("2026-06-01"), d("2026-06-30"))),
        )
        assertEquals(emptyList(), scheduler.dosesBetween(plan, d("2026-07-01"), d("2026-07-31")))
    }

    @Test fun `nextDose returns the first dose strictly after now, or null after the plan ends`() {
        val plan = DosePlan.TimesOfDay(listOf(t("08:00"), t("20:00")), startDate = d("2026-01-01"))
        assertEquals(i("2026-03-10T19:00:00Z"), scheduler.nextDose(plan, i("2026-03-10T07:00:00Z")), "strictly after now")
        assertEquals(i("2026-03-11T07:00:00Z"), scheduler.nextDose(plan, i("2026-03-10T21:00:00Z")))
        val ended = plan.copy(endDate = d("2026-03-10"))
        assertNull(scheduler.nextDose(ended, i("2026-03-10T21:00:00Z")))
    }

    @Test fun `missedDoses returns today's late doses that were not taken`() {
        val plan = DosePlan.TimesOfDay(listOf(t("08:00"), t("12:00"), t("20:00")), startDate = d("2026-01-01"))
        val now = i("2026-03-10T11:30:00Z") // 12:30 local time
        assertEquals(listOf(i("2026-03-10T07:00:00Z")), scheduler.missedDoses(plan, emptySet(), now))
        assertEquals(emptyList(), scheduler.missedDoses(plan, setOf(i("2026-03-10T07:00:00Z")), now))
        // With a shorter grace period, the 12:00 dose is already late at 12:30 too.
        assertEquals(2, scheduler.missedDoses(plan, emptySet(), now, grace = Duration.ofMinutes(15)).size)
    }
}
