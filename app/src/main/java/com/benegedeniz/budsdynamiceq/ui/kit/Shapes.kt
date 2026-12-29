@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.kit

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.ui.home.BUD_YAW_RANGE
import com.benegedeniz.budsdynamiceq.ui.home.EarbudArt
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.home.blendAt
import com.benegedeniz.budsdynamiceq.ui.home.drawBud
import com.benegedeniz.budsdynamiceq.ui.home.loadEarbuds
import com.benegedeniz.budsdynamiceq.ui.theme.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlinx.coroutines.launch

/** Seconds since this was first shown, updated every frame while [running]. Stands still with reduced motion. */
@Composable
fun rememberClock(running: Boolean = true): State<Float> {
    val clock = remember { mutableFloatStateOf(0f) }
    val still = LocalReduceMotion.current
    LaunchedEffect(running, still) {
        if (!running || still) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            clock.floatValue += ((now - last) / 1e9f).coerceIn(0f, .05f)
            last = now
        }
    }
    return clock
}

private val LOADING = listOf(RadialShape.Cookie9, RadialShape.Burst, RadialShape.Cookie4, RadialShape.Bloom, RadialShape.Cookie6)

/** The searching shape at time [t]: holds a form, then swings into the next one. Writes to [out], returns the turn. */
internal fun loadingAt(t: Float, out: FloatArray): Float {
    val f = t * 1.5f
    val i = floor(f).toInt()
    val u = f - i
    val e = if (u < .5f) 0f else 1f - (1f - (u - .5f) * 2f).pow(4)
    val a = LOADING[i.mod(LOADING.size)].radii
    val b = LOADING[(i + 1).mod(LOADING.size)].radii
    for (k in out.indices) out[k] = a[k] + (b[k] - a[k]) * e
    return (i + e) * .9f
}

internal fun DrawScope.drawShape(path: Path, radii: FloatArray, color: Color, radius: Float, turn: Float = 0f, center: Offset = this.center, alpha: Float = 1f) {
    RadialShape.trace(path, radii, center.x, center.y, radius, turn)
    drawPath(path, color, alpha)
}

/** A shape that springs into the next one whenever [shape] changes, with a small roll. */
@Composable
fun MorphShape(shape: RadialShape, color: Color, modifier: Modifier = Modifier, rollIn: Boolean = false, scale: Float = 1f) {
    val still = LocalReduceMotion.current
    val pair = remember { arrayOf(shape, shape) }
    val progress = remember { Animatable(1f) }
    val turn = remember { Animatable(if (rollIn && !still) -1.6f else 0f) }
    val size = remember { Animatable(if (rollIn && !still) .8f else 1f) }
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val shown by animateColorAsState(color, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "shape")
    LaunchedEffect(shape) {
        if (rollIn) {
            launch { size.animateTo(1f, spring(.45f, 260f)) }
            launch { turn.animateTo(0f, spring(.6f, 160f)) }
        }
        if (pair[1] !== shape) {
            pair[0] = pair[1]
            pair[1] = shape
            progress.snapTo(0f)
            if (!still) launch { turn.animateTo(turn.targetValue + .7f, spring(.6f, 160f)) }
            progress.animateTo(1f, spatial)
        }
    }
    val radii = remember { FloatArray(RadialShape.POINTS) }
    val path = remember { Path() }
    Canvas(modifier) {
        blendAt(pair.asList(), progress.value, radii)
        drawShape(path, radii, shown, min(this.size.width, this.size.height) / 2 * .92f * size.value * scale, turn.value)
    }
}

/** A tinted shape with something in the middle. */
@Composable
fun Blob(shape: RadialShape, size: Dp, color: Color, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        MorphShape(shape, color, Modifier.fillMaxSize())
        content()
    }
}

@Composable
fun IconBlob(shape: RadialShape, size: Dp, color: Color, icon: ImageVector, tint: Color, modifier: Modifier = Modifier, iconSize: Dp = size * .42f) =
    Blob(shape, size, color, modifier) { Icon(icon, null, Modifier.size(iconSize), tint = tint) }

@Composable
fun rememberEarbudArt(finish: BudsFinish?): State<EarbudArt?> {
    val resources = LocalContext.current.resources
    return produceState<EarbudArt?>(null, finish) {
        if (finish != null) value = loadEarbuds(resources, finish)
    }
}

/** A stage unit is 1/190 of the pair's height, the same proportions as the design. */
internal fun DrawScope.drawPair(art: EarbudArt, u: Float, yaw: Float, left: Float = 1f, right: Float = 1f, spread: Float = 0f, alpha: Float = 1f) {
    val c = center
    drawBud(art.left, Offset(c.x - (50f + spread) * u, c.y - 24f * u), u, yaw, left * alpha)
    drawBud(art.right, Offset(c.x + (52f + spread) * u, c.y + 26f * u), u, yaw, right * alpha)
}

/**
 * The user's own earbuds on a shape. Drag sideways to turn them; they swing back when let go.
 * [height] is the stage, [scale] the size of the pair on it.
 */
@Composable
fun EarbudStage(
    finish: BudsFinish?, shape: RadialShape?, color: Color, height: Dp, modifier: Modifier = Modifier,
    scale: Float = 1f, left: Float = 1f, right: Float = 1f, shapeSize: Dp = height * .95f, alpha: Float = 1f, turns: Boolean = true,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val still = LocalReduceMotion.current
    val art by rememberEarbudArt(finish)
    val yaw = remember { Animatable(if (still || !turns) 0f else -.55f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(art != null) { if (art != null) yaw.animateTo(0f, spring(.45f, 120f)) }
    Box(
        modifier.fillMaxWidth().height(height).then(
            if (!turns) Modifier else Modifier.pointerInput(Unit) {
                val release = { scope.launch { yaw.animateTo(0f, spring(.45f, 120f)) } }
                detectHorizontalDragGestures(onDragEnd = { release() }, onDragCancel = { release() }) { change, amount ->
                    change.consume()
                    scope.launch { yaw.snapTo((yaw.value + amount / 170.dp.toPx()).coerceIn(-BUD_YAW_RANGE, BUD_YAW_RANGE)) }
                }
            }
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (shape != null) MorphShape(shape, color, Modifier.size(shapeSize), rollIn = turns)
        Canvas(Modifier.fillMaxSize()) { art?.let { drawPair(it, 1.dp.toPx() * scale, yaw.value, left, right, alpha = alpha) } }
        overlay()
    }
}

// ---- Models ----

/** Small picture of a pair, for lists. */
@get:DrawableRes
val BudsModel.picture: Int?
    get() = when (this) {
        BudsModel.BUDS -> R.drawable.model_buds_black
        BudsModel.BUDS_PLUS -> R.drawable.model_buds_plus_deep_blue
        BudsModel.BUDS_LIVE -> R.drawable.model_buds_live_bronze
        BudsModel.BUDS_PRO -> R.drawable.model_buds_pro_violet
        BudsModel.BUDS_2 -> R.drawable.model_buds_2_olive
        BudsModel.BUDS_2_PRO -> R.drawable.model_buds_2_pro_violet
        BudsModel.BUDS_FE -> R.drawable.model_buds_fe_graphite
        BudsModel.BUDS_CORE -> R.drawable.model_buds_core_white
        BudsModel.BUDS_ON -> R.drawable.model_buds_on_black
        BudsModel.BUDS_3 -> R.drawable.model_buds_3_silver
        BudsModel.BUDS_3_PRO -> R.drawable.model_buds_3_pro_silver
        BudsModel.BUDS_3_FE -> R.drawable.model_buds_3_fe_gray
        BudsModel.BUDS_4 -> R.drawable.model_buds_4_white
        BudsModel.BUDS_4_PRO -> R.drawable.model_buds_4_pro_black
        BudsModel.SOUNDCORE_P20I -> R.drawable.model_soundcore_p20i_black
        BudsModel.SOUNDCORE_P30I -> R.drawable.model_soundcore_p30i_white
        BudsModel.SOUNDCORE_LIBERTY_4_NC -> R.drawable.model_soundcore_liberty_4_nc_white
        BudsModel.SOUNDCORE_LIBERTY_5 -> R.drawable.model_soundcore_liberty_5_black
        BudsModel.SOUNDCORE_OTHER, BudsModel.UNKNOWN -> null
    }

/** Oldest to newest, the order people know them in; Galaxy Buds first, then Soundcore. */
val MODELS_IN_ORDER = listOf(
    BudsModel.BUDS, BudsModel.BUDS_PLUS, BudsModel.BUDS_LIVE, BudsModel.BUDS_PRO, BudsModel.BUDS_2, BudsModel.BUDS_2_PRO,
    BudsModel.BUDS_FE, BudsModel.BUDS_3, BudsModel.BUDS_3_PRO, BudsModel.BUDS_CORE, BudsModel.BUDS_3_FE, BudsModel.BUDS_4, BudsModel.BUDS_4_PRO,
    BudsModel.BUDS_ON,
    BudsModel.SOUNDCORE_P20I, BudsModel.SOUNDCORE_LIBERTY_4_NC, BudsModel.SOUNDCORE_P30I, BudsModel.SOUNDCORE_LIBERTY_5,
)

internal const val TURN = (2 * PI).toFloat()
