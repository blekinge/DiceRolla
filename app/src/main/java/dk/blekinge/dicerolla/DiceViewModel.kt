package dk.blekinge.dicerolla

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

    private val _dicePool = mutableStateOf(5)
    var dicePool: Int
        get() = _dicePool.value
        set(value) {
            _dicePool.value = value
        }

    /** Raw text of the dice pool field, so it can be empty while editing, like the EditText in the View version. */
    private val _dicePoolText = mutableStateOf("5")
    var dicePoolText: String
        get() = _dicePoolText.value
        set(value) {
            _dicePoolText.value = value
            dicePool = value.toIntOrNull() ?: 0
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
    private val _log = MutableStateFlow("")
    val log: StateFlow<String>
        get() = _log.asStateFlow()

    private var settleJob: Job? = null

    fun rollBucket(initialBucket: Bucket) {
        startRoll(initialBucket)
    }

    /** Reroll selected: keep unselected totals, reroll what was selected. */
    fun reroll(selected: Set<D6>) {
        _bucket.value?.let { startRoll(Bucket.rerollSelected(it, selected)) }
    }

    /** Roll on with selected: fresh bucket with a pool equal to the selected total. */
    fun rollOnSelected(selected: Set<D6>) {
        _bucket.value?.let { startRoll(Bucket.rollOnSelected(it, selected)) }
    }

    fun reset() {
        settleJob?.cancel()
        settleJob = null
        _bucket.update { null }
        _additions.update { emptyMap() }
        _pendingTotals.update { emptyMap() }
        _settled.update { true }
    }

    private fun startRoll(initialBucket: Bucket) {
        settleJob?.cancel()

        val roll = Bucket.roll(initialBucket)

        // The View version built this message before rolling, so it logged the
        // totals from before the roll. Log what the roll actually produced, so
        // the counts always add up to the pool size mentioned in the message.
        val logMessage = "Rolled ${roll.bucket.dicePoolSize} dice ${roll.additions}"

        _pendingTotals.update { initialBucket.dice }
        _additions.update { roll.additions }
        _settled.update { false }
        _bucket.update { roll.bucket }

        settleJob = viewModelScope.launch {
            delay(SETTLE_DELAY_MS)
            _settled.update { true }
            _additions.update { emptyMap() }
            _log.update { it + "\n" + logMessage }
        }
    }
}
