package katas.ex29

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// GIVEN: do not change
/**
 * Clicks through the screens and checks what is shown and what is on the back stack.
 * The test passes its own TestNavHostController to AppNavHost, so it can read the back stack.
 */
@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var nav: TestNavHostController

    @Before fun setUp() {
        compose.setContent {
            nav = TestNavHostController(LocalContext.current).apply { navigatorProvider.addNavigator(ComposeNavigator()) }
            AppNavHost(nav)
        }
    }

    /** How many details screens are on the back stack. */
    private fun detailEntries() = nav.currentBackStack.value.count { it.destination.hasRoute<PrescriptionDetail>() }

    @Test fun `the app starts on the prescription list`() {
        compose.onNodeWithText("Your prescriptions").assertExists()
        assertTrue(nav.currentDestination!!.hasRoute<PrescriptionList>())
    }

    @Test fun `clicking a prescription opens its details with the id from the route`() {
        compose.onNodeWithText("Prescription rx-2").performClick()
        compose.onNodeWithText("Details rx-2").assertExists()
        assertEquals("rx-2", nav.currentBackStackEntry!!.toRoute<PrescriptionDetail>().id)
    }

    @Test fun `Back returns to the list and removes the details from the back stack`() {
        compose.onNodeWithText("Prescription rx-1").performClick()
        compose.onNodeWithText("Back").performClick()
        compose.onNodeWithText("Your prescriptions").assertExists()
        assertEquals(0, detailEntries())
    }

    @Test fun `Redeem goes back to the list and the list shows the redeemed id`() {
        compose.onNodeWithText("Prescription rx-2").performClick()
        compose.onNodeWithText("Redeem").performClick()
        compose.onNodeWithText("Redeemed: rx-2").assertExists()
        assertTrue(nav.currentDestination!!.hasRoute<PrescriptionList>())
    }

    @Test fun `a double click adds the details screen to the back stack only once`() {
        compose.onNodeWithText("Prescription rx-1").performTouchInput { click(); click() }
        compose.onNodeWithText("Details rx-1").assertExists()
        assertEquals(1, detailEntries())
    }
}
