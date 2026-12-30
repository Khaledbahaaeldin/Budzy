package com.benegedeniz.budsdynamiceq.bluetooth.soundcore

import java.util.Locale
import kotlin.math.abs

/** What each ear hears louder or quieter: eight bands from 100 Hz to 12.8 kHz, in tenths of a dB. */
data class EarCurves(val left: List<Int>, val right: List<Int>) {
    fun ear(ear: Int) = if (ear == 0) left else right

    /** One band of [ear] set to [gain]. With [both], the other ear moves by the same amount. */
    fun moved(ear: Int, band: Int, gain: Int, both: Boolean): EarCurves {
        val by = gain.coerceIn(-LIMIT, LIMIT) - ear(ear)[band]
        fun side(side: Int) = ear(side).mapIndexed { i, old -> if (i == band && (both || side == ear)) (old + by).coerceIn(-LIMIT, LIMIT) else old }
        return EarCurves(side(0), side(1))
    }

    companion object {
        /** As far as Budzy moves a band, in tenths of a dB. */
        const val LIMIT = 60
        const val STEP = 5
        val EVEN = EarCurves(List(BANDS) { 0 }, List(BANDS) { 0 })
    }
}

/** [original] is what the HearID test saved, which Budzy never changes. [yours] is the owner's own version of it. */
data class HearIdProfile(val original: EarCurves, val yours: EarCurves, val isYours: Boolean) {
    val shown get() = if (isYours) yours else original
}

private const val ORIGINAL = 1
private const val YOURS = 26
private const val EAR = 10
private const val BANDS = 8
private const val ZERO = 120

/** Null when there is no profile, or when this app cannot change it. */
val SoundcoreStatus.hearIdProfile: HearIdProfile?
    get() {
        val bytes = hearId ?: return null
        if (hearIdState == null || hearIdState == HearIdState.NONE) return null
        val original = curves(bytes, ORIGINAL)
        val hasYours = !SoundcoreStatus.isBlank(bytes.copyOfRange(YOURS, YOURS + 2 * EAR))
        return HearIdProfile(original, if (hasYours) curves(bytes, YOURS) else original, bytes[SoundcoreStatus.HEAR_ID_TYPE] == SoundcoreStatus.CUSTOM)
    }

/** The profile with [curves] as the owner's version, or with the original in use again when null. The original itself stays as it is. */
fun SoundcoreStatus.hearIdWith(curves: EarCurves?): ByteArray? {
    if (hearIdState != HearIdState.READY) return null
    val bytes = hearId?.copyOf() ?: return null
    bytes[SoundcoreStatus.HEAR_ID_TYPE] = if (curves == null) SoundcoreStatus.TESTED else SoundcoreStatus.CUSTOM
    if (curves == null) return bytes
    // The two bytes after each ear's bands are not understood, so they are the same as in the original.
    bytes.copyInto(bytes, YOURS, ORIGINAL, ORIGINAL + 2 * EAR)
    for (ear in 0..1) curves.ear(ear).forEachIndexed { i, gain -> bytes[YOURS + ear * EAR + i] = (gain + ZERO).coerceIn(0, 254).toByte() }
    return bytes
}

private fun curves(bytes: ByteArray, from: Int): EarCurves {
    fun ear(ear: Int) = List(BANDS) { (bytes[from + ear * EAR + it].toInt() and 0xFF) - ZERO }
    return EarCurves(ear(0), ear(1))
}

/** "+2.5", "0", "-1": tenths of a dB as people write them, the same in every language. */
fun hearIdNumber(gain: Int): String = when {
    gain == 0 -> "0"
    else -> (if (gain > 0) "+" else "-") + if (gain % 10 == 0) "${abs(gain) / 10}" else String.format(Locale.ROOT, "%.1f", abs(gain) / 10f)
}

fun hearIdNumbers(curve: List<Int>): String = curve.joinToString(" ", transform = ::hearIdNumber)
