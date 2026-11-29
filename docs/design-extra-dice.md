# Extra dice from a face (design note, not implemented)

Status: design agreed 2026-11-29, no code written.
Scope: adding dice that a rule grants for a rolled face - "on a 6 you get 1 or
more extra dice".

## The rules this has to cover

Some rules give extra dice for a face that came up, and they differ in where
those dice go:

* **Into the current pool** - the extra dice are part of the roll being made now
  ("explode on a 6", "+1 hit on a 6"). Often recursive: an extra die that comes
  up 6 gives another extra die.
* **Into the next pool** - the extra dice grow the size of the *next* roll
  ("+1 attack on a 6"), so they have to be banked between steps.

## Decisions for the first version

| Question | Decision |
|---|---|
| Which destination | **Current pool only.** The next-pool variant waits; nothing in the design blocks adding it later. |
| Do extras count as normal dice | **Yes, they merge into the counts.** No rule needs extras kept separate, so the six-cell, counts-per-face model is unchanged. |
| Recursion | **Yes, recursively, with a cap.** |
| Who applies the rule | **The player taps it after rolling**, from the current selection. The app still knows no game rules and no target numbers: the player selects the 6s exactly as they select 1s to reroll them. |

Keeping the app rule-free is the reason for the last one. Declaring "extra dice
on a 6" on the home screen instead would save taps but puts rules configuration
in the UI, and it breaks down when a rule applies to the to-hit step but not the
to-wound step - that needs per-step controls, which is the same design with
extra steps.

## How it maps onto the existing model

The existing primitive is *select faces, then act on that many dice*; `reroll`
and `roll on` are both that, and this is too.

`Bucket.rerollSelected` does two things: zeroes the selected faces and sets the
pool to their previous count. Explosion is the same shape **minus the zeroing** -
extras add to the pool instead of replacing dice in it:

```
// sketch, not implementation
fun explodedForSelected(bucket, selected, per, maxDepth): Bucket {
  var current = bucket.copy(dicePoolSize = per * selected.sumOf { bucket.dice[it] })
  repeat(maxDepth) {
    if (current.dicePoolSize == 0) return current
    val roll = roll(current)              // merges additions, advances the stream
    current = roll.bucket.copy(dicePoolSize = per * roll.additions.sumOf { ... })
  }
}
```

No new `Bucket` fields, no changes to the grid or to selection. If the
next-pool variant is added later it becomes a `carryIn` field on `Bucket`, and
it rides the existing undo snapshots for free, because those store the whole
bucket.

### The trap: counting the same 6 twice

`Bucket.roll` merges its result into `dice`, so after one pass `dice[R6]` holds
both the original 6s and the 6s from the extra dice. The next pass must count
`Roll.additions` - the result of that pass alone - and never `roll.bucket.dice`.
Getting this wrong is an endless explosion.

### Caps

A depth cap alone does not bound the dice count: 60 dice at 1 per 6, all 6s, is
120 then 240 and so on. Guard depth (around 10) **and** dice per pass. The
random stream is a fixed 1,000,000 entries (`D6.randomDicerolls`), so a runaway
chain would also eventually wrap it.

## Resolve the whole chain as one roll

The chain must reach the settling machinery once, with the final bucket and the
per-face additions summed across all levels computed up front. That preserves
four things the app already guarantees:

* `rollHistory` gets one snapshot, so **one** back-press undoes the whole
  explosion instead of one level per press.
* `_additions` shows the per-face total across levels, so the `+n` under each die
  and the log totals add up to the same number.
* One `SETTLE_DELAY_MS` for the chain, with no re-layout per level, keeping the
  rule that the buttons do not jump while a roll settles.
* The random index advances by contiguous slices on its own, so the whole chain
  replays identically - which is what makes it undoable at all.

## Needs a decision before coding

* **The multiplier control.** "1 or more dice" needs a number, and the three
  buttons are full width while the log claims the bottom of the screen with
  `weight(2f)`. A fourth full-width button costs the log its room on a small
  phone. Preferred: the explode button on one line with a compact 1/2/3
  control beside it. Must be checked on the Android 7.0 phone with a 60 dice
  pool and a long log.
* **Header label.** It prints `dice.values.sum()`, so a 60 attack roll that
  exploded reads "Dice pool: 74". The number is right, the label is wrong - it
  is dice in play, not the pool that was entered. Relabel when this lands.
* **Log wording.** Roughly "Extra dice on 6s: 14 dice (1 per 6, over 2 rolls)".
  Needs to stay free of repeated wording, and the final pass with no extra dice
  should be suppressed rather than announced. Write two candidates and pick in
  the app.
* **Ordering is left to the player.** Exploding then rerolling 1s, or rerolling
  then exploding, give different results, and both are legal at the table, so
  the app should not force an order. Consequence to keep in mind: after an
  explosion, "Reroll selected" on 1s also rerolls 1s that came from extra dice.

## Testability gap

`D6.randomDicerolls` is seeded from `Random(Date().getTime())` with no hook, so
unit tests can only assert invariants: extras equal `per x` the 6s that
exploded, total dice equal pool plus extras, the random index advanced by
exactly the number of dice rolled, the cap holds. A seedable stream would let a
test pin an exact chain (60 -> 9 -> 2 -> 0). Small change, own commit, worth
doing if exact assertions are wanted.

Instrumented coverage to add: tap a 6 and press the button, assert the counts
grow and the log gains an entry, and assert that one back-press undoes the
entire chain.

## Size

One helper in `Bucket`, one function in `DiceViewModel`, a `RollAction` entry
plus `describeAction` wording, one button plus a multiplier control and a layout
check, two strings, unit and instrumented tests. Small to medium; none of it
touches the selection model.
