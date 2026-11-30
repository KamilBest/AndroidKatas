package katas.ex12

import katas.ex12.domain.SubmitResult
import katas.ex12.domain.checkInvoiceDate
import katas.ex12.domain.reimbursableAmount
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Steps 2 and 3: the building blocks of the use case. Make these pass before UseCasesTest.
class StepsTest {
    private val today = LocalDate.of(2026, 6, 15)

    // Step 2: checkInvoiceDate
    @Test fun `an invoice from today is fine`() = assertNull(checkInvoiceDate(today, today))
    @Test fun `an invoice from tomorrow is in the future`() = assertEquals(SubmitResult.InvoiceInFuture, checkInvoiceDate(today.plusDays(1), today))
    @Test fun `an invoice exactly 90 days old is fine`() = assertNull(checkInvoiceDate(today.minusDays(90), today))
    @Test fun `an invoice 91 days old is too old`() = assertEquals(SubmitResult.InvoiceTooOld, checkInvoiceDate(today.minusDays(91), today))

    // Step 3: reimbursableAmount(amount, limit, used)
    @Test fun `the whole amount is refunded when the limit allows it`() = assertEquals(300_00, reimbursableAmount(300_00, 1_000_00, 200_00))
    @Test fun `only the rest of the limit is refunded`() = assertEquals(100_00, reimbursableAmount(300_00, 1_000_00, 900_00))
    @Test fun `nothing is refunded when the limit is used up`() = assertEquals(0, reimbursableAmount(300_00, 1_000_00, 1_000_00))
    @Test fun `the amount is never negative, even when usage is above the limit`() = assertEquals(0, reimbursableAmount(300_00, 1_000_00, 1_200_00))
}
