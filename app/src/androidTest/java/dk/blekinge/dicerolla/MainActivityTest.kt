package dk.blekinge.dicerolla

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test

/**
 * Compose port of the View based MainActivityTest from DiceRolla_master.
 */
class MainActivityTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun rollThirtyThree() {
        composeTestRule.onNodeWithTag(DICE_POOL_FIELD_TAG)
            .performTextClearance()
        composeTestRule.onNodeWithTag(DICE_POOL_FIELD_TAG)
            .performTextInput("33")
        composeTestRule.onNodeWithText("Roll")
            .performClick()
    }

    @Test
    fun ensureFirstPageIsVisible() {
        composeTestRule.setContent { DiceApp() }

        composeTestRule.onNodeWithText("D6").assertIsDisplayed()
    }

    @Test
    fun clickTest() {
        composeTestRule.setContent { DiceApp() }

        rollThirtyThree()

        composeTestRule
            .onNode(hasText("Dice pool: 33, selected dice: 0", substring = true))
            .assertIsDisplayed()
    }

    @Test
    fun rerollTest() {
        composeTestRule.setContent { DiceApp() }

        rollThirtyThree()

        composeTestRule
            .onNode(hasText("Dice pool: 33, selected dice: 0", substring = true))
            .assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("1")
            .performClick()
        // Fails when the button is disabled, mirroring the isClickable() check of the View test.
        composeTestRule.onNodeWithText("Reroll selected")
            .performClick()

        composeTestRule
            .onNode(hasText("Dice pool: 33, selected dice: 0", substring = true))
            .assertIsDisplayed()
    }
}
