package dk.blekinge.dicerolla

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toIntRect

/**
 * Adds drag selection to a lazy grid: press an item to toggle it, then drag
 * across other items to add or remove them from the selection the same way a
 * photo grid does. The set holds the keys of the selected items.
 *
 * Based on
 * https://medium.com/androiddevelopers/create-a-photo-grid-with-multiselect-behavior-using-jetpack-compose-9a8d588a9b63
 */
fun Modifier.photoGridDragHandler(
    lazyGridState: LazyGridState, selectedIds: MutableState<Set<Int>>
) = pointerInput(Unit) {

    // The key of the item underneath the pointer, null when the pointer is not
    // over a visible item.
    fun LazyGridState.gridItemKeyAtPosition(hitPoint: Offset): Int? =
        layoutInfo.visibleItemsInfo.find { itemInfo ->
            itemInfo.size.toIntRect().contains(hitPoint.round() - itemInfo.offset)
        }?.key as? Int

    // The item the drag started on decides whether the drag adds to or removes
    // from the selection: null once the drag is over or cancelled.
    var initialKey: Int? = null
    var currentKey: Int? = null
    detectDragGestures(
        onDragStart = { offset ->
            lazyGridState.gridItemKeyAtPosition(offset)?.let { key ->
                initialKey = key
                currentKey = key
                selectedIds.value =
                    if (key in selectedIds.value) selectedIds.value - key
                    else selectedIds.value + key
            }
        },
        onDragCancel = { initialKey = null },
        onDragEnd = { initialKey = null },
        onDrag = { change, _ ->
            if (initialKey != null) {
                // Keep toggling items as the drag enters them, following the
                // decision made at the start of the drag.
                lazyGridState.gridItemKeyAtPosition(change.position)?.let { key ->
                    if (currentKey != key) {
                        selectedIds.value =
                            if (key in selectedIds.value) selectedIds.value - key
                            else selectedIds.value + key
                        currentKey = key
                    }
                }
            }
        })
}
