package katas.ex15

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Records every request and answers "visit-1". [fail] makes it throw IOException("No network"),
 * and [gate] keeps the request running until the test completes it.
 */
class FakeVisitApi : VisitApi {
    val requests = mutableListOf<VisitRequest>()
    var gate: CompletableDeferred<Unit>? = null
    var fail = false
    override suspend fun requestVisit(request: VisitRequest): String {
        requests += request
        gate?.await()
        if (fail) throw IOException("No network")
        return "visit-1"
    }
}

class VisitFormViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val api = FakeVisitApi()

    // The saved state, with the navigation argument already in it. A new ViewModel with the same handle = after process death.
    private val handle = SavedStateHandle(mapOf("doctorId" to "dr-7"))

    private fun vm() = VisitFormViewModel(handle, api)

    // Step 1

    @Test fun `doctorId comes from the navigation argument and is required`() {
        assertFailsWith<IllegalStateException> { VisitFormViewModel(SavedStateHandle(), api) }
        assertEquals("dr-7", vm().doctorId)
    }

    // Step 3

    @Test fun `invalid fields show errors and valid fields allow submit`() = runTest {
        val vm = vm()
        vm.onSymptomsChange("ache")          // shorter than 10 characters
        vm.onSinceDaysChange(400)            // above 365
        runCurrent()
        with(vm.state.value) {
            assertTrue(symptomsError); assertTrue(sinceDaysError); assertFalse(canSubmit)
        }

        vm.onSymptomsChange("  headache since morning  ")
        vm.onSinceDaysChange(365)            // the upper limit is still valid
        runCurrent()
        with(vm.state.value) {
            assertFalse(symptomsError); assertFalse(sinceDaysError); assertTrue(canSubmit)
        }
    }

    @Test fun `an empty form shows no errors yet`() = runTest {
        val state = vm().state.value
        assertFalse(state.symptomsError); assertFalse(state.sinceDaysError); assertFalse(state.canSubmit)
    }

    // Steps 2 and 4

    @Test fun `the filled-in form comes back after process death`() = runTest {
        val first = vm()
        first.onSymptomsChange("cough and fever")
        first.onSinceDaysChange(3)
        first.onUrgentChange(true)
        runCurrent()

        val restored = VisitFormViewModel(handle, api) // a new process, the same saved state
        runCurrent()

        with(restored.state.value) {
            assertEquals("cough and fever", symptoms)
            assertEquals(3, sinceDays)
            assertTrue(urgent)
            assertTrue(canSubmit)
        }
    }

    @Test fun `a running submit is not restored after process death`() = runTest {
        val vm = vm()
        vm.onSymptomsChange("cough and fever"); vm.onSinceDaysChange(3)
        api.gate = CompletableDeferred() // the request never finishes
        vm.submit()
        runCurrent()
        assertTrue(vm.state.value.isSubmitting)

        val afterDeath = VisitFormViewModel(handle, api)
        runCurrent()

        assertFalse(afterDeath.state.value.isSubmitting)
        assertTrue(afterDeath.state.value.canSubmit)
    }

    // Step 5

    @Test fun `submit sends one trimmed request, clears the form and sends Submitted`() = runTest {
        val vm = vm()
        vm.onSymptomsChange("  cough and fever "); vm.onSinceDaysChange(3)

        vm.events.test {
            vm.submit(); vm.submit() // a double tap
            assertEquals(VisitEvent.Submitted("visit-1"), awaitItem())
        }

        assertEquals(listOf(VisitRequest("dr-7", "cough and fever", 3, false)), api.requests)
        advanceUntilIdle()
        assertEquals("", vm.state.value.symptoms)
        assertEquals(null, handle.get<Int>("sinceDays"), "the field should be cleared in the handle too")
    }

    @Test fun `a failed submit keeps the form and sends Error`() = runTest {
        api.fail = true
        val vm = vm()
        vm.onSymptomsChange("cough and fever"); vm.onSinceDaysChange(3)

        vm.events.test {
            vm.submit()
            assertEquals(VisitEvent.Error("No network"), awaitItem())
        }

        advanceUntilIdle()
        assertEquals("cough and fever", vm.state.value.symptoms)
        assertFalse(vm.state.value.isSubmitting)
    }

    @Test fun `an invalid form is not submitted`() = runTest {
        val vm = vm()
        vm.onSymptomsChange("short")

        vm.submit()
        advanceUntilIdle()

        assertTrue(api.requests.isEmpty())
    }
}
