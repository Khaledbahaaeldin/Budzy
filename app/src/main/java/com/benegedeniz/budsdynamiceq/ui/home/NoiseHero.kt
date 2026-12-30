@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.home

import android.content.res.Resources
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import com.benegedeniz.budsdynamiceq.ui.theme.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// The hero is laid out on a 290-unit tall stage, whatever its real size.
private const val STAGE = 290f
private const val BLOB_RADIUS = 118f

/** What the shape gives up for the battery ring, and how far outside it the ring runs. */
private const val RING_ROOM = 10f
private const val RING_DISTANCE = 17f
private const val DRAG_PER_MODE = 130f

/** How far towards a mode the shape must be before it is the one aimed at. */
private const val AIM_AT = .56f

/** The shape follows a finger past the last mode it can reach less and less, and never as far as the next one. */
private fun give(past: Float) = .32f * past / (past + 1f)

private const val BUD_COLUMNS = 5
private const val BUD_FRAME_PX = 416
private const val BUD_FRAMES = 15
private const val BUD_REST_FRAME = 7
internal const val BUD_YAW_RANGE = .6f
internal const val BUD_SIZE = 180f

/** Seconds of drifting before the wave settles, so an untouched screen stops drawing frames. */
private const val DRIFT_SECONDS = 14f

class EarbudArt(val left: ImageBitmap, val right: ImageBitmap)

internal suspend fun loadEarbuds(resources: Resources, finish: BudsFinish) = withContext(Dispatchers.IO) {
    EarbudArt(ImageBitmap.imageResource(resources, finish.left), ImageBitmap.imageResource(resources, finish.right))
}

/** How much outside noise reaches the ear, as the height of the wave inside the shape. */
private fun noiseInside(mode: NoiseControlMode, ambientLevel: Float): Float = when (mode) {
    NoiseControlMode.NOISE_CANCELLATION -> .02f
    NoiseControlMode.ADAPTIVE -> .2f
    NoiseControlMode.TRANSPARENT -> .7f + .6f * ambientLevel
    else -> .45f
}

/**
 * The noise mode as an object: outside noise is a wave, the shape in the middle is what your ears get.
 * Drag it sideways to change the mode; the finger owns the shape and its release speed carries into the spring.
 * One drag reaches the mode next door and no further. [aimed] is the mode it would land on, shown before the finger lifts.
 *
 * It repeats what the mode buttons say and do, so it stays out of the accessibility tree.
 */
@Composable
fun NoiseHero(
    state: BudsUiState,
    modes: List<NoiseControlMode>,
    isActive: Boolean,
    aimed: NoiseControlMode?,
    onAim: (NoiseControlMode?) -> Unit,
    onSelect: (NoiseControlMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val reduceMotion = LocalReduceMotion.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val mode = if (state.isConnected) aimed ?: state.currentMode else NoiseControlMode.OFF
    val index = (if (state.isConnected) modes.indexOf(state.currentMode) else modes.indexOf(NoiseControlMode.OFF)).coerceAtLeast(0)
    val currentIndex by rememberUpdatedState(index)
    val currentState by rememberUpdatedState(state)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentAimed by rememberUpdatedState(aimed)
    val currentOnAim by rememberUpdatedState(onAim)

    val position = remember(modes) { Animatable(index.toFloat()) }
    val spin = remember { Animatable(0f) }
    val yaw = remember { Animatable(0f) }
    val arrival = remember { Animatable(if (reduceMotion) 1f else 0f) }
    var isDragging by remember { mutableStateOf(false) }
    var nudges by remember { mutableIntStateOf(0) }

    LaunchedEffect(position, index) {
        if (isDragging) return@LaunchedEffect
        currentOnAim(null)
        val change = index - position.targetValue
        if (change != 0f && !reduceMotion) {
            launch { spin.animateTo(spin.targetValue + change * 4f * PI.toFloat() / 9f, spring(.7f, 120f)) }
            launch { yaw.animateTo(0f, spring(.35f, 90f), initialVelocity = -change.coerceIn(-1f, 1f) * 5f) }
        }
        position.animateTo(index.toFloat(), motion.defaultSpatialSpec())
    }

    val finish = state.finish.takeIf { state.isConnected }
    val showArt = finish != null
    val context = LocalContext.current
    val art by produceState<EarbudArt?>(null, finish) {
        if (finish != null) value = loadEarbuds(context.resources, finish)
    }
    LaunchedEffect(art != null) {
        if (art != null) arrival.animateTo(1f, spring(.62f, 170f))
    }

    val clock = rememberDrift(isActive, nudges, mode, state.isConnected)

    val leftBattery = state.leftBattery
    val rightBattery = state.rightBattery
    val levelSpring = spring<Float>(.75f, 120f)
    val ring by animateFloatAsState(if (state.hasBattery) 1f else 0f, motion.defaultSpatialSpec(), label = "ring")
    val leftLevel by animateFloatAsState(if (state.hasBattery) leftBattery.level else 0f, levelSpring, label = "leftLevel")
    val rightLevel by animateFloatAsState(if (state.hasBattery) rightBattery.level else 0f, levelSpring, label = "rightLevel")

    val ambientLevel = state.ambientSoundVolume / state.effectiveModel.maxAmbientVolume.coerceAtLeast(1).toFloat()
    val gain by animateFloatAsState(
        if (state.isConnected) noiseInside(mode, ambientLevel) else 1f, motion.slowSpatialSpec(), label = "noiseInside",
    )
    val blobColor by animateColorAsState(
        when {
            !state.isConnected -> scheme.surfaceContainerHighest
            mode == NoiseControlMode.NOISE_CANCELLATION -> scheme.primary
            mode == NoiseControlMode.ADAPTIVE -> scheme.tertiaryContainer
            mode == NoiseControlMode.TRANSPARENT -> scheme.primaryContainer
            else -> scheme.surfaceContainerHighest
        },
        motion.slowEffectsSpec(), label = "blob",
    )
    val innerWave by animateColorAsState(
        when {
            !state.isConnected || mode == NoiseControlMode.OFF -> scheme.outline
            mode == NoiseControlMode.NOISE_CANCELLATION -> scheme.onPrimary
            mode == NoiseControlMode.ADAPTIVE -> scheme.onTertiaryContainer
            else -> scheme.onPrimaryContainer
        },
        motion.slowEffectsSpec(), label = "innerWave",
    )
    val outerWave = scheme.outlineVariant
    val leftAlpha by animateFloatAsState(budAlpha(state.placementL), motion.slowEffectsSpec(), label = "leftBud")
    val rightAlpha by animateFloatAsState(budAlpha(state.placementR), motion.slowEffectsSpec(), label = "rightBud")

    val shapes = remember(modes) { modes.map(::shapeFor) }
    val radii = remember { FloatArray(RadialShape.POINTS) }
    val arc = remember { Path() }
    val blob = remember { Path() }
    val wave = remember { Path() }

    Box(
        modifier
            .fillMaxWidth()
            .height(STAGE.dp)
            .clearAndSetSemantics { testTag = "noise_hero" }
            .pointerInput(modes) {
                val tracker = VelocityTracker()
                val step = DRAG_PER_MODE.dp.toPx()
                var raw = 0f
                var from = 0
                var target = 0
                fun reach() = (from - 1).coerceAtLeast(0)..(from + 1).coerceAtMost(modes.lastIndex)
                fun aim(at: Int) {
                    target = at
                    currentOnAim(modes[at])
                }
                fun release(velocityPx: Float) {
                    isDragging = false
                    nudges++
                    val speed = (-velocityPx / step).coerceIn(-14f, 14f)
                    val wanted = (position.value + speed * .12f).roundToInt().coerceIn(reach())
                    aim(if (currentState.canUse(modes[wanted])) wanted else currentIndex)
                    val landing = target
                    if (target != wanted) haptics.performHapticFeedback(HapticFeedbackType.Reject)
                    scope.launch {
                        position.animateTo(landing.toFloat(), motion.defaultSpatialSpec(), initialVelocity = speed)
                        // The earbuds have the last word.
                        currentOnAim(null)
                        if (currentIndex != landing) position.animateTo(currentIndex.toFloat(), motion.defaultSpatialSpec())
                    }
                    scope.launch { yaw.animateTo(0f, spring(.35f, 90f)) }
                    if (target != currentIndex) {
                        haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        currentOnSelect(modes[target])
                    }
                }
                detectHorizontalDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        isDragging = true
                        nudges++
                        // A new drag can start while the last one is still settling, and goes on from where that one was headed.
                        from = currentAimed?.let(modes::indexOf)?.takeIf { it >= 0 } ?: currentIndex
                        target = from
                        raw = position.value
                    },
                    onDragEnd = { release(tracker.calculateVelocity().x) },
                    onDragCancel = { release(0f) },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        raw -= amount / step
                        val low = reach().first.toFloat()
                        val high = reach().last.toFloat()
                        val eased = when {
                            raw < low -> low - give(low - raw)
                            raw > high -> high + give(raw - high)
                            else -> raw
                        }
                        val near = eased.roundToInt().coerceIn(reach())
                        // Half way is a wide line, so a finger resting on it does not flicker between two modes.
                        if (near != target && abs(eased - target) > AIM_AT && currentState.canUse(modes[near])) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            aim(near)
                        }
                        scope.launch {
                            position.snapTo(eased)
                            yaw.snapTo(((from - eased) * .5f).coerceIn(-BUD_YAW_RANGE, BUD_YAW_RANGE))
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val u = size.height / STAGE
            val cx = size.width / 2
            val cy = size.height / 2
            val p = position.value
            val t = clock.value
            val radius = (BLOB_RADIUS - RING_ROOM * ring) * u * (1f - .02f * (p - 1f))
            val stretch = (abs(position.velocity) * .012f).coerceIn(0f, .09f)

            blendAt(shapes, p, radii)
            val turn = spin.value + t * .05f * p.coerceAtLeast(0f)
            RadialShape.trace(
                blob, radii, cx, cy, radius,
                rotation = turn, stretchX = 1f + stretch, stretchY = 1f - stretch,
            )
            traceWave(wave, u, cx, cy, radius, gain, t)

            val stroke = Stroke(7f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(wave, outerWave, style = stroke)
            if (ring > .01f) {
                val alpha = ring.coerceIn(0f, 1f)
                fun half(isLeft: Boolean, from: Float, to: Float, color: Color, width: Float, isCharging: Boolean = false) {
                    BatteryRing.trace(
                        arc, radii, isLeft, from, to, cx, cy, radius + RING_DISTANCE * u, turn, 1f + stretch, 1f - stretch,
                        ripple = if (isCharging) 2.6f * u else 0f, time = t,
                    )
                    drawPath(arc, color, alpha, Stroke(width * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                fun battery(isLeft: Boolean, battery: Battery, shown: Float) {
                    val level = shown.coerceIn(0f, 1f)
                    // Keeps the wave outside from running into the ring.
                    half(isLeft, 0f, 1f, scheme.background, 20f)
                    if (level < BatteryRing.FULL) half(isLeft, if (level > 0f) level + BatteryRing.GAP else 0f, 1f, scheme.outlineVariant, 8f)
                    if (level > 0f) half(isLeft, 0f, level, if (battery.isLow) scheme.error else scheme.primary, 8f, battery.isCharging)
                }
                battery(true, leftBattery, leftLevel)
                battery(false, rightBattery, rightLevel)
            }
            drawPath(blob, blobColor)
            clipPath(blob) { drawPath(wave, innerWave, style = stroke) }
            // A centre icon stands in for the earbuds; the wave stops short of it.
            if (!showArt) drawCircle(blobColor, 66f * u)

            art?.takeIf { showArt }?.let { buds ->
                val e = arrival.value
                val spread = (1f - e) * 92f
                val drop = (1f - e) * 46f
                val pair = 1f - .08f * ring
                val scale = u * (.7f + .3f * e) * pair
                val shown = e.coerceIn(0f, 1f)
                val bobLeft = sin(t * 1.1f) * 2.3f
                val bobRight = sin(t * 1.1f + 1.3f) * 2.3f
                drawBud(buds.left, Offset(cx - (60f * pair + spread) * u, cy + (-20f * pair + bobLeft + drop) * u), scale, yaw.value, leftAlpha * shown)
                drawBud(buds.right, Offset(cx + (60f * pair + spread) * u, cy + (21f * pair + bobRight + drop) * u), scale, yaw.value, rightAlpha * shown)
            }
        }

        when {
            state.isConnecting && !state.isConnected ->
                LoadingIndicator(Modifier.size(96.dp), color = scheme.primary)
            !state.isConnected -> HeroIcon(
                if (state.savedDeviceMac == null) Icons.AutoMirrored.Rounded.BluetoothSearching else Icons.Rounded.BluetoothDisabled,
                scheme.onSurfaceVariant,
            )
            !showArt -> HeroIcon(modeIcon(mode), innerWave)
        }
    }
}

/** Seconds that pass while Home is in front. Eases to a stop after a while, and starts again when one of [keys] changes. */
@Composable
internal fun rememberDrift(isActive: Boolean, vararg keys: Any?): State<Float> {
    val reduceMotion = LocalReduceMotion.current
    val clock = remember { mutableFloatStateOf(0f) }
    val pace = remember { floatArrayOf(0f) }
    LaunchedEffect(isActive, reduceMotion, *keys) {
        if (!isActive || reduceMotion) {
            pace[0] = 0f
            return@LaunchedEffect
        }
        val start = withFrameNanos { it }
        var last = start
        while (true) {
            val resting = withFrameNanos { now ->
                val dt = ((now - last) / 1e9f).coerceIn(0f, .05f)
                last = now
                val target = if ((now - start) / 1e9f < DRIFT_SECONDS) 1f else 0f
                pace[0] += (target - pace[0]) * (dt * 3f)
                clock.floatValue += dt * pace[0]
                target == 0f && pace[0] < .01f
            }
            if (resting) break
        }
    }
    return clock
}

@Composable
private fun HeroIcon(icon: ImageVector, tint: Color) =
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(88.dp))

internal fun budAlpha(placement: PlacementState): Float = when (placement) {
    PlacementState.WEARING, PlacementState.UNKNOWN -> 1f
    PlacementState.IDLE -> .7f
    else -> .45f
}

/** One continuous line across the stage: full height outside the shape, scaled by [gain] inside it. */
private fun traceWave(path: Path, u: Float, cx: Float, cy: Float, radius: Float, gain: Float, t: Float) {
    path.rewind()
    val r = radius / u
    val half = cx / u + 20f
    var x = -half
    while (x <= half) {
        val e = ((abs(x) - r + 22f) / 36f).coerceIn(0f, 1f)
        val outside = e * e * (3f - 2f * e)
        val height = 27f * (gain + (1f - gain) * outside)
        val y = height * (.62f * sin(x * .052f - t * 2.6f) + .38f * sin(x * .023f - t * 1.5f + 1f))
        if (x == -half) path.moveTo(cx + x * u, cy + y * u) else path.lineTo(cx + x * u, cy + y * u)
        x += 6f
    }
}

internal fun DrawScope.drawBud(sheet: ImageBitmap, center: Offset, u: Float, yaw: Float, alpha: Float) {
    val frame = (BUD_REST_FRAME + yaw / BUD_YAW_RANGE * BUD_REST_FRAME).roundToInt().coerceIn(0, BUD_FRAMES - 1)
    val side = (BUD_SIZE * u).roundToInt()
    drawImage(
        image = sheet,
        srcOffset = IntOffset(frame % BUD_COLUMNS * BUD_FRAME_PX, frame / BUD_COLUMNS * BUD_FRAME_PX),
        srcSize = IntSize(BUD_FRAME_PX, BUD_FRAME_PX),
        dstOffset = IntOffset((center.x - side / 2f).roundToInt(), (center.y - side / 2f).roundToInt()),
        dstSize = IntSize(side, side),
        alpha = alpha,
        filterQuality = FilterQuality.Medium,
    )
}
