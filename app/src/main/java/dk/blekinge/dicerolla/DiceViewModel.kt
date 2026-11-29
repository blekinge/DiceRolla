package dk.blekinge.dicerolla

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DiceViewModel : ViewModel() {

    companion object {
        /** Time the "+addition / total" display stays up before settling, mirroring the View version. */
        private const val SETTLE_DELAY_MS = 2000L
    }

    private val _dicePool = mutableIntStateOf(5)
    var dicePool: Int
        get() = _dicePool.intValue
        set(value) {
            _dicePool.intValue = value
        }

    /** Raw text of the dice pool field, so it can be empty while editing, like the EditText in the View version. */
    private val _dicePoolText = mutableStateOf("5")
    var dicePoolText: String
        get() = _dicePoolText.value
        set(value) {
            // A keyboard type is only a hint, so strip anything that isn't a digit:
            // the pool is always a positive integer (or empty while editing).
            val digits = value.filter { it.isDigit() }
            _dicePoolText.value = digits
            dicePool = digits.toIntOrNull() ?: 0
        }

    private val _bucket = MutableStateFlow<Bucket?>(null)
    val bucket: StateFlow<Bucket?>
        get() = _bucket.asStateFlow()

    /** Per-face additions of the latest roll, empty once the roll has settled. */
    private val _additions = MutableStateFlow<Map<D6, Int>>(emptyMap())
    val additions: StateFlow<Map<D6, Int>>
        get() = _additions.asStateFlow()

    /** Totals as they were before the latest roll; shown while the roll is unsettled. */
    private val _pendingTotals = MutableStateFlow<Map<D6, Int>>(emptyMap())
    val pendingTotals: StateFlow<Map<D6, Int>>
        get() = _pendingTotals.asStateFlow()

    /** True when no roll animation is pending and totals should be displayed as-is. */
    private val _settled = MutableStateFlow(true)
    val settled: StateFlow<Boolean>
        get() = _settled.asStateFlow()

    /** The rolling log, mirroring the Log TextView of the View version. */
    private val _log = MutableStateFlow<List<LogEntry>>(emptyList())
    val log: StateFlow<List<LogEntry>>
        get() = _log.asStateFlow()

    /** True while there is a roll that can be undone. */
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean>
        get() = _canUndo.asStateFlow()

    /** The state to go back to when a roll is undone, oldest first. */
    private val rollHistory = mutableListOf<RollSnapshot>()

    /** Screen state before a roll: what back/undo has to restore. */
    private class RollSnapshot(val bucket: Bucket, val log: List<LogEntry>)

    /** Log message of the roll that is still waiting to settle. */
    private var pendingLog: LogEntry? = null

    /**
     * Bumped whenever the dice selection on the results screen should be cleared,
     * so a selection made before an undone roll does not reroll by itself.
     */
    private val _selectionCleared = MutableStateFlow(0)
    val selectionCleared: StateFlow<Int>
        get() = _selectionCleared.asStateFlow()

    private var settleJob: Job? = null

    /** How a roll came about: the choice the player made on screen. */
    enum class RollAction { ROLL, REROLL, ROLL_ON }

    /** Faces picked for the roll that is about to start, used to describe it in the log. */
    private var pendingSelected: Set<D6> = emptySet()

    /**
     * Starts a session from the home screen: everything the previous one left
     * behind is dropped, like the View version opening a fresh activity.
     */
    fun rollBucket(initialBucket: Bucket) {
        reset()
        startRoll(initialBucket, RollAction.ROLL)
    }

    /** Reroll selected: keep unselected totals, reroll what was selected. */
    fun reroll(selected: Set<D6>) {
        _bucket.value?.let {
            pendingSelected = selected
            startRoll(Bucket.rerollSelected(it, selected), RollAction.REROLL)
        }
    }

    /** Roll on with selected: fresh bucket with a pool equal to the selected total. */
    fun rollOnSelected(selected: Set<D6>) {
        _bucket.value?.let {
            pendingSelected = selected
            startRoll(Bucket.rollOnSelected(it, selected), RollAction.ROLL_ON)
        }
    }

    /** Cancels the roll that is still settling, so its pending log and additions are dropped. */
    private fun clearPendingRoll() {
        settleJob?.cancel()
        settleJob = null
        pendingLog = null
        pendingSelected = emptySet()
    }

    /**
     * Goes back to the state before the last roll, so the same dice come up again
     * when the roll is repeated: the restored bucket still points at its own
     * position in the random dice stream.
     *
     * @return false when there is nothing to undo and the caller should navigate back instead.
     */
    fun undo(): Boolean {
        val snapshot = rollHistory.removeLastOrNull() ?: return false

        clearPendingRoll()

        _bucket.update { snapshot.bucket }
        _log.update { snapshot.log }
        _additions.update { emptyMap() }
        _pendingTotals.update { emptyMap() }
        _settled.update { true }
        _selectionCleared.update { it + 1 }
        _canUndo.update { rollHistory.isNotEmpty() }
        return true
    }

    fun reset() {
        clearPendingRoll()
        rollHistory.clear()
        _canUndo.update { false }
        _selectionCleared.update { it + 1 }
        // The View version opened a new activity for every roll, so the log
        // started empty each time; the shared view model has to clear it instead.
        _log.update { emptyList() }
        _bucket.update { null }
        _additions.update { emptyMap() }
        _pendingTotals.update { emptyMap() }
        _settled.update { true }
    }

    private fun startRoll(initialBucket: Bucket, action: RollAction = RollAction.ROLL) {
        // A new roll may start before the previous one has settled and logged;
        // write that log entry now instead of dropping it.
        settleJob?.cancel()
        settleJob = null
        flushPendingLog()

        val roll = Bucket.roll(initialBucket)

        // The View version built this message before rolling, so it logged the
        // totals from before the roll. Log what the roll actually produced, so
        // the counts always add up to the pool size mentioned in the message,
        // prefixed by the choice that led to the roll.
        val selected = pendingSelected
        pendingSelected = emptySet()
        // The totals are kept as lines of their own so ResultsScreen can right
        // align them under the action, making them read as belonging to that
        // action and not to the next entry.
        pendingLog = LogEntry(
            action = "${describeAction(action, selected, roll.bucket.dicePoolSize)}:",
            totals = listOf(roll.additions.toString())
        )

        // Only rolls made on the results screen can be undone there; going back
        // from the first roll leaves for the home screen, like in the View version.
        _bucket.value?.let { rollHistory.add(RollSnapshot(it, _log.value)) }
        _canUndo.update { rollHistory.isNotEmpty() }

        _pendingTotals.update { initialBucket.dice }
        _additions.update { roll.additions }
        _settled.update { false }
        _bucket.update { roll.bucket }

        settleJob = viewModelScope.launch {
            delay(SETTLE_DELAY_MS)
            _settled.update { true }
            _additions.update { emptyMap() }
            flushPendingLog()
        }
    }

    private fun flushPendingLog() {
        pendingLog?.let { entry ->
            pendingLog = null
            _log.update { it + entry }
        }
    }

    /** Names the choice that led to a roll, mirroring the button that made it. */
    private fun describeAction(action: RollAction, selected: Set<D6>, poolSize: Int): String {
        val faces = selected.sortedBy { it.ordinal }.joinToString(",") { (it.ordinal + 1).toString() }
        return when (action) {
            RollAction.ROLL -> "Roll ${poolSize}d6"
            RollAction.REROLL -> "Reroll $poolSize dice (selected faces $faces)"
            RollAction.ROLL_ON -> "Roll on with $poolSize dice (selected faces $faces)"
        }
    }
}
