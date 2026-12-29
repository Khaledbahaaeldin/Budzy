package com.benegedeniz.budsdynamiceq.ui.headshake

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.gesture.QuaternionSample
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.kit.Head3D
import com.benegedeniz.budsdynamiceq.ui.kit.HeadPose
import com.benegedeniz.budsdynamiceq.ui.kit.MorphShape
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

private fun QuaternionSample.pose() = HeadPose(x, y, z, w)

private operator fun HeadPose.times(o: HeadPose) = HeadPose(
    w * o.x + x * o.w + y * o.z - z * o.y,
    w * o.y - x * o.z + y * o.w + z * o.x,
    w * o.z + x * o.y - y * o.x + z * o.w,
    w * o.w - x * o.x - y * o.y - z * o.z,
)

private fun HeadPose.inverse() = HeadPose(-x, -y, -z, w)

private fun mix(a: HeadPose, b: HeadPose, t: Float): HeadPose {
    val s = if (a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w < 0) -t else t
    val k = 1 - t
    val x = a.x * k + b.x * s; val y = a.y * k + b.y * s; val z = a.z * k + b.z * s; val w = a.w * k + b.w * s
    val l = sqrt(x * x + y * y + z * z + w * w).coerceAtLeast(1e-6f)
    return HeadPose(x / l, y / l, z / l, w / l)
}

/** How far a reading has turned since [from], in the axes the head is drawn in. */
private fun turned(from: HeadPose, to: HeadPose): HeadPose = (from * to.inverse()).let { HeadPose(-it.x, -it.y, it.z, it.w) }

private const val SMOOTHING_NANOS = 40_000_000f

/** Where "straight ahead" is creeps towards the wearer's resting position, which hides the sensor's slow drift. */
private const val RECENTRE_MS = 12_000f

/** Moves the drawn head: it follows the earbuds, can be dragged, and can replay a recorded movement. */
class HeadMotion(private val scope: CoroutineScope) {
    private var ahead: HeadPose? = null
    private var current: HeadPose? = null
    private var lastMs = 0L
    private var live by mutableStateOf(HeadPose.Ahead)
    private var replay by mutableStateOf(HeadPose.Ahead)
    private val replaying = Animatable(0f)
    private val yaw = Animatable(0f)
    private val pitch = Animatable(0f)
    private var job: Job? = null

    fun pose(): HeadPose {
        val base = if (replaying.value == 0f) live else mix(live, replay, replaying.value.coerceIn(0f, 1f))
        return if (yaw.value == 0f && pitch.value == 0f) base else HeadPose.of(yaw.value, pitch.value) * base
    }

    fun recentre() {
        ahead = null
        current = null
    }

    suspend fun follow(samples: Flow<QuaternionSample>) = samples.collectLatest { sample ->
        val target = sample.pose()
        val step = (sample.timestampMs - lastMs).coerceIn(0, 100)
        lastMs = sample.timestampMs
        ahead = ahead?.let { mix(it, target, step / RECENTRE_MS) } ?: target
        val from = current ?: target
        val start = withFrameNanos { it }
        do {
            val t = ((withFrameNanos { it } - start) / SMOOTHING_NANOS).coerceIn(0f, 1f)
            val now = mix(from, target, t)
            current = now
            live = turned(ahead ?: target, now)
        } while (t < 1f)
    }

    /** Plays a recorded movement once, then returns to the live head. */
    fun play(samples: List<QuaternionSample>) {
        if (samples.size < 2) return
        job?.cancel()
        job = scope.launch {
            val first = samples.first()
            replay = HeadPose.Ahead
            replaying.animateTo(1f, spring(1f, 700f))
            val start = withFrameNanos { it }
            var i = 0
            while (i < samples.lastIndex) {
                val ms = (withFrameNanos { it } - start) / 1e6f + first.timestampMs
                while (i < samples.lastIndex && samples[i + 1].timestampMs <= ms) i++
                replay = turned(first.pose(), samples[i].pose())
            }
            replaying.animateTo(0f, spring(1f, 260f))
        }
    }

    internal fun drag(x: Float, y: Float) {
        scope.launch {
            yaw.snapTo((yaw.value + x).coerceIn(-1f, 1f))
            pitch.snapTo((pitch.value + y).coerceIn(-.6f, .6f))
        }
    }

    internal fun release() {
        scope.launch { yaw.animateTo(0f, spring(.45f, 160f)) }
        scope.launch { pitch.animateTo(0f, spring(.45f, 160f)) }
    }
}

/** [samples] may be null where there is nothing to follow. */
@Composable
fun rememberHeadMotion(samples: Flow<QuaternionSample>?): HeadMotion {
    val scope = rememberCoroutineScope()
    val motion = remember { HeadMotion(scope) }
    LaunchedEffect(samples) { if (samples != null) motion.follow(samples) }
    return motion
}

@Composable
fun HeadStage(
    motion: HeadMotion, shape: RadialShape?, color: Color, height: Dp, modifier: Modifier = Modifier,
    alpha: Float = 1f, behind: @Composable BoxScope.() -> Unit = {},
) {
    Box(
        modifier.fillMaxWidth().height(height).pointerInput(motion) {
            val reach = 150.dp.toPx()
            detectDragGestures(onDragEnd = motion::release, onDragCancel = motion::release) { change, amount ->
                change.consume()
                motion.drag(amount.x / reach, amount.y / reach)
            }
        },
        Alignment.Center,
    ) {
        if (shape != null) MorphShape(shape, color, Modifier.size(height * .98f), rollIn = true)
        behind()
        // The shoulders reach below the head's own square, so it sits a little high to stay on the stage.
        // Fading the whole stage, not the head alone, keeps the shoulders from being cut off.
        Box(Modifier.matchParentSize().alpha(alpha), Alignment.Center) { Head3D(Modifier.offset(y = height * -.03f).size(height * .82f), pose = motion::pose) }
    }
}

/** The part of a movement that swings the most, as [count] numbers between -1 and 1. */
internal fun swingOf(samples: List<QuaternionSample>, count: Int): FloatArray {
    if (samples.size < 2) return FloatArray(count)
    val first = samples.first().pose()
    val turns = samples.map { turned(first, it.pose()) }
    val axes = listOf<(HeadPose) -> Float>({ it.x }, { it.y }, { it.z })
    val axis = axes.maxBy { read -> turns.maxOf(read) - turns.minOf(read) }
    val middle = turns.map(axis).average().toFloat()
    val span = turns.maxOf { abs(axis(it) - middle) }.coerceAtLeast(1e-4f)
    return FloatArray(count) { i ->
        val at = i * (turns.size - 1f) / (count - 1)
        val k = at.toInt().coerceAtMost(turns.size - 2)
        (axis(turns[k]) + (axis(turns[k + 1]) - axis(turns[k])) * (at - k) - middle) / span
    }
}
