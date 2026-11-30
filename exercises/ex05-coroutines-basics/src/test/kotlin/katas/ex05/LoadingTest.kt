package katas.ex05

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A fake API where every call takes a fixed virtual time and can be set to fail.
 * [completed] lists the calls that finished, so a test can see which ones were cancelled.
 */
class FakeApi : InsuranceApi {
    var failClaims = false
    val failingPolicies = mutableSetOf<String>()
    var policyDelay = 100L
    val completed = mutableListOf<String>()

    override suspend fun profile(): Profile { delay(300); completed += "profile"; return Profile("Ania") }
    override suspend fun policyIds(): List<String> { delay(500); completed += "policies"; return listOf("P1") }
    override suspend fun claims(): List<String> {
        delay(200)
        if (failClaims) throw IOException("claims down")
        completed += "claims"; return listOf("C1")
    }
    override suspend fun policy(id: String): Policy {
        delay(policyDelay)
        if (id in failingPolicies) throw IOException("policy $id down")
        completed += id
        return Policy(id, "Health+")
    }
}

/** These tests use virtual time: `delay` doesn't really wait, and `currentTime` shows how much time passed. */
class LoadingTest {

    // Step 1: loadDashboard

    @Test fun `loadDashboard runs the three calls in parallel`() = runTest {
        val dashboard = Loader(FakeApi()).loadDashboard()

        assertEquals(Dashboard(Profile("Ania"), listOf("P1"), listOf("C1")), dashboard)
        assertEquals(500, currentTime, "should take as long as the slowest call (500), not the sum (1000)")
    }

    @Test fun `loadDashboard fails as soon as one call fails and cancels the others`() = runTest {
        val api = FakeApi().apply { failClaims = true }

        assertFailsWith<IOException> { Loader(api).loadDashboard() }

        assertEquals(200, currentTime, "claims fail after 200 ms, so loading should end then")
        assertTrue(api.completed.isEmpty(), "the other calls should be cancelled, but these completed: ${api.completed}")
    }

    // Step 2: loadPolicies

    @Test fun `loadPolicies keeps loading the others when one policy fails`() = runTest {
        val api = FakeApi().apply { failingPolicies += "B" }

        val result = Loader(api).loadPolicies(listOf("A", "B", "C"))

        assertEquals(Policy("A", "Health+"), result.getValue("A").getOrNull())
        assertIs<IOException>(result.getValue("B").exceptionOrNull())
        assertEquals(Policy("C", "Health+"), result.getValue("C").getOrNull())
        assertEquals(100, currentTime, "all policies should load in parallel")
    }

    // Step 3: policyOrCached

    @Test fun `policyOrCached returns the cached policy when the API is too slow`() = runTest {
        val cached = Policy("A", "cached")
        val api = FakeApi().apply { policyDelay = 5_000 }

        assertEquals(cached, Loader(api, mapOf("A" to cached)).policyOrCached("A", timeoutMs = 1_000))
        assertEquals(1_000, currentTime, "should stop waiting after the timeout")
    }

    @Test fun `policyOrCached returns null when the API is too slow and nothing is cached`() = runTest {
        val api = FakeApi().apply { policyDelay = 5_000 }

        assertNull(Loader(api).policyOrCached("X", timeoutMs = 1_000))
    }

    @Test fun `policyOrCached returns the fresh policy when the API answers in time`() = runTest {
        val cached = Policy("A", "cached")
        val api = FakeApi().apply { policyDelay = 10 }

        assertEquals("Health+", Loader(api, mapOf("A" to cached)).policyOrCached("A", 1_000)?.product)
    }
}
