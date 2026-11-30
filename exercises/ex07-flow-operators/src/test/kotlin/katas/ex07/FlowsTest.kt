package katas.ex07

import app.cash.turbine.test
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Records every query and answers after 1 s. The query "boom" fails with IOException("server error"). */
class FakeDrugApi : DrugApi {
    val calls = mutableListOf<String>()
    override suspend fun search(query: String): List<String> {
        calls += query
        delay(1_000)
        if (query == "boom") throw IOException("server error")
        return listOf("$query 200mg", "$query 400mg")
    }
}

// Step 2: DrugSearch. These tests use Turbine (`test { awaitItem() }`) and virtual time (`advanceTimeBy`).
class DrugSearchTest {
    // The text in the search field. It is a MutableStateFlow, not a MutableSharedFlow: a SharedFlow without
    // subscribers drops values, and the flow behind `stateIn` starts only a moment later. A common trap in tests.
    private val queries = MutableStateFlow("")
    private val api = FakeDrugApi()

    @Test fun `fast typing makes one search for the text after the pause`() = runTest {
        DrugSearch(queries, api, backgroundScope).state.test {
            assertEquals(SearchState.Idle, awaitItem())
            queries.value = "i"; advanceTimeBy(100)
            queries.value = "ib"; advanceTimeBy(100)
            queries.value = "ibu " // typing stops here; the trailing space is trimmed
            assertEquals(SearchState.Loading, awaitItem())
            assertEquals(SearchState.Results(listOf("ibu 200mg", "ibu 400mg")), awaitItem())
            assertEquals(listOf("ibu"), api.calls)
        }
    }

    @Test fun `a query shorter than 2 characters stays idle and doesn't call the API`() = runTest {
        DrugSearch(queries, api, backgroundScope).state.test {
            assertEquals(SearchState.Idle, awaitItem())
            queries.value = "a"; advanceTimeBy(1_000)
            expectNoEvents()
            assertTrue(api.calls.isEmpty())
        }
    }

    @Test fun `a new query cancels the request that is still running`() = runTest {
        DrugSearch(queries, api, backgroundScope).state.test {
            assertEquals(SearchState.Idle, awaitItem())
            queries.value = "apap"; advanceTimeBy(301)
            assertEquals(SearchState.Loading, awaitItem())
            // While "apap" is still loading. The second Loading equals the first, so StateFlow doesn't emit it.
            queries.value = "ibuprom"
            assertEquals(SearchState.Results(listOf("ibuprom 200mg", "ibuprom 400mg")), awaitItem()) // never results for "apap"
            assertEquals(listOf("apap", "ibuprom"), api.calls)
        }
    }

    @Test fun `an error ends only that query and the next query still works`() = runTest {
        DrugSearch(queries, api, backgroundScope).state.test {
            assertEquals(SearchState.Idle, awaitItem())
            queries.value = "boom"
            assertEquals(SearchState.Loading, awaitItem())
            assertEquals(SearchState.Error("server error"), awaitItem())
            queries.value = "apap"
            assertEquals(SearchState.Loading, awaitItem())
            assertEquals(SearchState.Results(listOf("apap 200mg", "apap 400mg")), awaitItem())
        }
    }

    @Test fun `the same query after trimming is not searched again`() = runTest {
        DrugSearch(queries, api, backgroundScope).state.test {
            skipItems(1)                           // Idle
            queries.value = "apap"; skipItems(2)   // Loading, Results
            queries.value = "apap "; advanceTimeBy(2_000)
            expectNoEvents()
            assertEquals(1, api.calls.size)
        }
    }
}

// Step 3: readings
class SensorFlowTest {

    @Test fun `readings registers a listener, emits its values and unregisters when collection stops`() = runTest {
        val sensor = object : HeartRateSensor {
            val listeners = mutableListOf<HeartRateListener>()
            override fun register(listener: HeartRateListener) { listeners += listener }
            override fun unregister(listener: HeartRateListener) { listeners -= listener }
        }
        sensor.readings().test {
            assertEquals(1, sensor.listeners.size)
            sensor.listeners.single().onBpm(72)
            sensor.listeners.single().onBpm(75)
            assertEquals(72, awaitItem())
            assertEquals(75, awaitItem())
            cancelAndIgnoreRemainingEvents() // the collector stops here
        }
        assertTrue(sensor.listeners.isEmpty(), "the listener was not unregistered")
    }
}
