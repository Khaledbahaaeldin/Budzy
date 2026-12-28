@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val COLLAPSED = 56.dp
private val EDGE = 6.dp

// The edge that leads the move is stiffer than the one that follows, which stretches the pill along the way.
private const val PILL_DAMPING = .75f
private const val LEADING = 700f
private const val TRAILING = 260f

/** Floating navigation bar: the current tab opens to show its name, and the pill stretches across to it. */
@Composable
fun ExpressiveNavBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    showFab: Boolean,
    onFabClick: () -> Unit,
    modifier: Modifier = Modifier,
    fabEnabled: Boolean = true,
    disabledTabs: List<Int> = emptyList(),
    supportsHeadGestures: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)

    val tabs = buildList {
        add(stringResource(R.string.tab_home) to Icons.Rounded.Home)
        add(stringResource(R.string.tab_rules) to Icons.Rounded.LibraryMusic)
        if (supportsHeadGestures) add(stringResource(R.string.tab_gestures) to Icons.Rounded.Gesture)
    }
    val selected = selectedTab.coerceIn(tabs.indices)
    val collapsed = with(density) { COLLAPSED.toPx() }
    val edge = with(density) { EDGE.toPx() }
    val openWidths = remember(tabs.map { it.first }, density, labelStyle) {
        tabs.map { (label, _) ->
            // Icon, gap and side padding around the measured name.
            with(density) { (16.dp + 24.dp + 8.dp + 20.dp).toPx() } + measurer.measure(label, labelStyle, maxLines = 1).size.width
        }
    }
    val widths = remember(openWidths, collapsed) {
        List(tabs.size) { Animatable(if (it == selected) openWidths[it] else collapsed) }
    }
    val pillStart = remember(widths) { Animatable(edge + collapsed * selected) }
    val pillEnd = remember(widths) { Animatable(edge + collapsed * selected + openWidths[selected]) }

    LaunchedEffect(widths, selected) {
        val start = edge + collapsed * selected
        val forward = start > pillStart.targetValue
        widths.forEachIndexed { i, width ->
            launch { width.animateTo(if (i == selected) openWidths[i] else collapsed, spring(PILL_DAMPING, (LEADING + TRAILING) / 2)) }
        }
        launch { pillStart.animateTo(start, spring(PILL_DAMPING, if (forward) TRAILING else LEADING)) }
        launch { pillEnd.animateTo(start + openWidths[selected], spring(PILL_DAMPING, if (forward) LEADING else TRAILING)) }
    }

    val fab by animateFloatAsState(if (showFab) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "fab")
    val pillColor = scheme.primary

    Layout(
        modifier = modifier.fillMaxWidth().padding(bottom = 12.dp).height(64.dp),
        content = {
            Layout(
                modifier = Modifier
                    .testTag("nav_bar")
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHighest)
                    .drawBehind {
                        val inset = EDGE.toPx()
                        val start = pillStart.value.coerceIn(2.dp.toPx(), size.width - COLLAPSED.toPx())
                        val end = pillEnd.value.coerceIn(start + 48.dp.toPx(), size.width - 2.dp.toPx())
                        val h = size.height - inset * 2
                        drawRoundRect(pillColor, Offset(start, inset), Size(end - start, h), CornerRadius(h / 2))
                    }
                    .selectableGroup(),
                content = {
                    tabs.forEachIndexed { i, (label, icon) ->
                        val isSelected = i == selected
                        val color by animateColorAsState(
                            when {
                                isSelected -> scheme.onPrimary
                                i in disabledTabs -> scheme.onSurface.copy(alpha = .38f)
                                else -> scheme.onSurfaceVariant
                            },
                            MaterialTheme.motionScheme.fastEffectsSpec(), label = "tab",
                        )
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .selectable(isSelected, role = Role.Tab) {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    onTabSelected(i)
                                }
                                .wrapContentWidth(Alignment.Start, unbounded = true)
                                .fillMaxHeight()
                                .padding(start = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(icon, null, Modifier.size(24.dp), tint = color)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                label, style = labelStyle, color = color, maxLines = 1, softWrap = false,
                                modifier = Modifier.graphicsLayer {
                                    val open = (widths[i].value - collapsed) / (openWidths[i] - collapsed)
                                    alpha = ((open - .35f) / .65f).coerceIn(0f, 1f)
                                },
                            )
                        }
                    }
                },
            ) { measurables, constraints ->
                val inset = EDGE.roundToPx()
                val h = constraints.maxHeight - inset * 2
                val placeables = measurables.mapIndexed { i, m ->
                    m.measure(Constraints.fixed(widths[i].value.roundToInt().coerceAtLeast(0), h))
                }
                layout(placeables.sumOf { it.width } + inset * 2, constraints.maxHeight) {
                    var x = inset
                    placeables.forEach {
                        it.placeRelative(x, inset)
                        x += it.width
                    }
                }
            }

            FloatingActionButton(
                onClick = {
                    if (showFab && fabEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                        onFabClick()
                    }
                },
                modifier = Modifier
                    .size(64.dp)
                    .graphicsLayer {
                        val s = .6f + .4f * fab
                        scaleX = s
                        scaleY = s
                        alpha = fab.coerceIn(0f, 1f) * (if (fabEnabled) 1f else .5f)
                    },
                shape = RoundedCornerShape(20.dp),
                containerColor = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
            ) { Icon(Icons.Rounded.Add, stringResource(R.string.add), Modifier.size(28.dp)) }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0)
        val bar = measurables[0].measure(loose)
        val gap = 12.dp.roundToPx()
        val shown = fab
        layout(constraints.maxWidth, constraints.maxHeight) {
            // The hidden button is not placed, so it can neither be tapped nor read out.
            val room = if (measurables.size > 1) measurables[1].measure(loose) else null
            val group = bar.width + ((gap + (room?.width ?: 0)) * shown)
            val x = ((constraints.maxWidth - group) / 2f).roundToInt()
            bar.placeRelative(x, 0)
            if (shown > .01f) room?.placeRelative(x + bar.width + gap, 0)
        }
    }
}
