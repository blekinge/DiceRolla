package dk.blekinge.dicerolla

/**
 * One entry of the rolling log: the action line naming the choice that led to a
 * roll, plus its totals as lines of their own. The results screen renders the
 * totals right aligned directly under the action, so they read as belonging to
 * that entry and not to the next one.
 */
data class LogEntry(val action: String, val totals: List<String>) {

    /** The entry as plain text: the action first, then one line per totals. */
    fun lines(): List<String> = listOf(action) + totals
}
