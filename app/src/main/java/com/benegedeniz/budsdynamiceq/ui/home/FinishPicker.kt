@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import com.benegedeniz.budsdynamiceq.ui.theme.LocalReduceMotion
import kotlinx.coroutines.launch

/** Asks which colour the pair is. Swiping it away keeps the colour Home already shows, so it never asks twice. */
@Composable
fun FinishSheet(buds: BudsUiState, onPick: (BudsFinish) -> Unit, onClose: () -> Unit) {
    val current = buds.finish ?: return
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var choice by remember(buds.effectiveModel) { mutableStateOf<BudsFinish?>(null) }
    val selected = choice ?: current
    ModalBottomSheet(
        onDismissRequest = {
            if (buds.needsFinish) onPick(current)
            onClose()
        },
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        FinishPicker(
            finishes = remember(buds.effectiveModel) { BudsFinish.of(buds.effectiveModel) },
            selected = selected,
            reported = buds.ownFinish,
            onSelect = { choice = it },
            onDone = {
                onPick(selected)
                scope.launch { sheet.hide() }.invokeOnCompletion { onClose() }
            },
        )
    }
}

@Composable
internal fun FinishPicker(
    finishes: List<BudsFinish>,
    selected: BudsFinish,
    reported: BudsFinish?,
    onSelect: (BudsFinish) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.finish_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
            color = scheme.onSurface, modifier = Modifier.semantics { heading() },
        )
        FinishPreview(selected, finishes.indexOf(selected), Modifier.fillMaxWidth().height(232.dp))
        Column(
            Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(selected.nameRes), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, color = scheme.onSurface,
            )
            Text(
                stringResource(if (selected == reported) R.string.finish_detected else R.string.finish_later),
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(16.dp))
        FlowRow(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            // Two even rows once one gets crowded.
            maxItemsInEachRow = if (finishes.size > 5) (finishes.size + 1) / 2 else 5,
        ) {
            finishes.forEach { Swatch(it, it == selected) { onSelect(it) } }
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onDone, shapes = ButtonDefaults.shapes(),
            modifier = Modifier.heightIn(min = 56.dp).widthIn(min = 200.dp).testTag("finish_done"),
        ) { Text(stringResource(R.string.done), style = MaterialTheme.typography.titleMedium) }
    }
}

/** The pair in the chosen colour. A new colour washes over the old one while the earbuds swing towards its swatch. */
@Composable
private fun FinishPreview(finish: BudsFinish, index: Int, modifier: Modifier) {
    val resources = LocalContext.current.resources
    val reduceMotion = LocalReduceMotion.current
    val blob = MaterialTheme.colorScheme.primaryContainer
    val path = remember { Path() }
    var art by remember { mutableStateOf<EarbudArt?>(null) }
    var before by remember { mutableStateOf<EarbudArt?>(null) }
    var lastIndex by remember { mutableStateOf(index) }
    val wash = remember { Animatable(0f) }
    val yaw = remember { Animatable(0f) }
    val spin = remember { Animatable(0f) }
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    LaunchedEffect(finish) {
        val next = loadEarbuds(resources, finish)
        val step = (index - lastIndex).coerceIn(-1, 1)
        lastIndex = index
        before = art
        wash.snapTo(0f)
        art = next
        launch { wash.animateTo(1f, effects) }
        if (step != 0 && !reduceMotion) {
            launch { yaw.animateTo(0f, spring(.35f, 90f), initialVelocity = step * 5f) }
            launch { spin.animateTo(spin.targetValue + step * .7f, spring(.6f, 120f)) }
        }
    }

    Canvas(modifier) {
        // Same proportions as the hero on Home: earbuds are drawn on a stage 300 units wide.
        val u = size.height / 232f
        val cx = size.width / 2
        val cy = size.height / 2
        RadialShape.trace(path, RadialShape.Cookie9.radii, cx, cy, 98f * u, rotation = spin.value)
        drawPath(path, blob)
        fun pair(buds: EarbudArt, alpha: Float) {
            drawBud(buds.left, Offset(cx - 58f * u, cy - 14f * u), u, yaw.value, alpha)
            drawBud(buds.right, Offset(cx + 58f * u, cy + 16f * u), u, yaw.value, alpha)
        }
        before?.takeIf { wash.value < 1f }?.let { pair(it, 1f) }
        art?.let { pair(it, wash.value.coerceIn(0f, 1f)) }
    }
}

private val SWATCH_SHAPES = listOf(RadialShape.Circle, RadialShape.Cookie9)

/** A paint chip that blooms into a cookie and gains a ring when chosen. */
@Composable
internal fun Swatch(finish: BudsFinish, isSelected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val chosen by animateFloatAsState(if (isSelected) 1f else 0f, spatial, label = "chosen")
    val press by animateFloatAsState(if (pressed) 1f else 0f, spatial, label = "press")
    val radii = remember { FloatArray(RadialShape.POINTS) }
    val path = remember { Path() }
    val name = stringResource(finish.nameRes)
    Canvas(
        Modifier
            .size(60.dp)
            .testTag("finish_${finish.name}")
            .semantics { contentDescription = name }
            .selectable(isSelected, source, ripple(bounded = false, radius = 28.dp), role = Role.RadioButton) {
                if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            },
    ) {
        val cx = size.width / 2
        val cy = size.height / 2
        blendAt(SWATCH_SHAPES, chosen, radii)
        val turn = chosen * .35f
        val radius = (20.dp.toPx() - 2.dp.toPx() * press)
        RadialShape.trace(path, radii, cx, cy, radius, turn)
        clipPath(path) {
            val band = radius * 2.2f / finish.colors.size
            finish.colors.forEachIndexed { i, color ->
                // A hair wider than its band, so no seam shows between neighbours.
                drawRect(Color(color), Offset(cx - radius * 1.1f + band * i, cy - radius * 1.1f), Size(band + 1f, radius * 2.2f))
            }
        }
        drawPath(path, scheme.outline.copy(alpha = .6f), style = Stroke(1.dp.toPx()))
        if (chosen > .01f) {
            RadialShape.trace(path, radii, cx, cy, radius + 5.dp.toPx() * chosen, turn)
            drawPath(path, scheme.primary.copy(alpha = chosen.coerceIn(0f, 1f)), style = Stroke(3.dp.toPx()))
        }
    }
}
