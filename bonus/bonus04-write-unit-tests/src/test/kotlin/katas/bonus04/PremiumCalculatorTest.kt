package katas.bonus04

import kotlin.test.Test
import kotlin.test.assertEquals

class PremiumCalculatorTest {

    // Always use premiumCalculator(): mutationTest makes it return the buggy copies.
    private val calculator = premiumCalculator()

    // An example: one rule, the expected value computed by hand in the comment.
    @Test fun `basic plan for a 30 year old costs the base price`() {
        // 50 zł × 1.0 = 50.00 zł
        assertEquals(50_00, calculator.quote(Plan.BASIC, Applicant(age = 30)))
    }

    // TODO: add tests until mutationTest shows 13/13
}
