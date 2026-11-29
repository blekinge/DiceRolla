package dk.blekinge.dicerolla

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class DiceViewModelTest {

    @Test
    fun typedPoolKeepsOnlyDigits() {
        val viewModel = DiceViewModel()

        // Whatever the keyboard sends, only digits survive: no signs, separators
        // or other characters, so the pool stays a positive integer.
        listOf("-12", "1-2", "1,5", ".7", "1e3", "3 4", "12a").forEach { typed ->
            viewModel.dicePoolText = typed
            assertThat(viewModel.dicePoolText).isEqualTo(typed.filter { it.isDigit() })
        }
    }

    @Test
    fun poolTextDrivesThePoolSize() {
        val viewModel = DiceViewModel()

        viewModel.dicePoolText = "33"
        assertThat(viewModel.dicePool).isEqualTo(33)

        // Empty while editing counts as zero, like the View version did.
        viewModel.dicePoolText = ""
        assertThat(viewModel.dicePoolText).isEmpty()
        assertThat(viewModel.dicePool).isZero()

        // A sign stripped down to nothing also lands on zero, not a negative pool.
        viewModel.dicePoolText = "-"
        assertThat(viewModel.dicePoolText).isEmpty()
        assertThat(viewModel.dicePool).isZero()
    }
}
