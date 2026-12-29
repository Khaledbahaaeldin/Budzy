package com.benegedeniz.budsdynamiceq.bluetooth.soundcore

import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode

/**
 * What a Soundcore pair said about itself. Null means that it does not have the value, or that this app cannot read it.
 * Byte positions follow OpenSCQ30 (GPL-3.0) and are tested against replies recorded from real pairs.
 */
data class SoundcoreStatus(
    val model: BudsModel,
    val left: Int? = null,
    val right: Int? = null,
    val case: Int? = null,
    val chargingLeft: Boolean = false,
    val chargingRight: Boolean = false,
    /** The noise mode followed by the owner's own noise settings, which go back unchanged when the mode is set. */
    val noise: ByteArray? = null,
    /** The hearing profile, which some presets would otherwise overwrite. */
    val hearId: ByteArray? = null,
    /** Whether the pair offers its higher quality sound to the phone. */
    val ldac: Boolean? = null,
) {
    val isHearIdOn: Boolean get() = hearId?.firstOrNull() == 1.toByte()

    /** Where a model keeps what the others do not have or keep elsewhere. */
    private class Layout(val size: Int, val noise: Int? = null, val hearId: Int? = null, val case: Int? = null, val ldac: Int? = null)

    companion object {
        private const val NOISE_BYTES = 7
        private const val HEAR_ID_BYTES = 48
        private const val MISSING = 255
        private val SERIAL = 16..31
        private val LAYOUTS = mapOf(
            BudsModel.SOUNDCORE_P20I to Layout(88),
            BudsModel.SOUNDCORE_P30I to Layout(91, noise = 64),
            BudsModel.SOUNDCORE_LIBERTY_4_NC to Layout(159, noise = 126, hearId = 60, case = 139),
            BudsModel.SOUNDCORE_LIBERTY_5 to Layout(154, noise = 119, hearId = 61, case = 37, ldac = 129),
        )

        /** Reads the answer to the state request, or returns null when it is too short to say anything. */
        fun read(body: ByteArray): SoundcoreStatus? {
            if (body.size <= SERIAL.last) return null
            fun at(i: Int) = body[i].toInt() and 0xFF
            fun part(from: Int?, size: Int) = from?.let { body.copyOfRange(it, it + size) }
            val model = BudsModel.fromSoundcoreSerial(String(body, SERIAL.first, SERIAL.count(), Charsets.ISO_8859_1))
            // Newer firmware adds bytes at the end. A shorter answer is laid out in a way nobody has seen, so nothing in it can be trusted.
            val layout = LAYOUTS[model]?.takeIf { body.size >= it.size } ?: return SoundcoreStatus(BudsModel.SOUNDCORE_OTHER)
            return SoundcoreStatus(
                model, percent(model, at(2)), percent(model, at(3)), layout.case?.let { percent(model, at(it)) },
                at(4) == 1, at(5) == 1, part(layout.noise, NOISE_BYTES), part(layout.hearId, HEAR_ID_BYTES),
                layout.ldac?.let { at(it) == 1 },
            )
        }

        /** Soundcore pairs count their battery in 5 or 10 steps; 255 stands for an earbud that is not there. */
        fun percent(model: BudsModel, raw: Int): Int? = when {
            raw == MISSING -> null
            model == BudsModel.SOUNDCORE_P30I -> raw * 10
            model == BudsModel.SOUNDCORE_LIBERTY_5 -> (raw + 1) * 10
            else -> raw * 20
        }?.coerceIn(0, 100)

        fun noiseMode(noise: ByteArray): NoiseControlMode? = when (noise.firstOrNull()?.toInt()) {
            0 -> NoiseControlMode.NOISE_CANCELLATION
            1 -> NoiseControlMode.TRANSPARENT
            2 -> NoiseControlMode.OFF
            else -> null
        }
    }
}
