package katas.ex23

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Steps 1 and 2: the page-key functions. Make these pass before PharmacyPagingSourceTest.
class StepsTest {
    @Test fun `page 1 has no previous page`() = assertNull(prevKeyFor(1))
    @Test fun `the page before page 3 is page 2`() = assertEquals(2, prevKeyFor(3))

    @Test fun `the page after a middle page is the next number`() = assertEquals(3, nextKeyFor(page = 2, totalPages = 5, itemCount = 20))
    @Test fun `the last page has no next page`() = assertNull(nextKeyFor(page = 5, totalPages = 5, itemCount = 7))
    @Test fun `an empty page ends the list, even when the API says there are more pages`() = assertNull(nextKeyFor(page = 2, totalPages = 5, itemCount = 0))
}
