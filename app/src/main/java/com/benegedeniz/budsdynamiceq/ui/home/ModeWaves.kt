@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** How tall the wave on a mode's button is: the share of outside sound that gets in. */
internal fun soundLetIn(mode: NoiseControlMode): Float = when (mode) {
    NoiseControlMode.NOISE_CANCELLATION -> .02f
    NoiseControlMode.ADAPTIVE -> .2f
    NoiseControlMode.TRANSPARENT -> 1f
    else -> .45f
}

/** What changes with the number of buttons: four leave less room for the open one. */
private class WaveSizes(val closed: Dp, val icon: Dp, val name: Dp, val top: Dp, val text: Int, val wave: Dp)

private val ROOMY = WaveSizes(66.dp, 34.dp, 58.dp, 14.dp, 21, 60.dp)
private val TIGHT = WaveSizes(50.dp, 24.dp, 44.dp, 17.dp, 17, 46.dp)
private val GAP = 6.dp

@Stable
private class WaveCell(open: Float) {
    val open = Animatable(open)
    val press = Animatable(0f)
}

/** The chosen mode stands wide open with its name and the sound it lets in; the others wait as icons. */
@Composable
fun ModeWaves(
    modes: List<NoiseControlMode>,
    selected: NoiseControlMode,
    canUse: (NoiseControlMode) -> Boolean,
    onSelect: (NoiseControlMode) -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val sizes = if (modes.size > 3) TIGHT else ROOMY
    val cells = remember(modes) { modes.map { WaveCell(if (it == selected) 1f else 0f) } }
    val openWidth = maxWidth - (sizes.closed + GAP) * (modes.size - 1)
    val clock = rememberDrift(isActive, selected)
    Layout(
        modifier = Modifier.fillMaxWidth().height((64 + 14 * LocalDensity.current.fontScale).dp).selectableGroup(),
        content = {
            modes.forEachIndexed { i, mode ->
                val source = remember(mode) { MutableInteractionSource() }
                val isPressed by source.collectIsPressedAsState()
                val enabled = canUse(mode)
                LaunchedEffect(cells[i], mode == selected) { cells[i].open.animateTo(if (mode == selected) 1f else 0f, spring(.62f, 420f)) }
                LaunchedEffect(cells[i], isPressed && enabled) { cells[i].press.animateTo(if (isPressed && enabled) 1f else 0f, spring(.6f, 800f)) }
                WaveButton(mode, mode == selected, enabled, source, cells[i], sizes, openWidth, clock) { onSelect(mode) }
            }
        },
    ) { measurables, constraints ->
        val gap = GAP.roundToPx()
        val closed = sizes.closed.toPx()
        val room = constraints.maxWidth - gap * (measurables.size - 1f)
        val pushes = cells.map { 12.dp.toPx() * it.press.value }
        val opens = cells.map { it.open.value.coerceAtLeast(0f) }
        val share = (room - closed * cells.size - pushes.sum()) / opens.sum().coerceAtLeast(.01f)
        var x = 0f
        var edge = 0
        val placeables = measurables.mapIndexed { i, m ->
            x += closed + pushes[i] + opens[i] * share
            val width = (x.roundToInt() - edge).coerceAtLeast(0)
            edge += width
            m.measure(Constraints.fixed(width, constraints.maxHeight))
        }
        layout(constraints.maxWidth, constraints.maxHeight) {
            var left = 0
            placeables.forEach {
                it.placeRelative(left, 0)
                left += it.width + gap
            }
        }
    }
}

@Composable
private fun WaveButton(
    mode: NoiseControlMode, isSelected: Boolean, enabled: Boolean, source: MutableInteractionSource, cell: WaveCell, sizes: WaveSizes, openWidth: Dp, clock: State<Float>, onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val container by animateColorAsState(if (isSelected) scheme.primary else scheme.surface, effects, label = "container")
    val content by animateColorAsState(if (isSelected) scheme.onPrimary else scheme.onSurfaceVariant, effects, label = "content")
    val label = stringResource(mode.displayNameRes)
    val path = remember { Path() }
    val isOpening by remember(cell) { derivedStateOf { cell.open.value > .05f } }
    Box(
        Modifier
            .testTag("mode_${mode.name}")
            .semantics { contentDescription = label }
            .graphicsLayer {
                shape = RoundedCornerShape(lerp(22.dp, 39.dp, cell.open.value).coerceAtLeast(12.dp))
                clip = true
                alpha = if (enabled) 1f else .5f
            }
            .drawBehind {
                drawRect(container)
                val shown = ((cell.open.value - .4f) / .6f).coerceIn(0f, 1f)
                if (shown > 0f) drawSound(path, sizes.wave.toPx(), size.width - 20.dp.toPx(), size.height - 23.dp.toPx(), soundLetIn(mode), clock.value, scheme.onPrimary.copy(alpha = .55f * shown))
            }
            .selectable(isSelected, source, ripple(), enabled = enabled, role = Role.RadioButton) {
                if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            },
    ) {
        Icon(
            modeIcon(mode), null, tint = content,
            modifier = Modifier.layout { measurable, constraints ->
                val icon = measurable.measure(Constraints())
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val middle = lerp((constraints.maxWidth / 2f).toDp(), sizes.icon, cell.open.value).toPx()
                    icon.place((middle - icon.width / 2f).roundToInt(), (constraints.maxHeight - icon.height) / 2)
                }
            }.size(28.dp),
        )
        // Measured at its final width from the start, so the name never reflows while the button opens.
        if (isOpening) Text(
            label, color = content, maxLines = 1, softWrap = false, style = MaterialTheme.typography.titleLarge.copy(lineHeight = 1.15.em), fontWeight = FontWeight.ExtraBold,
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = sizes.text.sp, stepSize = 1.sp),
            modifier = Modifier.clearAndSetSemantics {}.layout { measurable, constraints ->
                val name = measurable.measure(Constraints(maxWidth = (openWidth - sizes.name - 12.dp).roundToPx().coerceAtLeast(0)))
                layout(constraints.maxWidth, constraints.maxHeight) { name.place(sizes.name.roundToPx(), sizes.top.roundToPx()) }
            }.graphicsLayer { alpha = ((cell.open.value - .4f) / .6f).coerceIn(0f, 1f) },
        )
    }
}

/** A line between two points that swings as far as [share] of the sound outside. */
private fun DrawScope.drawSound(path: Path, from: Float, to: Float, y: Float, share: Float, t: Float, color: Color) {
    if (to - from < 24.dp.toPx()) return
    val u = 1.dp.toPx()
    path.rewind()
    var x = from
    while (true) {
        val end = (min(x - from, to - x) / (20f * u)).coerceIn(0f, 1f)
        val d = x / u
        val swing = 9f * u * share * end * (.65f * sin(d * .085f - t * 3f) + .35f * sin(d * .04f - t * 1.7f))
        if (x == from) path.moveTo(x, y + swing) else path.lineTo(x, y + swing)
        if (x >= to) break
        x = (x + 3f * u).coerceAtMost(to)
    }
    drawPath(path, color, style = Stroke(4f * u, cap = StrokeCap.Round))
}
