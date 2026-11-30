package katas.ex08

import app.cash.turbine.test
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HotFlowsTest {

    // Step 1: SessionEvents

    @Test fun `session events go to every current collector, and later collectors get no old events`() = runTest {
        val bus = SessionEvents()
        bus.publish(SessionEvent.PolicyUpdated("old")) // nobody is collecting yet, so nobody gets it
        val a = mutableListOf<SessionEvent>()
        val b = mutableListOf<SessionEvent>()
        // UnconfinedTestDispatcher starts the collectors right away, so they are collecting before the next publish.
        val jobA = launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.collect { a += it } }
        val jobB = launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.collect { b += it } }

        assertTrue(bus.publish(SessionEvent.SessionExpired))

        assertEquals(listOf<SessionEvent>(SessionEvent.SessionExpired), a)
        assertEquals(a, b)
        jobA.cancel(); jobB.cancel()
    }

    @Test fun `publish keeps 16 events for a slow collector and drops the oldest when full`() = runTest {
        val bus = SessionEvents()
        val received = mutableListOf<SessionEvent>()
        // The collector needs 1 s per event, so the events pile up in the buffer.
        val job = launch { bus.events.collect { delay(1_000); received += it } }
        runCurrent()

        repeat(20) { assertTrue(bus.publish(SessionEvent.PolicyUpdated("p$it")), "publish #$it was rejected") }
        advanceTimeBy(60_000)

        // The collector hadn't taken any event when the 20 arrived: the 16 newest stay (p4..p19), p0..p3 are dropped.
        assertEquals<List<SessionEvent>>((4..19).map { SessionEvent.PolicyUpdated("p$it") }, received)
        job.cancel()
    }

    // Step 2: DownloadQueue

    @Test fun `each download job goes to exactly one worker`() = runTest {
        val queue = DownloadQueue()
        val byWorker = List(3) { mutableListOf<String>() }
        val workers = byWorker.map { sink -> launch { queue.jobs.collect { delay(100); sink += it } } }

        repeat(9) { queue.enqueue("f$it") }
        advanceTimeBy(1_000)

        val all = byWorker.flatten()
        assertEquals((0 until 9).map { "f$it" }.toSet(), all.toSet())
        assertEquals(9, all.size, "a job was done more than once")
        assertTrue(byWorker.all { it.isNotEmpty() }, "the work should be spread over the workers: $byWorker")
        workers.forEach { it.cancel() }
    }

    // Step 3: HeartRateHub

    @Test fun `the sensor is shared, survives a short gap and stops 2 s after the last collector`() = runTest {
        var starts = 0
        var active = false
        // Emits 60 at 0 ms, 61 at 700 ms, 62 at 1400 ms, 63 at 2100 ms, ...
        val sensor = flow { var bpm = 60; while (true) { emit(bpm++); delay(700) } }
            .onStart { starts++; active = true }
            .onCompletion { active = false }
        val hub = HeartRateHub(sensor, backgroundScope)

        hub.readings.test { assertEquals(60, awaitItem()); cancelAndIgnoreRemainingEvents() }
        hub.readings.test { assertEquals(60, awaitItem()); cancelAndIgnoreRemainingEvents() } // latest value, same upstream
        assertEquals(1, starts, "two collectors should share one sensor flow")

        advanceTimeBy(1_500)
        assertTrue(active, "the sensor should keep running during a short gap (e.g. a rotation)")
        advanceTimeBy(1_000)
        assertTrue(!active, "the sensor should stop 2 s after the last collector left")

        assertEquals(listOf(62), hub.readings.take(1).toList()) // a new collector first gets the last value before the stop
    }

    // Step 4: think before you run it. This test needs no code from you.

    @Test fun `a StateFlow collector that is slow sees only the latest value`() = runTest {
        val state = MutableStateFlow(0)
        val seen = mutableListOf<Int>()
        val job = launch { state.collect { seen += it; delay(100) } }
        runCurrent()

        (1..5).forEach { state.value = it } // five changes while the collector is busy
        advanceTimeBy(1_000)

        // Cover the next line and say what `seen` will be, and why, before you run the test.
        assertEquals(listOf(0, 5), seen)
        job.cancel()
    }
}
