package katas.ex26

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test

@RunWith(AndroidJUnit4::class)
class ClaimFormTest {
    // Draws composables without an Activity; Robolectric runs it on the JVM.
    @get:Rule val compose = createComposeRule()

    // An example to start with. Add the tests listed in the README below it.

    @Test fun `submit is disabled on an empty form`() {
        compose.setContent { ClaimForm(onSubmit = {}) }
        compose.onNodeWithText("Submit claim").assertIsNotEnabled()
    }
}
