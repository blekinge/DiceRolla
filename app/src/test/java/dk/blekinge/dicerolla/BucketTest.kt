package dk.blekinge.dicerolla

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class BucketTest {

    private fun totals(
        r1: Int, r2: Int, r3: Int, r4: Int, r5: Int, r6: Int
    ) = sortedMapOf(
        D6.R1 to r1, D6.R2 to r2, D6.R3 to r3, D6.R4 to r4, D6.R5 to r5, D6.R6 to r6
    )

    @Test
    fun rollAddsPoolSizeAndAdvancesIndex() {
        val start = Bucket.create(dicepool = 5, randomDicerollIndex = 0)
        val roll = Bucket.roll(start)

        val expected = D6.randomDicerolls.subList(0, 5)
        assertThat(roll.additions.values.sum()).isEqualTo(5)
        D6.entries.forEach { d6 ->
            assertThat(roll.additions.getValue(d6)).isEqualTo(expected.count { it == d6 })
        }

        // Starting from all zeros, merged totals equal the additions.
        assertThat(roll.bucket.dice).isEqualTo(roll.additions)
        assertThat(roll.bucket.randomDicerollIndex).isEqualTo(5)
    }

    @Test
    fun rollMergesIntoExistingTotals() {
        val initial = totals(7, 0, 3, 0, 0, 0)
        val roll = Bucket.roll(Bucket(initial, 4, 10))

        D6.entries.forEach { d6 ->
            assertThat(roll.bucket.dice.getValue(d6))
                .isEqualTo(initial.getValue(d6) + roll.additions.getValue(d6))
        }
        assertThat(roll.bucket.dice.values.sum()).isEqualTo(14)
    }

    @Test
    fun rerollSelectedKeepsUnselectedTotalsAndPoolsTheSelectedOnes() {
        val bucket = Bucket(totals(4, 2, 1, 0, 0, 9), 16, 42)

        val rerolled = Bucket.rerollSelected(bucket, setOf(D6.R1, D6.R2))

        assertThat(rerolled.dicePoolSize).isEqualTo(6)
        assertThat(rerolled.dice).isEqualTo(totals(0, 0, 1, 0, 0, 9))
        assertThat(rerolled.randomDicerollIndex).isEqualTo(42)
        // The original bucket is left untouched.
        assertThat(bucket.dice).isEqualTo(totals(4, 2, 1, 0, 0, 9))
    }

    @Test
    fun rollOnSelectedStartsFreshBucketWithSelectedTotal() {
        val bucket = Bucket(totals(4, 2, 1, 0, 0, 9), 16, 42)

        val fresh = Bucket.rollOnSelected(bucket, setOf(D6.R4, D6.R6))

        assertThat(fresh.dicePoolSize).isEqualTo(9)
        assertThat(fresh.dice).isEqualTo(totals(0, 0, 0, 0, 0, 0))
        assertThat(fresh.randomDicerollIndex).isEqualTo(42)
    }

    @Test
    fun rollIsReproducibleAndLeavesTheRolledBucketUntouched() {
        val start = Bucket.create(dicepool = 25, randomDicerollIndex = 100)

        val first = Bucket.roll(start)
        val again = Bucket.roll(start)

        // The same bucket is at the same spot in the random dice stream, so
        // rolling it again has to give the same dice: this is what makes an
        // undone roll repeatable.
        assertThat(again.additions).isEqualTo(first.additions)
        assertThat(again.bucket).isEqualTo(first.bucket)

        // Only the result moves on in the stream, the bucket that was rolled does not.
        assertThat(start.randomDicerollIndex).isEqualTo(100)
        assertThat(first.bucket.randomDicerollIndex).isEqualTo(125)
    }
}
