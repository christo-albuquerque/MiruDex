package app.mirudex.ui.components

import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Press-and-hold reordering for a lazy grid, in the spirit of the iOS Home screen: the card lifts
 * under the finger, the rest shift out of the way as it passes them, and the new order is saved on
 * release. It works for two columns (lists) and three columns (a list's titles) alike.
 *
 * [K] must be the same key used by the grid items. While a drag is in progress the visual order
 * lives in [order]; it is handed back through the commit callback once the finger lifts.
 */
@Stable
class GridReorderState<K : Any> internal constructor(
    val gridState: LazyGridState,
    private val scope: CoroutineScope,
    private val haptics: HapticFeedback,
    internal var onCommit: (List<K>) -> Unit,
) {

    val order = mutableStateListOf<K>()

    var draggingKey by mutableStateOf<K?>(null)
        private set

    /** How far the lifted card has travelled from the slot it would occupy in the grid. */
    var dragOffset by mutableStateOf(Offset.Zero)
        private set

    private var grab = Offset.Zero
    private var pointer = Offset.Zero

    /** The order handed to the data layer; held until the saved order comes back. */
    private var pending: List<K>? = null

    /** The last order the data layer reported, used to skip a pointless write after a drop. */
    private var dataKeys: List<K> = emptyList()

    fun isDragging(key: K): Boolean = draggingKey == key

    /**
     * Replaces the visual order with the data's order whenever nothing is being dragged. After a
     * drop the visual order is kept until the repository echoes the new order back, so the grid
     * never flickers through the old order while the write finishes.
     */
    internal fun sync(keys: List<K>) {
        dataKeys = keys
        if (draggingKey != null) return
        pending?.let { waiting ->
            if (keys == waiting) pending = null
            if (order != keys) return
        }
        if (order == keys) return
        order.clear()
        order.addAll(keys)
    }

    private fun start(key: K, local: Offset) {
        if (key !in order) return
        val info = gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return
        pending = null
        grab = local
        pointer = Offset(info.offset.x + local.x, info.offset.y + local.y)
        dragOffset = Offset.Zero
        draggingKey = key
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    private fun drag(amount: Offset) {
        val key = draggingKey ?: return
        dragOffset += amount
        pointer += amount
        val from = order.indexOf(key)
        if (from < 0) return
        val target = targetIndexAt(pointer, key) ?: return
        if (target == from) return
        val slot = gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }?.offset
            ?: return
        order.add(target, order.removeAt(from))
        // The lifted card now lives in the target's slot; keep it under the finger while the rest move.
        dragOffset = pointer - grab - Offset(slot.x.toFloat(), slot.y.toFloat())
    }

    private fun targetIndexAt(point: Offset, exclude: K): Int? =
        gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
            info.key != exclude &&
                point.x >= info.offset.x && point.x < info.offset.x + info.size.width &&
                point.y >= info.offset.y && point.y < info.offset.y + info.size.height
        }?.index

    private fun drop() {
        if (draggingKey == null) return
        val next = order.toList()
        pending = next.takeIf { it != dataKeys }
        onCommit(next)
        scope.launch {
            animate(
                initialValue = dragOffset,
                targetValue = Offset.Zero,
                typeConverter = Offset.VectorConverter,
                animationSpec = tween(durationMillis = 180),
            ) { value, _ -> dragOffset = value }
            draggingKey = null
            dragOffset = Offset.Zero
        }
    }

    private fun cancel() {
        pending = null
        draggingKey = null
        dragOffset = Offset.Zero
    }

    /** Lift, translation and the long-press drag detector for one item. */
    @Composable
    fun modifierFor(key: K): Modifier {
        val lifted = draggingKey == key
        val scale by animateFloatAsState(
            targetValue = if (lifted) 1.05f else 1f,
            animationSpec = tween(durationMillis = 140),
            label = "reorderScale",
        )
        return Modifier
            .zIndex(if (lifted) 1f else 0f)
            .graphicsLayer {
                if (lifted) {
                    translationX = dragOffset.x
                    translationY = dragOffset.y
                }
                scaleX = scale
                scaleY = scale
                shadowElevation = if (lifted) 18.dp.toPx() else 0f
                shape = RoundedCornerShape(16.dp)
                clip = false
            }
            .pointerInput(key) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset -> start(key, offset) },
                    onDragEnd = { drop() },
                    onDragCancel = { cancel() },
                    onDrag = { change, amount ->
                        change.consume()
                        drag(amount)
                    },
                )
            }
    }
}

@Composable
fun <K : Any> rememberGridReorder(
    gridState: LazyGridState,
    keys: List<K>,
    onCommit: (List<K>) -> Unit,
): GridReorderState<K> {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val state = remember(gridState) {
        GridReorderState<K>(gridState, scope, haptics) {}
    }
    state.onCommit = onCommit
    LaunchedEffect(keys, state.draggingKey) {
        state.sync(keys)
    }
    return state
}
