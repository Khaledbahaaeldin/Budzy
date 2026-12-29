package com.benegedeniz.budsdynamiceq.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.ui.theme.LocalReduceMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Remembers where each row sits so the others can spring out of the way of the one being dragged. */
private class Sorting<T>(val keyOf: (T) -> Any, val scope: CoroutineScope) {
    var order by mutableStateOf<List<T>>(emptyList())
    var held by mutableStateOf<Any?>(null)
    var pull by mutableFloatStateOf(0f)
    val heights = HashMap<Any, Int>()
    val shifts = HashMap<Any, Animatable<Float, *>>()
    var place: LayoutCoordinates? = null

    fun shift(key: Any) = shifts.getOrPut(key) { Animatable(0f) }

    fun indexOf(key: Any) = order.indexOfFirst { keyOf(it) == key }

    /** Moves the held row past a neighbour once it covers half of it. True when something moved. */
    fun settle(gap: Float, still: Boolean): Boolean {
        val key = held ?: return false
        var moved = false
        while (true) {
            val at = indexOf(key)
            val next = at + if (pull > 0) 1 else -1
            if (at < 0 || next !in order.indices) return moved
            val other = keyOf(order[next])
            val step = (heights[other] ?: return moved) + gap
            if (kotlin.math.abs(pull) < step / 2) return moved
            order = order.toMutableList().apply { add(next, removeAt(at)) }
            val own = (heights[key] ?: 0) + gap
            val from = if (next > at) own else -own
            pull += if (next > at) -step else step
            if (!still) scope.launch {
                val shift = shift(other)
                shift.snapTo(shift.value + from)
                shift.animateTo(0f, spring(.7f, 500f))
            }
            moved = true
        }
    }
}

/**
 * A column whose rows can be put in another order. Give the handle modifier to the part that is held.
 * [scroll] is the page around it, moved along when a row is held near an edge.
 */
@Composable
fun <T> SortColumn(items: List<T>, keyOf: (T) -> Any, onOrder: (List<T>) -> Unit, scroll: ScrollState, modifier: Modifier = Modifier, gap: Dp = 6.dp, row: @Composable (item: T, handle: Modifier, isHeld: Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val still = LocalReduceMotion.current
    val gapPx = with(LocalDensity.current) { gap.toPx() }
    val edge = with(LocalDensity.current) { 120.dp.toPx() }
    val sorting = remember { Sorting(keyOf, scope) }
    val report by rememberUpdatedState(onOrder)
    if (sorting.held == null) sorting.order = items
    val up = stringResource(R.string.move_up)
    val down = stringResource(R.string.move_down)

    LaunchedEffect(sorting.held) {
        while (sorting.held != null) {
            withFrameNanos { }
            val key = sorting.held ?: break
            val place = sorting.place?.takeIf { it.isAttached } ?: continue
            var top = place.localToRootY() + sorting.pull
            for (item in sorting.order) if (keyOf(item) == key) break else top += (sorting.heights[keyOf(item)] ?: 0) + gapPx
            val bottom = top + (sorting.heights[key] ?: 0)
            val end = place.findRootCoordinates().size.height
            val speed = when {
                top < edge -> (top - edge) / edge
                bottom > end - edge -> (bottom - end + edge) / edge
                else -> 0f
            }.coerceIn(-1f, 1f) * 14f
            if (speed != 0f) {
                sorting.pull += scroll.scrollBy(speed)
                if (sorting.settle(gapPx, still)) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
        }
    }

    fun move(key: Any, by: Int): Boolean {
        val at = sorting.indexOf(key)
        if (at + by !in sorting.order.indices) return false
        val order = sorting.order.toMutableList().apply { add(at + by, removeAt(at)) }
        report(order)
        return true
    }

    Column(modifier.fillMaxWidth().onGloballyPositioned { sorting.place = it }, verticalArrangement = Arrangement.spacedBy(gap)) {
        sorting.order.forEach { item ->
            val id = keyOf(item)
            key(id) {
                val isHeld = sorting.held == id
                val shift = sorting.shift(id)
                fun drop() {
                    val rest = sorting.pull
                    sorting.held = null
                    sorting.pull = 0f
                    report(sorting.order)
                    scope.launch {
                        shift.snapTo(rest)
                        shift.animateTo(0f, spring(.65f, 500f))
                    }
                }
                val handle = Modifier
                    .pointerInput(id) {
                        detectDragGestures(
                            onDragStart = {
                                sorting.held = id
                                sorting.pull = 0f
                                haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                            },
                            onDragEnd = ::drop, onDragCancel = ::drop,
                        ) { change, amount ->
                            change.consume()
                            sorting.pull += amount.y
                            if (sorting.settle(gapPx, still)) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        }
                    }
                    .semantics { customActions = listOf(CustomAccessibilityAction(up) { move(id, -1) }, CustomAccessibilityAction(down) { move(id, 1) }) }
                Box(
                    Modifier.zIndex(if (isHeld) 1f else 0f).onSizeChanged { sorting.heights[id] = it.height }
                        .graphicsLayer { translationY = if (isHeld) sorting.pull else (shift.value as Float) },
                ) { row(item, handle, isHeld) }
            }
        }
    }
}

private fun LayoutCoordinates.localToRootY() = localToRoot(androidx.compose.ui.geometry.Offset.Zero).y
