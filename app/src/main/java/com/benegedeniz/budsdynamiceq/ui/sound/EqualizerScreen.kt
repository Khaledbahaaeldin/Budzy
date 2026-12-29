@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.sound

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.CustomEqualizer
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.ui.kit.Choice
import com.benegedeniz.budsdynamiceq.ui.kit.ChoiceGrid
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.SMALL
import com.benegedeniz.budsdynamiceq.ui.kit.display
import com.benegedeniz.budsdynamiceq.ui.rules.RulesViewModel
import com.benegedeniz.budsdynamiceq.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val CUSTOM = listOf(EqPreset.CUSTOM_1, EqPreset.CUSTOM_2, EqPreset.CUSTOM_3)

@Composable
fun EqualizerScreen(viewModel: RulesViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler { onBack() }
    val state by viewModel.uiState.collectAsState()
    val custom1 by viewModel.customEqBands1.collectAsState()
    val custom2 by viewModel.customEqBands2.collectAsState()
    val custom3 by viewModel.customEqBands3.collectAsState()
    val byRule = state.lastMatchedRule?.preset?.takeIf { it != EqPreset.DEFAULT && it != EqPreset.IGNORE }
    EqualizerContent(
        preset = byRule ?: state.manualPreset ?: EqPreset.NORMAL,
        custom = listOf(custom1, custom2, custom3),
        canShape = state.effectiveModel.supportsCustomEqualizer,
        isConnected = state.isConnected,
        isByRule = byRule != null,
        onPreset = viewModel::setManualPreset,
        onBands = viewModel::setCustomEqBands,
        onBack = onBack,
        modifier = modifier,
        model = state.effectiveModel,
        isHearIdOn = state.isHearIdOn,
    )
}

@Composable
fun EqualizerContent(
    preset: EqPreset, custom: List<List<Int>>, canShape: Boolean, isConnected: Boolean, isByRule: Boolean,
    onPreset: (EqPreset) -> Unit, onBands: (EqPreset, List<Int>) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier,
    model: BudsModel = BudsModel.UNKNOWN, isHearIdOn: Boolean = false,
) {
    val isSoundcore = model.brand == BudsBrand.SOUNDCORE
    val slot = CUSTOM.indexOf(preset)
    val saved = if (slot >= 0) CustomEqualizer.clamp(custom[slot]) else CustomEqualizer.previewBands(preset, CustomEqualizer.FLAT, model)
    val editable = slot >= 0 && canShape && isConnected
    // What the finger has drawn but the earbuds have not stored yet.
    var draft by remember(preset) { mutableStateOf<List<Int>?>(null) }
    val bands = draft ?: saved
    LaunchedEffect(draft) {
        val drawn = draft ?: return@LaunchedEffect
        delay(250)
        onBands(preset, drawn)
    }
    val presets = remember(model, canShape) {
        if (isSoundcore) EqPreset.entries.filter { it.isFor(model) && it != EqPreset.DEFAULT && it != EqPreset.IGNORE }
        else CustomEqualizer.WEARABLE_PRESETS + if (canShape) CUSTOM else emptyList()
    }
    val labels = CustomEqualizer.labels(model)
    val scheme = MaterialTheme.colorScheme

    Page(stringResource(R.string.equalizer), modifier, onBack = onBack) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(scheme.tertiaryContainer).padding(top = 22.dp, bottom = 16.dp)
                .alpha(if (isConnected) 1f else .5f),
        ) {
            Text(stringResource(preset.displayNameRes), style = display(38), color = scheme.onTertiaryContainer, modifier = Modifier.padding(horizontal = 24.dp))
            key(labels) {
                Curve(bands, labels, editable, scheme.onTertiaryContainer, scheme.tertiaryContainer) { band, gain ->
                    draft = bands.toMutableList().also { it[band] = gain }
                }
            }
        }
        if (isHearIdOn) Text(
            stringResource(R.string.eq_hear_id), style = SMALL, color = scheme.onSecondaryContainer,
            modifier = Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(scheme.secondaryContainer).padding(horizontal = 18.dp, vertical = 14.dp),
        )
        ChoiceGrid(
            presets.map { Choice(stringResource(it.displayNameRes)) }, presets.indexOf(preset), { onPreset(presets[it]) },
            Modifier.padding(top = 16.dp), enabled = isConnected && !isByRule,
        )
        Text(
            stringResource(
                when {
                    isByRule -> R.string.eq_rule_hint
                    editable -> R.string.eq_drag_hint
                    canShape -> R.string.eq_pick_custom_hint
                    isSoundcore -> R.string.eq_stored_hint
                    else -> R.string.eq_preset_hint
                }
            ),
            style = SMALL, color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp, vertical = 16.dp),
        )
    }
}

/** One spring per band, so a new preset ripples across the curve from bass to treble. */
@Composable
private fun Curve(bands: List<Int>, labels: List<String>, editable: Boolean, ink: Color, paper: Color, onBand: (Int, Int) -> Unit) {
    val still = LocalReduceMotion.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val gains = remember { List(labels.size) { Animatable(bands[it].toFloat()) } }
    var held by remember { mutableIntStateOf(-1) }
    val current by rememberUpdatedState(bands)
    val change by rememberUpdatedState(onBand)
    LaunchedEffect(bands) {
        gains.forEachIndexed { i, gain ->
            if (i == held) return@forEachIndexed
            launch {
                if (still) gain.snapTo(bands[i].toFloat())
                else if (gain.targetValue != bands[i].toFloat() || gain.value != bands[i].toFloat()) {
                    if (held < 0) delay(i * 16L)
                    gain.animateTo(bands[i].toFloat(), spec)
                }
            }
        }
    }
    val handles by animateFloatAsState(if (editable) 1f else 0f, spec, label = "handles")
    val line = remember { Path() }
    val fill = remember { Path() }
    Box(
        Modifier.fillMaxWidth().height(230.dp).then(
            if (!editable) Modifier else Modifier.pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val band = (down.position.x / size.width * gains.size).toInt().coerceIn(0, gains.lastIndex)
                    fun follow(y: Float) {
                        val exact = ((.5f - y / size.height) / REACH * CustomEqualizer.GAIN_MAX).coerceIn(-10f, 10f)
                        scope.launch { gains[band].snapTo(exact) }
                        val whole = exact.roundToInt()
                        if (whole != current[band]) {
                            haptics.performHapticFeedback(if (whole == 0) HapticFeedbackType.SegmentTick else HapticFeedbackType.SegmentFrequentTick)
                            change(band, whole)
                        }
                    }
                    held = band
                    down.consume()
                    follow(down.position.y)
                    drag(down.id) {
                        it.consume()
                        follow(it.position.y)
                    }
                    held = -1
                    scope.launch { gains[band].animateTo(current[band].toFloat(), spec) }
                }
            }
        ),
    ) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
            val step = size.width / gains.size
            fun y(i: Int) = size.height * (.5f - gains[i.coerceIn(0, gains.lastIndex)].value / CustomEqualizer.GAIN_MAX * REACH)
            fun x(i: Int) = step * (i + .5f)
            drawLine(ink.copy(alpha = .22f), Offset(x(0), size.height / 2), Offset(x(gains.lastIndex), size.height / 2), 1.5.dp.toPx())
            line.rewind()
            line.moveTo(x(0), y(0))
            for (i in 0 until gains.lastIndex) line.cubicTo(
                x(i) + step / 3, y(i) + (y(i + 1) - y(i - 1)) / 6, x(i + 1) - step / 3, y(i + 1) - (y(i + 2) - y(i)) / 6, x(i + 1), y(i + 1),
            )
            fill.rewind()
            fill.addPath(line)
            fill.lineTo(x(gains.lastIndex), size.height)
            fill.lineTo(x(0), size.height)
            fill.close()
            drawPath(fill, ink, alpha = .14f)
            drawPath(line, ink, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
            if (handles > .01f) gains.indices.forEach { i ->
                val r = (if (i == held) 15.dp else 11.dp).toPx() * handles.coerceIn(0f, 1.2f)
                drawCircle(ink, r, Offset(x(i), y(i)))
                drawCircle(paper, r * .45f, Offset(x(i), y(i)))
            }
        }
        // The canvas cannot be read aloud, so each band is also a slider for screen readers.
        if (editable) Row(Modifier.fillMaxSize()) {
            bands.forEachIndexed { i, gain ->
                val name = stringResource(R.string.eq_band, labels[i])
                Box(
                    Modifier.weight(1f).fillMaxHeight().semantics {
                        contentDescription = name
                        stateDescription = "${CustomEqualizer.formatGain(gain)} dB"
                        progressBarRangeInfo = ProgressBarRangeInfo(gain.toFloat(), -10f..10f, 19)
                        setProgress { onBand(i, it.roundToInt().coerceIn(-10, 10)); true }
                    }
                )
            }
        }
    }
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        labels.forEachIndexed { i, label ->
            Text(
                if (i == held) CustomEqualizer.formatGain(bands[i]) else label, Modifier.weight(1f), color = ink, textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), fontWeight = if (i == held) FontWeight.Black else FontWeight.Medium,
            )
        }
    }
}

/** Share of the height that ten steps of gain reach. */
private const val REACH = .42f
