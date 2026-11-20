# DiceRolla

Jetpack Compose rewrite of the DiceRolla dice-pool roller. All UI is built in
Compose (`MainActivity.kt` hosts a `NavHost` with `HomeScreen` and
`ResultsScreen`); the dice model (`Bucket`, `D6`, `CircularList`) is shared with
the Views-based `DiceRolla_master` branch and is UI-agnostic.

## How it works

* A bucket is a list of D6 dice plus an index into a fixed list of 100 pre-made
  rolls (`D6.randomDicerolls`). Rolling moves the index forward, so a bucket is
  immutable and re-rolling the same bucket replays the same outcome. This is
  what makes rerolls reproducible and lets the back button undo the last reroll.
* `DiceViewModel` holds the dice pool, the rolled bucket, the selection and the
  roll log, and keeps every user-visible roll for one second before adding the
  result to the log (the "settle" delay the spinner covers).
* Tapping a die selects it; dragging across the grid selects a range. Selected
  dice reroll when the button is tapped; the system back button undoes the most
  recent reroll.

## Build

Dependencies are declared in the Gradle version catalog (`gradle/libs.versions.toml`)
and referenced by alias from `app/build.gradle`. Requires JDK 21 and a recent
Android SDK (compileSdk 37.2, minSdk 34).

```
./gradlew assembleDebug      # build
./gradlew testDebugUnitTest  # JVM unit tests (CircularListTest)
./gradlew connectedDebugAndroidTest  # Compose UI tests on a device/emulator
./gradlew lintDebug
```

Lint findings that are known and accepted are baselined in `app/lint-baseline.xml`.

## TODO

* [X] Refactor to OO design (no int arrays)
* [ ] Refactor to use Watchers
* [X] Wait 1 sec when rolling, use spinner and shaker
* [ ] 2D6 roll case
* [X] Log random seed
* [X] Slide select of dice
* [ ] Make sure it works with other resolutions
* [ ] Upload to FDroid
