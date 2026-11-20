package dk.blekinge.dicerolla

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose port of the View based MainActivityTest from DiceRolla_master.
 */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun rollThirtyThree() {
        composeTestRule.onNodeWithTag(DICE_POOL_FIELD_TAG).performTextClearance()
        composeTestRule.onNodeWithTag(DICE_POOL_FIELD_TAG).performTextInput("33")
        composeTestRule.onNodeWithText("Roll").performClick()
    }

    @Test
    fun ensureFirstPageIsVisible() {
        composeTestRule.setContent { DiceApp() }

        composeTestRule.onNodeWithText("D6").assertIsDisplayed()
    }

    @Test
    fun dicePoolFieldHasFocusOnLaunch() {
        composeTestRule.setContent { DiceApp() }

        // The View version auto focused the number EditText, so the numeric
        // keyboard was ready as soon as the app started. The pool field must
        // take focus the same way, otherwise it can only be reached by tapping.
        composeTestRule.onNodeWithTag(DICE_POOL_FIELD_TAG).assertIsFocused()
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

        // Select the R1 die, then reroll it. Fails if the button is disabled,
        // mirroring the isClickable() check of the View test.
        composeTestRule.onNodeWithContentDescription("1").performClick()
        composeTestRule.onNodeWithText("Reroll selected").performClick()

        composeTestRule
            .onNode(hasText("Dice pool:", substring = true) and hasText(", selected dice: 0", substring = true))
            .assertIsDisplayed()
    }

    @Test
    fun logReportsTheOutcomeOfTheRoll() {
        composeTestRule.setContent { DiceApp() }

        rollThirtyThree()

        // The log entry is written when the roll settles, two seconds after it.
        composeTestRule.waitUntil(timeoutMillis = 10_000) {
            logText().contains("Rolled 33 dice")
        }

        // The logged dice are the result of the roll, so they must add up to the
        // pool that was rolled, not the empty totals from before the roll.
        val loggedDice = Regex("=(\\d+)").findAll(logText()).sumOf { it.groupValues[1].toInt() }
        assertEquals(33, loggedDice)
    }

    /** Text of the rolling log, empty while nothing has been logged yet. */
    private fun logText(): String = composeTestRule
        .onAllNodes(hasText("Rolled", substring = true))
        .fetchSemanticsNodes()
        .joinToString(separator = "\n") { it.config[SemanticsProperties.Text].joinToString() }
}
