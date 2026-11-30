package katas.ex07

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Step 1: normalizeQuery alone. Make these pass before the tests in FlowsTest.
class StepsTest {
    @Test fun `spaces at the start and end are removed`() = assertEquals("apap", normalizeQuery("  apap "))
    @Test fun `a query of 2 characters is long enough`() = assertEquals("ib", normalizeQuery("ib"))
    @Test fun `a query of 1 character is too short`() = assertNull(normalizeQuery("a"))
    @Test fun `a query of only spaces is too short`() = assertNull(normalizeQuery("   "))
    @Test fun `spaces around a single character don't make it long enough`() = assertNull(normalizeQuery(" a "))
}
