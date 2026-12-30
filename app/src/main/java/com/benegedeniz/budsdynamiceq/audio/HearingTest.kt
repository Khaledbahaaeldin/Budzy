package com.benegedeniz.budsdynamiceq.audio

import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.EarCurves
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** In which ear, and how, a result changes the sound. */
enum class HearingFinding { LEFT, RIGHT, BOTH, EVEN, OTHER }

/** The answers so far: how loud each tone was when it was heard, in dB below full scale. The left ear comes first. */
data class HearingRun(val left: List<Float> = emptyList(), val right: List<Float> = emptyList()) {
    val ear get() = if (left.size < HearingTest.TONES.size) 0 else 1
    val tone get() = if (ear == 0) left.size else right.size
    val isDone get() = right.size == HearingTest.TONES.size

    fun answered(level: Float) = if (ear == 0) copy(left = left + level) else copy(right = right + level)
}

/** A tone starts silent, beeps, and gets louder until somebody hears it. */
object HearingTest {
    val TONES = listOf(400, 800, 1600, 3200, 6400, 12800)

    /** The softest and the loudest tone, in dB below full scale. */
    const val QUIET = -78f
    const val LOUD = -14f
    private const val DB_PER_SECOND = 5f
    const val SECONDS = (LOUD - QUIET) / DB_PER_SECOND

    /** Nobody taps sooner than this after hearing something. */
    const val REACTION = .35f
    private const val BEEP = .5
    private const val SOUNDING = .3
    private const val RAMP = .02

    /** How loud each tone has to be for most people compared with the others (dB, rounded from ISO 226). */
    private val USUAL = listOf(4f, 2f, 2f, -4f, 6f, 12f)
    private const val MOST = 60
    private const val LEAST = -30
    private const val NOTICED = 15

    fun level(seconds: Float) = (QUIET + DB_PER_SECOND * seconds).coerceIn(QUIET, LOUD)

    fun isEarly(seconds: Float) = seconds < REACTION

    /** The sound [seconds] after the tone began. Every beep fades in and out, or it would click. */
    fun sample(seconds: Double, hz: Int): Float {
        if (seconds < 0 || seconds >= SECONDS) return 0f
        val beep = floor(seconds / BEEP) * BEEP
        val at = seconds - beep
        if (at >= SOUNDING) return 0f
        val fade = (minOf(at, SOUNDING - at) / RAMP).coerceAtMost(1.0)
        return (10.0.pow(level(beep.toFloat()) / 20.0) * (1 - cos(PI * fade)) / 2 * sin(2 * PI * hz * seconds)).toFloat()
    }

    /**
     * Half of what each ear needed beyond the usual, compared with the middle of all answers, so the volume does not matter.
     * The two lowest bands stay even: noise around you and the fit of the earbuds decide what is heard there.
     */
    fun curves(left: List<Float>, right: List<Float>): EarCurves {
        val needs = listOf(left, right).map { ear -> ear.mapIndexed { i, level -> level - USUAL[i] } }
        val sorted = needs.flatten().sorted()
        val middle = (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2
        val (first, second) = needs.map { ear ->
            listOf(0, 0) + ear.map { ((it - middle) / 2 * 10 / EarCurves.STEP).roundToInt().times(EarCurves.STEP).coerceIn(LEAST, MOST) }
        }
        return EarCurves(first, second)
    }

    fun finding(curves: EarCurves): HearingFinding {
        val left = curves.left.takeLast(2).average()
        val right = curves.right.takeLast(2).average()
        return when {
            left - right > NOTICED -> HearingFinding.LEFT
            right - left > NOTICED -> HearingFinding.RIGHT
            left > NOTICED && right > NOTICED -> HearingFinding.BOTH
            (curves.left + curves.right).all { abs(it) < NOTICED } -> HearingFinding.EVEN
            else -> HearingFinding.OTHER
        }
    }
}
