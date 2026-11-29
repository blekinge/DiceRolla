package dk.blekinge.dicerolla

import android.os.Build
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Compose port of the View based MainActivityTest from DiceRolla_master. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  /** Shows the app in the test activity, the way MainActivity does. */
  private fun showApp() {
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
      // Same edge to edge setup as MainActivity, so the test activity has the
      // system bars laid over it as well and the inset handling is exercised.
      composeTestRule.activity.enableEdgeToEdge()
      composeTestRule.activity.setContent { DiceApp() }
    }
  }

  /** Presses the system back button. */
  private fun pressBack() {
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
      composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
  }

  /** Types [pool] into the dice pool field and rolls. */
  private fun roll(pool: Int) {
    composeTestRule.onNodeWithTag(DICE_POOL_FIELD_TAG).performTextClearance()
    composeTestRule.onNodeWithTag(DICE_POOL_FIELD_TAG).performTextInput(pool.toString())
    composeTestRule.onNodeWithText("Roll").performClick()
  }

  private fun rollThirtyThree() = roll(33)

  /** The rolls recorded in the log, oldest first. */
  private fun loggedRolls(): List<String> =
    logText()
      .lineSequence()
      .filter { it.startsWith("Roll ") || it.startsWith("Reroll ") || it.startsWith("Roll on ") }
      .toList()

  /** True when [entry] has been written to the log. */
  private fun hasLogEntry(entry: String) = logText().lineSequence().any { it.contains(entry) }

  @Test
  fun ensureFirstPageIsVisible() {
    showApp()

    composeTestRule.onNodeWithText("D6").assertIsDisplayed()
  }

  @Test
  fun dicePoolFieldHasFocusOnLaunch() {
    showApp()

    // The View version auto focused the number EditText, so the numeric
    // keyboard was ready as soon as the app started. The pool field must
    // take focus the same way, otherwise it can only be reached by tapping.
    composeTestRule.onNodeWithTag(DICE_POOL_FIELD_TAG).assertIsFocused()
  }

  @Test
  fun clickTest() {
    showApp()

    rollThirtyThree()

    composeTestRule
      .onNode(hasText("Dice pool: 33, selected dice: 0", substring = true))
      .assertIsDisplayed()
  }

  @Test
  fun rerollTest() {
    showApp()

    rollThirtyThree()

    composeTestRule
      .onNode(hasText("Dice pool: 33, selected dice: 0", substring = true))
      .assertIsDisplayed()

    // Select the R1 die, then reroll it. Fails if the button is disabled,
    // mirroring the isClickable() check of the View test.
    composeTestRule.onNodeWithContentDescription("1").performClick()
    composeTestRule.onNodeWithText("Reroll selected").performClick()

    composeTestRule
      .onNode(
        hasText("Dice pool:", substring = true) and hasText(", selected dice: 0", substring = true),
      )
      .assertIsDisplayed()
  }

  @Test
  fun logReportsTheOutcomeOfTheRoll() {
    showApp()

    rollThirtyThree()

    // The log entry is written when the roll settles, two seconds after it.
    composeTestRule.waitUntil(timeoutMillis = 10_000) { logText().contains("Roll 33d6:") }

    // The logged dice are the result of the roll, so they must add up to the
    // pool that was rolled, not the empty totals from before the roll.
    val loggedDice = Regex("=(\\d+)").findAll(logText()).sumOf { it.groupValues[1].toInt() }
    assertEquals(33, loggedDice)
  }

  @Test
  fun backUndoesTheLastReroll() {
    showApp()

    composeTestRule.onNodeWithTag(DICE_POOL_FIELD_TAG).performTextClearance()
    composeTestRule.onNodeWithTag(DICE_POOL_FIELD_TAG).performTextInput("25")
    composeTestRule.onNodeWithText("Roll").performClick()

    // Wait for the first roll to settle and be logged: the reroll below is the
    // only entry that back is supposed to take away again.
    composeTestRule.waitUntil(timeoutMillis = 10_000) { hasLogEntry("Roll 25d6:") }
    val firstRoll = loggedRolls().single()

    // Select the 1s and reroll them.
    composeTestRule.onNodeWithContentDescription("1").performClick()
    composeTestRule.onNodeWithText("Reroll selected").performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000) { loggedRolls().size == 2 }
    val reroll = loggedRolls()[1]

    // Back undoes the reroll: the reroll is gone from the log and the dice are
    // the first roll's again.
    pressBack()
    assertEquals(listOf(firstRoll), loggedRolls())
    composeTestRule
      .onNode(hasText("Dice pool: 25, selected dice: 0", substring = true))
      .assertIsDisplayed()

    // Selecting the 1s and rerolling again replays the same part of the random
    // stream, which is the whole point of the circular list: an undone roll
    // gives exactly the dice it gave the first time.
    composeTestRule.onNodeWithContentDescription("1").performClick()
    composeTestRule.onNodeWithText("Reroll selected").performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000) { loggedRolls().size == 2 }
    assertEquals(reroll, loggedRolls()[1])
  }

  /**
   * Some phones navigate with on-screen buttons (back / home / recents) in a strip along the bottom
   * of the screen. The app draws edge to edge, so that strip is its own background: nothing the
   * user needs may end up under the buttons.
   */
  @Test
  fun resultsStayClearOfTheOnScreenNavigationButtons() {
    showApp()
    // A pool this big makes one roll's log entry far longer than the log box,
    // so the test is looking at a full screen of content rather than a short log.
    roll(400)
    composeTestRule.waitUntil(timeoutMillis = 30_000) { hasLogEntry("Roll 400d6:") }

    // The navigation buttons are not part of the Compose layout, so their
    // position is read from the window and converted to the dp the layout
    // reports its own bounds in.
    var navigationBar = 0
    var screenHeight = 0
    var density = 1f
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
      val activity = composeTestRule.activity
      val content = activity.findViewById<ViewGroup>(android.R.id.content)
      val windowManager = activity.getSystemService(WindowManager::class.java)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        navigationBar =
          content.rootWindowInsets?.getInsets(WindowInsets.Type.navigationBars())?.bottom ?: 0
        screenHeight = windowManager.currentWindowMetrics.bounds.height()
      } else {
        // Below API 30 there is no WindowInsets.Type or currentWindowMetrics;
        // the legacy insets and real display size report the same geometry.
        @Suppress("DEPRECATION")
        navigationBar = content.rootWindowInsets?.systemWindowInsetBottom ?: 0
        @Suppress("DEPRECATION")
        screenHeight =
          android.graphics.Point().let { p ->
            windowManager.defaultDisplay.getRealSize(p)
            p.y
          }
      }
      density = activity.resources.displayMetrics.density
    }
    assertTrue("no navigation bar to test against", navigationBar > 0)
    val keepOut = ((screenHeight - navigationBar) / density).dp

    for (control in listOf("Reroll selected", "Roll on with selected", "Roll Again")) {
      assertStaysAbove(
        composeTestRule.onNodeWithText(control),
        control,
        keepOut,
      )
    }
    // The rolling log is the tall part of the screen, so it is the one that
    // would overflow onto the navigation buttons if the insets were wrong.
    // A big pool fills the log box right up to its allotted space.
    assertStaysAbove(composeTestRule.onNodeWithTag(LOG_TEXT_TAG), "the rolling log", keepOut)
  }

  /** Fails when the node is drawn at or below the given distance from the top. */
  private fun assertStaysAbove(
    node: SemanticsNodeInteraction,
    label: String,
    keepOut: Dp,
  ) {
    val bottom = node.getBoundsInRoot().bottom
    assertTrue("$label sits under the navigation buttons ($bottom >= $keepOut)", bottom < keepOut)
  }

  /** Text of the rolling log, empty while nothing has been logged yet. */
  private fun logText(): String =
    composeTestRule.onAllNodes(hasTestTag(LOG_TEXT_TAG)).fetchSemanticsNodes().joinToString(
      separator = "\n",
    ) {
      it.config[SemanticsProperties.Text].joinToString()
    }
}
