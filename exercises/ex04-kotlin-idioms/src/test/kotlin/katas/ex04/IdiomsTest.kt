package katas.ex04

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * One group of tests for each step in the README.
 *
 * This file does not compile with the starter code: steps 2, 3 and 4 change the types it uses.
 */
class IdiomsTest {

    // Step 1: Grosze

    @Test fun `adding Grosze gives the sum and equal amounts are equal`() {
        assertEquals(Grosze(1349), Grosze(1250) + Grosze(99))
    }

    @Test fun `Grosze prints as zloty with a comma and two decimal digits`() {
        assertEquals("13,49 zł", Grosze(1349).toString())
        assertEquals("0,05 zł", Grosze(5).toString())
        assertEquals("-1,50 zł", Grosze(-150).toString())
    }

    @Test fun `Grosze compare by amount`() {
        assertTrue(Grosze(5) < Grosze(7))
        assertEquals(Grosze(7), listOf(Grosze(5), Grosze(7), Grosze(1)).maxBy { it.value })
    }

    // Step 2: CountingSet

    @Test fun `CountingSet counts every add attempt, duplicates and each element of addAll included`() {
        val set: MutableSet<String> = CountingSet() // compiles only when CountingSet is a MutableSet
        set.add("a")
        set.add("a")
        set.addAll(listOf("b", "c"))

        assertEquals(setOf("a", "b", "c"), set)
        assertEquals(4, (set as CountingSet).addAttempts)
    }

    @Test fun `CountingSet keeps working like a normal set`() {
        val set: MutableSet<String> = CountingSet()
        set.addAll(listOf("a", "b", "c"))

        set.remove("a")

        assertEquals(2, set.size)
    }

    // Step 3: Box and Sink

    // This test checks types, not values: it passes as soon as it compiles.
    @Test fun `Box of String can be used as Box of Any, Sink of Any as Sink of String`() {
        val strings: Box<String> = Box("x")
        val anys: Box<Any> = strings             // needs variance on Box
        assertEquals("x", anys.value)

        val anySink: Sink<Any> = Sink()
        val stringSink: Sink<String> = anySink   // needs variance on Sink
        stringSink.put("y")
        assertEquals(listOf<Any?>("y"), anySink.received)
    }

    // Step 4: firstOfType

    @Test fun `firstOfType returns the first element of the given type or null`() {
        val items = listOf(1, "a", 2.0, "b")

        assertEquals("a", items.firstOfType<String>())
        assertEquals(2.0, items.firstOfType<Double>())
        assertNull(items.firstOfType<Long>()) // 1 is an Int, not a Long
    }

    // Step 5: PatientKey

    @Test fun `PatientKey ignores spaces and letter case`() {
        assertEquals(PatientKey("ABC"), PatientKey("ab c"))
    }

    @Test fun `equal PatientKeys have equal hash codes`() {
        assertEquals(PatientKey("ABC").hashCode(), PatientKey("ab c").hashCode())
    }

    // HashSet looks up by hashCode first, so this fails when hashCode doesn't match equals.
    @Test fun `PatientKey is found in a HashSet when written differently`() {
        val set = hashSetOf(PatientKey("440514 01359"))

        assertTrue(PatientKey("44051401359") in set)
    }

    // Step 6: Report

    @Test fun `Report computes summary on the first read and reuses it`() {
        var calls = 0
        val report = Report { calls++; "ok" }
        assertEquals(0, calls) // creating the Report doesn't compute anything

        repeat(3) { assertEquals("ok", report.summary) }

        assertEquals(1, calls)
    }
}
