package katas.ex11

import katas.ex11.Intent.*
import kotlin.test.Test
import kotlin.test.assertEquals

class BookingReducerTest {
    private val doctors = listOf(Doctor("d1", "dr Nowak"), Doctor("d2", "dr Kowalska"))

    /** A typical state in step PICK_SLOT: doctor d1 is selected and its slots are loaded. */
    private val pickingSlot = BookingState(step = Step.PICK_SLOT, doctors = doctors, selectedDoctorId = "d1", slots = listOf("10:00", "11:00"))

    @Test fun `LoadDoctors starts loading and clears the old error`() {
        assertEquals(Next(BookingState(isLoading = true), listOf(Effect.FetchDoctors)), reduce(BookingState(error = "x"), LoadDoctors))
    }

    @Test fun `DoctorsLoaded and LoadFailed end loading`() {
        assertEquals(Next(BookingState(doctors = doctors)), reduce(BookingState(isLoading = true), DoctorsLoaded(doctors)))
        assertEquals(Next(BookingState(error = "offline")), reduce(BookingState(isLoading = true), LoadFailed("offline")))
    }

    @Test fun `SelectDoctor fetches the slots and clears the previous slots and selection`() {
        val next = reduce(pickingSlot.copy(selectedSlot = "10:00"), SelectDoctor("d2"))

        assertEquals(
            Next(BookingState(step = Step.PICK_SLOT, doctors = doctors, selectedDoctorId = "d2", isLoading = true), listOf(Effect.FetchSlots("d2"))),
            next,
        )
    }

    @Test fun `slots that arrive late for another doctor are ignored`() {
        // d2 is selected now; the slots of d1 come from an older request.
        val state = pickingSlot.copy(selectedDoctorId = "d2", slots = emptyList(), isLoading = true)

        assertEquals(Next(state), reduce(state, SlotsLoaded("d1", listOf("09:00"))))
        assertEquals(listOf("12:00"), reduce(state, SlotsLoaded("d2", listOf("12:00"))).state.slots)
    }

    @Test fun `only a slot from the list can be selected`() {
        assertEquals("11:00", reduce(pickingSlot, SelectSlot("11:00")).state.selectedSlot)
        assertEquals(Next(pickingSlot), reduce(pickingSlot, SelectSlot("23:00")))
    }

    @Test fun `Confirm books once and only when a slot is selected`() {
        val ready = pickingSlot.copy(selectedSlot = "10:00")

        val first = reduce(ready, Confirm)

        assertEquals(Next(ready.copy(isSubmitting = true), listOf(Effect.Book("d1", "10:00"))), first)
        assertEquals(Next(first.state), reduce(first.state, Confirm), "a double click must not book twice")
        assertEquals(Next(pickingSlot), reduce(pickingSlot, Confirm), "no slot is selected")
    }

    @Test fun `Booked shows the confirmation and BookingFailed shows the error`() {
        val submitting = pickingSlot.copy(selectedSlot = "10:00", isSubmitting = true)

        assertEquals(Next(submitting.copy(isSubmitting = false), listOf(Effect.ShowConfirmation("WAW-1"))), reduce(submitting, Booked("WAW-1")))
        assertEquals(Next(submitting.copy(isSubmitting = false, error = "taken")), reduce(submitting, BookingFailed("taken")))
    }

    @Test fun `nothing changes the selection while the booking is being sent`() {
        val submitting = pickingSlot.copy(selectedSlot = "10:00", isSubmitting = true)

        assertEquals(Next(submitting), reduce(submitting, SelectSlot("11:00")))
        assertEquals(Next(submitting), reduce(submitting, SelectDoctor("d2")))
        assertEquals(Next(submitting), reduce(submitting, Back))
    }

    @Test fun `Back goes from picking a slot to picking a doctor, and from there closes the screen`() {
        assertEquals(Next(BookingState(doctors = doctors)), reduce(pickingSlot.copy(selectedSlot = "10:00"), Back))
        assertEquals(Next(BookingState(), listOf(Effect.Close)), reduce(BookingState(), Back))
    }
}
