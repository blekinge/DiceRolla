# DiceRolla

A dice-pool roller for tabletop wargames, made because physical dice stop working
at that scale: a unit with 60 attacks means 60 dice in a cup, which you then have
to sort, hunt the 1s through, and count against a to-hit number before doing it
again for the wounds. DiceRolla keeps the pool as counts per face - six numbers,
whatever the pool size - so reading it is a glance and selecting "all the 1s" or
"all the 3+" is one tap or one drag. Then reroll exactly those dice, or roll on
with the dice that hit to get the wounds through. Nothing in the app knows about
any particular game's rules; the dice pool, the selection and the reroll/roll-on
steps are the mechanics, and the phases are up to the player.

Jetpack Compose rewrite of the DiceRolla dice-pool roller. All UI is built in
Compose (`MainActivity.kt` hosts a `NavHost` with `HomeScreen` and
`ResultsScreen`); the dice model (`Bucket`, `D6`, `CircularList`) is shared with
the Views-based `DiceRolla_master` branch and is UI-agnostic.

## How it works

* A bucket holds a count per D6 face (`SortedMap<D6, Int>`), not one entry per
  die, plus an index into a fixed list of 1,000,000 pre-made rolls
  (`D6.randomDicerolls`). Rolling moves the index forward, so a bucket is
  immutable and re-rolling the same bucket replays the same outcome. This is
  what makes rerolls reproducible and lets the back button undo the last reroll.
* `DiceViewModel` holds the dice pool, the rolled bucket, the selection and the
  roll log, and keeps every user-visible roll on screen for `SETTLE_DELAY_MS`
  before adding the result to the log (the "settle" delay the spinner covers).
* The results grid always has six cells: one per face, with its count below it.
  Tapping a cell selects that face - every die showing it - and dragging across
  the grid selects a range of faces, so "reroll the 1s" is one tap and "keep
  everything 3+" is one drag. `Bucket.rerollSelected` then sets the pool to the
  counts of the selected faces and zeroes them, leaving the rest of the pool in
  place.

## Design notes

`docs/` holds notes for features that are designed but not built yet.
`docs/design-extra-dice.md` covers extra dice granted by a rolled face
("on a 6 you get 1 or more extra dice"), into the current pool or the next one.

## Build

Dependencies are declared in the Gradle version catalog (`gradle/libs.versions.toml`)
and referenced by alias from `app/build.gradle`. Requires JDK 21 and a recent
Android SDK (compileSdk 37.2, minSdk 24).

```
./gradlew assembleDebug      # build
./gradlew testDebugUnitTest  # JVM unit tests (CircularListTest)
./gradlew connectedDebugAndroidTest  # Compose UI tests on a device/emulator
./gradlew lintDebug
```

Lint findings that are known and accepted are baselined in `app/lint-baseline.xml`.

## Release

Play takes an app bundle: `./gradlew bundleRelease`. Release signing is optional
and local: create a `keystore.properties` next to `settings.gradle` with
`storeFile`, `storePassword`, `keyAlias` and `keyPassword`, and `release` builds
sign themselves; without it they stay unsigned, so CI and the F-Droid build
servers (which sign with their own keys) build fine. `keystore.properties` and
`*.jks` are gitignored. Store listing metadata lives in
`fastlane/metadata/android/`, which both F-Droid and scripts feeding the Play
Console can read.

## License

Apache License 2.0, see [LICENSE](LICENSE).

## TODO

* [X] Refactor to OO design (no int arrays)
* [ ] Refactor to use Watchers
* [X] Wait 1 sec when rolling, use spinner and shaker
* [ ] 2D6 roll case
* [X] Log random seed
* [X] Slide select of dice
* [ ] Make sure it works with other resolutions
* [ ] Upload to FDroid
