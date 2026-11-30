package katas.ex09

import app.cash.turbine.test
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class VitalsMonitorTest {

    // Always create the monitor with vitalsMonitor(): mutationTest uses it to swap in the buggy copies.
    private val monitor = vitalsMonitor()

    // Two examples to start with. Add your tests below.

    @Test fun `no alerts for normal readings`() = runTest {
        monitor.alerts(flowOf(70, 80, 90)).test {
            awaitComplete() // the flow ends without emitting any alert
        }
    }

    @Test fun `the average of a single reading is that reading`() = runTest {
        assertEquals(listOf(70), monitor.averages(flowOf(70)).toList())
    }
}
