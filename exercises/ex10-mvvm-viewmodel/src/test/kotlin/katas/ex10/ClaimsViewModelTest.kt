package katas.ex10

import app.cash.turbine.test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A repository the test controls: [claims] is what observeClaims() emits, [failRefresh] makes refresh() throw,
 * and [nextRefresh] is a gate: refresh() waits until the test completes it.
 */
class FakeClaimsRepository : ClaimsRepository {
    val claims = MutableStateFlow<List<Claim>>(emptyList())
    var nextRefresh: CompletableDeferred<Unit>? = null
    var failRefresh = false
    var refreshCalls = 0
    override fun observeClaims() = claims
    override suspend fun refresh() {
        refreshCalls++
        nextRefresh?.await()
        if (failRefresh) throw IOException("offline")
    }
}

class ClaimsViewModelTest {
    // viewModelScope runs on Dispatchers.Main; this rule replaces it with a test dispatcher.
    @get:Rule val mainRule = MainDispatcherRule()

    private val repo = FakeClaimsRepository()
    private val open = Claim("1", "Visit", 150_00, ClaimStatus.OPEN)
    private val paid = Claim("2", "Drugs", 1234_50, ClaimStatus.PAID)

    // Step 1

    @Test fun `on start it shows loading, then the claims mapped to ClaimUi`() = runTest {
        val gate = CompletableDeferred<Unit>().also { repo.nextRefresh = it }
        val vm = ClaimsViewModel(repo)
        runCurrent()
        assertTrue(vm.state.value.isLoading, "the first refresh is still running")

        repo.claims.value = listOf(open, paid)
        gate.complete(Unit) // the refresh ends
        advanceUntilIdle()

        val state = vm.state.value
        assertFalse(state.isLoading)
        assertEquals(listOf(ClaimUi("1", "Visit", "150,00 zł", false), ClaimUi("2", "Drugs", "1234,50 zł", true)), state.claims)
        assertEquals(1, repo.refreshCalls)
    }

    // Steps 2 and 3

    @Test fun `a failed refresh with no data shows a full-screen error, and retry clears it`() = runTest {
        repo.failRefresh = true
        val vm = ClaimsViewModel(repo)
        advanceUntilIdle()
        assertEquals("No connection", vm.state.value.error)
        assertFalse(vm.state.value.isLoading)

        repo.failRefresh = false
        repo.claims.value = listOf(open)
        vm.onRetry()
        advanceUntilIdle()

        assertNull(vm.state.value.error)
        assertEquals(2, repo.refreshCalls)
    }

    @Test fun `a failed refresh with data shows a snackbar and keeps the data`() = runTest {
        repo.claims.value = listOf(open)
        val vm = ClaimsViewModel(repo)
        advanceUntilIdle()
        repo.failRefresh = true

        vm.events.test {
            vm.onRefresh()
            assertEquals(ClaimsEvent.ShowSnackbar("Could not refresh"), awaitItem())
        }

        assertNull(vm.state.value.error)
        assertEquals(1, vm.state.value.claims.size)
        assertFalse(vm.state.value.isRefreshing)
    }

    @Test fun `isRefreshing is true only while pull-to-refresh runs`() = runTest {
        repo.claims.value = listOf(open)
        val vm = ClaimsViewModel(repo)
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>().also { repo.nextRefresh = it }

        vm.onRefresh()
        runCurrent()
        assertTrue(vm.state.value.isRefreshing)
        assertFalse(vm.state.value.isLoading, "pull-to-refresh is not the first load")

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.state.value.isRefreshing)
    }

    // Step 4

    @Test fun `a click sent while nobody collects is delivered once`() = runTest {
        val vm = ClaimsViewModel(repo)

        vm.onClaimClicked("7")                       // nobody collects yet (e.g. during a rotation)

        assertEquals(ClaimsEvent.OpenDetails("7"), vm.events.first())
        vm.events.test { expectNoEvents() }          // a new collector doesn't get it again
    }
}
