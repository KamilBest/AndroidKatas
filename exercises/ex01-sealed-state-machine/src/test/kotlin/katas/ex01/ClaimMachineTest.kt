package katas.ex01

import katas.ex01.ClaimEvent.*
import katas.ex01.ClaimState.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ClaimMachineTest {

    /** Checks that [event] in state [from] gives `Moved(expected)`. */
    private fun movesTo(from: ClaimState, event: ClaimEvent, expected: ClaimState) =
        assertEquals(Transition.Moved(expected), ClaimMachine.reduce(from, event), "$from + $event")

    /** Checks that [event] in state [from] gives `Ignored`, with any reason. */
    private fun ignores(from: ClaimState, event: ClaimEvent) =
        assertIs<Transition.Ignored>(ClaimMachine.reduce(from, event), "$from + $event should be ignored")

    // Step 1: reduce

    @Test fun `a claim goes from draft to paid`() {
        movesTo(Draft, Submit, Submitted)
        movesTo(Submitted, AssignReviewer("ania"), UnderReview("ania"))
        movesTo(UnderReview("ania"), Approve(15_000), Approved(15_000))
        movesTo(Approved(15_000), Pay, Paid)
    }

    @Test fun `asking for more info keeps the same reviewer`() {
        movesTo(UnderReview("ania"), RequestInfo("Invoice scan?"), NeedsInfo("ania", "Invoice scan?"))
        movesTo(NeedsInfo("ania", "Invoice scan?"), ProvideInfo("attached"), UnderReview("ania"))
    }

    @Test fun `a reviewer can reject a claim with a reason`() {
        movesTo(UnderReview("ania"), Reject("No policy"), Rejected("No policy"))
    }

    @Test fun `approve without a positive amount and reject without a reason are ignored`() {
        ignores(UnderReview("ania"), Approve(0))
        ignores(UnderReview("ania"), Approve(-100))
        ignores(UnderReview("ania"), Reject("   ")) // blank, only spaces
    }

    @Test fun `events that are not allowed in a state are ignored`() {
        ignores(Draft, Pay)
        ignores(Draft, Approve(100))
        ignores(Submitted, Submit)
        ignores(Submitted, Approve(100))
        ignores(NeedsInfo("a", "q"), Approve(100))
        ignores(Approved(100), Reject("too late"))
        ignores(UnderReview("ania"), Pay)
    }

    // Steps 1 and 2: final states

    @Test fun `only rejected and paid are terminal, and they ignore every event`() {
        val everyEvent = listOf(Submit, AssignReviewer("x"), RequestInfo("q"), ProvideInfo("a"), Approve(1), Reject("r"), Pay)
        for (terminal in listOf(Rejected("r"), Paid)) {
            assertTrue(terminal.isTerminal)
            everyEvent.forEach { ignores(terminal, it) }
        }
        listOf(Draft, Submitted, UnderReview("a"), NeedsInfo("a", "q"), Approved(1)).forEach { assertFalse(it.isTerminal, "$it") }
    }

    // Step 3: replay

    @Test fun `replay applies the events in order and skips the ignored ones`() {
        val events = listOf(
            Pay,                    // ignored in Draft
            Submit,                 // Submitted
            Submit,                 // ignored
            AssignReviewer("ola"),  // UnderReview("ola")
            RequestInfo("?"),       // NeedsInfo("ola", "?")
            Approve(5),             // ignored while waiting for info
            ProvideInfo("!"),       // UnderReview("ola")
            Approve(500),           // Approved(500)
            Pay,                    // Paid
            Reject("x"),            // ignored, Paid is final
        )
        assertEquals(Paid, ClaimMachine.replay(events))
    }

    @Test fun `replay of no events stays in draft`() {
        assertEquals(Draft, ClaimMachine.replay(emptyList()))
    }
}
