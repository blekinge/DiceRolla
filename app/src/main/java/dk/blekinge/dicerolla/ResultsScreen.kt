package dk.blekinge.dicerolla

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toIntRect
import androidx.navigation.NavHostController
import java.util.Locale

const val LOG_TEXT_TAG = "rollingLog"

/**
 * Room kept for the count under each die: the pending "+addition / previous total"
 * text needs two lines and the settled total one, so two lines are always reserved
 * and the row, the dice and the buttons below then stay put while a roll settles.
 */
private val COUNT_TEXT_HEIGHT = 34.dp

/**
 * Space between two log entries: bigger than the line spacing between an action
 * and its totals, so the totals read as belonging to the action above them.
 */
private val ENTRY_GAP = 10.dp

@Composable
fun ResultsScreen(
    viewModel: DiceViewModel, navController: NavHostController
) {
    val bucket by viewModel.bucket.collectAsState()

    // Nothing has been rolled yet (or the session was reset): show the placeholder.
    val b = bucket
    if (b == null) {
        Text(stringResource(R.string.no_results))
        return
    }

    val additions by viewModel.additions.collectAsState()
    val pendingTotals by viewModel.pendingTotals.collectAsState()
    val settled by viewModel.settled.collectAsState()
    val log by viewModel.log.collectAsState()
    val canUndo by viewModel.canUndo.collectAsState()
    val selectionCleared by viewModel.selectionCleared.collectAsState()

    // Back steps through the rolls: it undoes the last reroll while there is one
    // to undo. Once there is nothing left, the system handles back as usual and
    // returns to the home screen.
    BackHandler(enabled = canUndo) {
        viewModel.undo()
    }

    val selectedIds = rememberSaveable { mutableStateOf(emptySet<Int>()) }

    // A new roll clears the selection, mirroring how the View version restarts the
    // screen; an undo clears it too, so the dice that were selected for the undone
    // roll do not reroll by themselves.
    LaunchedEffect(b, selectionCleared) { selectedIds.value = emptySet() }

    val selectedDice = D6.entries.filter { it.ordinal in selectedIds.value }.toSet()
    val selectedCount = selectedDice.sumOf { b.dice.getOrDefault(it, 0) }

    // The log is a box of its own at the bottom of the screen: it never grows past
    // the space left for it, it scrolls when it is full, and it always scrolls on
    // to the newest entry as rolls are added.
    val logScrollState = rememberScrollState()
    LaunchedEffect(log, logScrollState.maxValue) {
        if (logScrollState.maxValue > 0) {
            logScrollState.scrollTo(logScrollState.maxValue)
        }
    }

    Column(modifier = Modifier.padding(16.dp)) {
        Text(
            stringResource(R.string.dice_pool, b.dice.values.sum(), selectedCount),
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(8.dp))

        DiceGrid(
            bucket = b,
            selectedIds = selectedIds,
            settled = settled,
            additions = additions,
            pendingTotals = pendingTotals,
            // Only as tall as the dice it holds, so the space under the buttons
            // is left for the log instead of being taken by an empty grid.
            modifier = Modifier.weight(1f, fill = false),
        )

        Spacer(modifier = Modifier.height(24.dp))
        RollActionButtons(
            selectedCount = selectedCount,
            onReroll = { viewModel.reroll(selectedDice) },
            onRollOn = { viewModel.rollOnSelected(selectedDice) },
            onRollAgain = {
                viewModel.reset()
                navController.popBackStack()
            },
        )

        Spacer(modifier = Modifier.height(16.dp))
        RollingLog(
            log = log,
            scrollState = logScrollState,
            // Capped at its share of the screen rather than filled: an empty or
            // short log stays small, a long one stops growing and scrolls.
            modifier = Modifier.weight(2f, fill = false),
        )
    }

}

/**
 * The six dice faces with their counts, tap or drag to select faces for a reroll.
 * Drag selection follows
 * https://medium.com/androiddevelopers/create-a-photo-grid-with-multiselect-behavior-using-jetpack-compose-9a8d588a9b63
 */
@Composable
private fun DiceGrid(
    bucket: Bucket,
    selectedIds: MutableState<Set<Int>>,
    settled: Boolean,
    additions: Map<D6, Int>,
    pendingTotals: Map<D6, Int>,
    modifier: Modifier = Modifier,
) {
    val state = rememberLazyGridState()

    LazyVerticalGrid(
        state = state,
        columns = GridCells.Fixed(6),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .photoGridDragHandler(state, selectedIds)
    ) {
        bucket.dice.forEach { (die, count) ->
            item(key = die.ordinal) {

                val selected = selectedIds.value.contains(die.ordinal)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DieItem(
                        die, selected, Modifier.toggleable(
                            value = selected,
                            interactionSource = remember { MutableInteractionSource() },
                            onValueChange = {
                                if (it) {
                                    selectedIds.value += die.ordinal
                                } else {
                                    selectedIds.value -= die.ordinal
                                }
                            })
                    )
                    // While a roll is pending show "+addition / previous total" and
                    // settle on the final total, mirroring formatD6Roll()/formatD6().
                    val countText = if (settled) {
                        formatD6(count)
                    } else {
                        formatD6Roll(additions[die] ?: 0, pendingTotals[die] ?: 0)
                    }
                    Text(
                        countText,
                        maxLines = 2,
                        // Two lines are reserved: the pending text needs two, the
                        // settled total one, so the row, the dice and the buttons
                        // below stay put while a roll settles.
                        modifier = Modifier.heightIn(min = COUNT_TEXT_HEIGHT)
                    )
                }
            }
        }
    }
}

/** The three rolls the results screen offers, the two selection driven ones first. */
@Composable
private fun RollActionButtons(
    selectedCount: Int,
    onReroll: () -> Unit,
    onRollOn: () -> Unit,
    onRollAgain: () -> Unit,
) {
    Button(
        onClick = onReroll,
        enabled = selectedCount > 0,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(stringResource(R.string.Reroll_button))
    }
    Spacer(modifier = Modifier.height(8.dp))
    Button(
        onClick = onRollOn,
        enabled = selectedCount > 0,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(stringResource(R.string.Rollon_button))
    }
    Spacer(modifier = Modifier.height(8.dp))
    Button(
        onClick = onRollAgain,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(stringResource(R.string.Roll_again_button))
    }
}

/**
 * The rolling log: each entry is an action line with its totals on the right
 * aligned line directly under it, and the next entry starts only after a wider
 * gap, so the totals stay visibly attached to the action they belong to.
 */
@Composable
private fun RollingLog(log: String, scrollState: ScrollState, modifier: Modifier = Modifier) {
    val entries = remember(log) { logEntries(log) }
    // A SelectionContainer makes the log selectable: long press a line and the
    // words can be marked, adjusted and copied, across entries if wanted.
    SelectionContainer(
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .testTag(LOG_TEXT_TAG)
                // Expose the whole log as one text node, the way a single Text did.
                .semantics { text = AnnotatedString(log) }
        ) {
            entries.forEachIndexed { index, (action, totals) ->
                if (index > 0) {
                    Spacer(modifier = Modifier.height(ENTRY_GAP))
                }
                Text(action)
                totals.forEach { total ->
                    Text(
                        total,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/** Splits the log text into entries: an action line plus its totals lines. */
private fun logEntries(log: String): List<Pair<String, List<String>>> =
    buildList<Pair<String, MutableList<String>>> {
        log.split("\n").forEach { line ->
            if (line.startsWith("{") && isNotEmpty()) {
                last().second.add(line)
            } else {
                add(line to mutableListOf<String>())
            }
        }
    }

private fun formatD6(value: Int): String {
    return String.format(
        locale = Locale.getDefault(),
        format = "%s",
        when {
            value == 0 -> "-"
            else -> value
        }
    )
}

private fun formatD6Roll(addition: Int, value: Int): String {
    return String.format(
        locale = Locale.getDefault(),
        format = "%s\n%s",
        when {
            addition == 0 -> " "
            else -> "+$addition"
        },
        when {
            value == 0 -> "-"
            else -> value
        }
    )
}

fun Modifier.photoGridDragHandler(
    lazyGridState: LazyGridState, selectedIds: MutableState<Set<Int>>
) = pointerInput(Unit) {

    // The key of the photo underneath the pointer. Null if no photo is hit by the pointer.
    fun LazyGridState.gridItemKeyAtPosition(hitPoint: Offset): Int? =
        layoutInfo.visibleItemsInfo.find { itemInfo ->
            itemInfo.size.toIntRect().contains(hitPoint.round() - itemInfo.offset)
        }?.key as? Int

    var initialKey: Int? = null
    var currentKey: Int? = null
    detectDragGestures(
        onDragStart = { offset: Offset ->
            lazyGridState.gridItemKeyAtPosition(offset)?.let { key -> // #1
                initialKey = key
                currentKey = key

                if (!selectedIds.value.contains(key)) { // #2
                    selectedIds.value = selectedIds.value + key // #3
                } else {
                    selectedIds.value = selectedIds.value - key // #3
                }
            }
        },
        onDragCancel = { initialKey = null },
        onDragEnd = { initialKey = null },
        onDrag = { change, _ ->
            if (initialKey != null) {
                // Add or remove photos from selection based on drag position
                lazyGridState.gridItemKeyAtPosition(change.position)?.let { key ->
                    if (currentKey != key) {
                        if (!selectedIds.value.contains(key)) { // #2
                            selectedIds.value = selectedIds.value + key
                        } else {
                            selectedIds.value = selectedIds.value - key
                        }
                        currentKey = key

                    }
                }
            }

        })
}

@Composable
private fun DieItem(
    die: D6, selected: Boolean, modifier: Modifier
) {
    Surface(
        tonalElevation = 3.dp,
        contentColor = MaterialTheme.colorScheme.primary,
        modifier = modifier.aspectRatio(1f)
    ) {
        val bgColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)

        if (selected) {
            Image(
                painter = painterResource(die.drawable),
                contentDescription = die.ordinal.plus(1).toString(),
                modifier = Modifier
                    .padding(6.dp)
                    .size(48.dp)
            )

        } else {
            Image(
                painter = painterResource(die.drawable),
                contentDescription = die.ordinal.plus(1).toString(),
                modifier = Modifier
                    .padding(6.dp)
                    .size(48.dp)
                    .border(2.dp, bgColor)

            )


        }

    }
}
