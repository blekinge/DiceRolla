// Bucket.kt
package dk.blekinge.dicerolla

import java.util.SortedMap
import java.util.TreeMap

data class Bucket(
    val dice: SortedMap<D6, Int>,
    val dicePoolSize: Int,
    val randomDicerollIndex: Int
) {

    /** The result of a roll: the new per-face additions and the bucket with the additions merged into the totals. */
    class Roll(val additions: SortedMap<D6, Int>, val bucket: Bucket)

    companion object {
        fun create(dicepool: Int = 0, randomDicerollIndex: Int = D6.randomOffset): Bucket {
            return Bucket(
                dice = sortedMapOf(
                    D6.R1 to 0,
                    D6.R2 to 0,
                    D6.R3 to 0,
                    D6.R4 to 0,
                    D6.R5 to 0,
                    D6.R6 to 0
                ),
                dicePoolSize = dicepool,
                randomDicerollIndex = randomDicerollIndex
            )
        }

        /**
         * Rolls [Bucket.dicePoolSize] dice and merges the result into the existing totals,
         * mirroring the behavior of Buckets.rollDice() in the View based version.
         *
         * The receiver is left untouched, including its position in the random dice
         * stream: rolling the same bucket always gives the same result, which is what
         * makes a roll undoable.
         */
        fun roll(bucket: Bucket): Roll {
            val nextIndex = bucket.randomDicerollIndex + bucket.dicePoolSize

            val additions = D6.randomDicerolls
                .subList(bucket.randomDicerollIndex, nextIndex)
                .map { it to 1 }
                .plus(
                    sequenceOf(
                        D6.R1 to 0,
                        D6.R2 to 0,
                        D6.R3 to 0,
                        D6.R4 to 0,
                        D6.R5 to 0,
                        D6.R6 to 0
                    )
                )
                .groupingBy { it.first }
                .fold(0) { acc, item -> acc + item.second }
                .toSortedMap()

            val merged: SortedMap<D6, Int> = TreeMap(bucket.dice).apply {
                additions.forEach { (d6, count) -> merge(d6, count) { a, b -> a + b } }
            }

            return Roll(additions, bucket.copy(dice = merged, randomDicerollIndex = nextIndex))
        }

        /**
         * Keeps the totals for unselected faces, zeroes the selected ones and makes
         * their previous total the new pool size - mirrors the Reroll action.
         */
        fun rerollSelected(bucket: Bucket, selected: Set<D6>): Bucket {
            val dice = TreeMap(bucket.dice)
            val rerollPool = selected.sumOf { dice.replace(it, 0) ?: 0 }
            return bucket.copy(dice = dice, dicePoolSize = rerollPool)
        }

        /**
         * Starts a fresh bucket with a pool equal to the total of the selected
         * faces - mirrors the Roll on action.
         */
        fun rollOnSelected(bucket: Bucket, selected: Set<D6>): Bucket {
            val selectedPool = selected.sumOf { bucket.dice.getOrDefault(it, 0) }
            return create(dicepool = selectedPool, randomDicerollIndex = bucket.randomDicerollIndex)
        }
    }
}
