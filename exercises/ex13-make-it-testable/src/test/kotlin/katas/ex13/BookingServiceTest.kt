package katas.ex13

// GIVEN: do not change. This test describes the API of BookingService after the refactor,
// so it doesn't compile until BookingApi, Analytics and the BookingService constructor exist.

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Records every request, or throws [failWith] when it is set. */
class FakeBookingApi : BookingApi {
    val requests = mutableListOf<BookingRequest>()
    var failWith: Exception? = null
    override suspend fun reserve(request: BookingRequest) {
        failWith?.let { throw it }
        requests += request
    }
}

/** Takes 2 s (virtual time) per event, so a test can see whether booking waited for it. */
class FakeAnalytics : Analytics {
    val events = mutableListOf<Pair<String, Map<String, String>>>()
    override suspend fun track(event: String, params: Map<String, String>) {
        delay(2_000)
        events += event to params
    }
}

class BookingServiceTest {
    // Wednesday 2026-03-11, 08:00 UTC = 09:00 in Warsaw (winter time, UTC+1)
    private val clock = Clock.fixed(Instant.parse("2026-03-11T08:00:00Z"), ZoneOffset.UTC)
    private val api = FakeBookingApi()
    private val analytics = FakeAnalytics()

    // appScope is the TestScope itself: runTest waits for the fire-and-forget work and advanceUntilIdle() runs it.
    // (backgroundScope wouldn't work here: advanceUntilIdle doesn't wait for background work.)
    private fun TestScope.service() = BookingService(clock, { "abc123-def" }, api, analytics, appScope = this)

    @Test fun `a valid slot is booked with the id from the generator`() = runTest {
        val slot = LocalDateTime.parse("2026-03-11T11:00")

        val result = service().book("patient-1", slot)

        assertEquals(BookingResult.Booked("abc123-def", "WAW-ABC123"), result)
        assertEquals(listOf(BookingRequest("abc123-def", "patient-1", slot)), api.requests)
    }

    @Test fun `a slot less than 2 hours away in Warsaw time is TooLate`() = runTest {
        // Now is 09:00 in Warsaw.
        assertEquals(BookingResult.TooLate, service().book("p", LocalDateTime.parse("2026-03-11T10:59")))
        assertTrue(service().book("p", LocalDateTime.parse("2026-03-11T11:00")) is BookingResult.Booked, "exactly 2 hours is fine")
    }

    @Test fun `a weekend slot is ClinicClosed and the API is not called`() = runTest {
        assertEquals(BookingResult.ClinicClosed, service().book("p", LocalDateTime.parse("2026-03-14T10:00"))) // Saturday
        assertTrue(api.requests.isEmpty())
    }

    @Test fun `a network error gives a retryable failure`() = runTest {
        api.failWith = IOException("timeout")
        assertEquals(BookingResult.Failed(retryable = true), service().book("p", LocalDateTime.parse("2026-03-12T10:00")))
    }

    @Test fun `any other error gives a failure that is not retryable and no analytics`() = runTest {
        api.failWith = IllegalStateException("409")
        assertEquals(BookingResult.Failed(retryable = false), service().book("p", LocalDateTime.parse("2026-03-12T10:00")))
        assertTrue(analytics.events.isEmpty())
    }

    @Test fun `booking doesn't wait for analytics, which runs in the app scope`() = runTest {
        service().book("p", LocalDateTime.parse("2026-03-12T10:00"))
        assertTrue(analytics.events.isEmpty(), "booking must not wait for analytics")

        advanceUntilIdle() // now run the background work

        assertEquals(listOf("booking_created" to mapOf("id" to "abc123-def")), analytics.events)
    }
}
