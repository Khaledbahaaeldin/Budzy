@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.sound

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.data.model.CustomEqualizer
import com.benegedeniz.budsdynamiceq.ui.theme.LocalReduceMotion
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Gains reach from -[max] to [max] and move in [step]s; [format] says one in dB. */
class GainScale(val max: Int, val step: Int, val format: (Int) -> String) {
    fun snap(gain: Float) = (gain / step).roundToInt() * step
}

private val WHOLE = GainScale(CustomEqualizer.GAIN_MAX, 1, CustomEqualizer::formatGain)

/**
 * One spring per band, so a new set of gains ripples across the curve from bass to treble. [names] are what screen readers say.
 * With [grab], only a finger that lands this close to a handle takes it, so a page with several curves still scrolls.
 */
@Composable
fun GainCurve(
    bands: List<Int>, labels: List<String>, names: List<String>, editable: Boolean, ink: Color, paper: Color, height: Dp = 230.dp,
    scale: GainScale = WHOLE, grab: Dp? = null, onHold: (Boolean) -> Unit = {}, onBand: (Int, Int) -> Unit,
) {
    val still = LocalReduceMotion.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val gains = remember { List(labels.size) { Animatable(bands[it].toFloat()) } }
    var held by remember { mutableIntStateOf(-1) }
    val current by rememberUpdatedState(bands)
    val change by rememberUpdatedState(onBand)
    val hold by rememberUpdatedState(onHold)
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
    val limit = scale.max.toFloat()
    Box(
        Modifier.fillMaxWidth().height(height).then(
            if (!editable) Modifier else Modifier.pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val band = (down.position.x / size.width * gains.size).toInt().coerceIn(0, gains.lastIndex)
                    val away = down.position.y - size.height * share(gains[band].value, limit)
                    if (grab != null && abs(away) > grab.toPx()) return@awaitEachGesture
                    // A handle that was grabbed beside its middle stays where it is under the finger.
                    val offset = if (grab != null) away else 0f
                    fun follow(y: Float) {
                        val exact = ((.5f - (y - offset) / size.height) / REACH * limit).coerceIn(-limit, limit)
                        scope.launch { gains[band].snapTo(exact) }
                        val snapped = scale.snap(exact)
                        if (snapped != current[band]) {
                            haptics.performHapticFeedback(if (snapped == 0) HapticFeedbackType.SegmentTick else HapticFeedbackType.SegmentFrequentTick)
                            change(band, snapped)
                        }
                    }
                    held = band
                    hold(true)
                    down.consume()
                    try {
                        if (grab == null) follow(down.position.y)
                        drag(down.id) {
                            it.consume()
                            follow(it.position.y)
                        }
                    } finally {
                        held = -1
                        hold(false)
                        scope.launch { gains[band].animateTo(current[band].toFloat(), spec) }
                    }
                }
            }
        ),
    ) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
            val step = size.width / gains.size
            fun y(i: Int) = size.height * share(gains[i.coerceIn(0, gains.lastIndex)].value, limit)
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
        Row(Modifier.fillMaxSize()) {
            bands.forEachIndexed { i, gain ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().semantics {
                        contentDescription = names[i]
                        stateDescription = "${scale.format(gain)} dB"
                        if (editable) {
                            progressBarRangeInfo = ProgressBarRangeInfo(gain.toFloat(), -limit..limit, 2 * scale.max / scale.step - 1)
                            setProgress { onBand(i, scale.snap(it.coerceIn(-limit, limit))); true }
                        }
                    }
                )
            }
        }
    }
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        labels.forEachIndexed { i, label ->
            Text(
                if (i == held) scale.format(bands[i]) else label, Modifier.weight(1f), color = ink, textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), fontWeight = if (i == held) FontWeight.Black else FontWeight.Medium,
            )
        }
    }
}

/** Share of the height that the largest gain reaches. */
private const val REACH = .42f

/** Where a gain lies from the top, a little past the largest one at most. */
private fun share(gain: Float, max: Float) = .5f - (gain / max * REACH).coerceIn(-.47f, .47f)
