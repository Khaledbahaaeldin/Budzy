package com.benegedeniz.budsdynamiceq.bluetooth.soundcore

import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign

class SoundcoreCommand(val id: Int, val body: ByteArray = byteArrayOf())

/** What Budzy asks of Soundcore pairs. Layouts, preset bands and the DRC table come from OpenSCQ30 (GPL-3.0). */
object SoundcoreCommands {
    const val STATE = 0x0101
    const val BATTERY = 0x0103
    const val CHARGING = 0x0104
    const val NOISE_CHANGED = 0x0601
    const val NOISE = 0x0681
    const val LDAC = 0x01FF
    const val LDAC_CHANGED = 0x017F
    const val EQUALIZER = 0x0283
    const val EQUALIZER_WITH_HEAR_ID = 0x0387

    /** Switches the mode and hands the owner's other noise settings back as they were; null when the pair has no such mode. */
    fun noise(model: BudsModel, current: ByteArray, mode: NoiseControlMode): SoundcoreCommand? {
        if (!model.hasNoiseControl || !model.supports(mode) || current.size < 3) return null
        val wanted: Byte = when (mode) {
            NoiseControlMode.NOISE_CANCELLATION -> 0
            NoiseControlMode.TRANSPARENT -> 1
            NoiseControlMode.OFF -> 2
            else -> return null
        }
        val body = current.copyOf()
        body[0] = wanted
        if (model == BudsModel.SOUNDCORE_P30I) body[2] = wanted
        return SoundcoreCommand(NOISE, body)
    }

    fun ldac(on: Boolean) = SoundcoreCommand(LDAC, byteArrayOf(if (on) 1 else 0))

    /** Null when the preset is not one of this pair's. On pairs with HearID, which replaces presets, it is switched off but not erased. */
    fun equalizer(status: SoundcoreStatus, preset: EqPreset): SoundcoreCommand? {
        if (!preset.isFor(status.model)) return null
        val id = preset.soundcoreId ?: return null
        val number = byteArrayOf(id.toByte(), 0)
        val wanted = BANDS[id]
        val plain = bytes(wanted)
        if (status.model == BudsModel.SOUNDCORE_P20I || status.model == BudsModel.SOUNDCORE_P30I) {
            return SoundcoreCommand(EQUALIZER, number + plain + bytes(drc(wanted)))
        }
        val hearId = status.hearId ?: return null
        if (status.model == BudsModel.SOUNDCORE_LIBERTY_5) return liberty5(number + plain + plain, hearId, false)
        val end = bytes(drc(wanted)).let { it + it + 0 }
        return SoundcoreCommand(
            EQUALIZER_WITH_HEAR_ID, number + hearId[46] + 0 + plain + plain + byteArrayOf(0, 0, 0) + hearId.copyOfRange(1, 46) + end,
        )
    }

    /** Switches the saved hearing profile on or off. The profile and the equalizer both go back unchanged; null when that cannot be done. */
    fun hearId(status: SoundcoreStatus, on: Boolean): SoundcoreCommand? {
        val state = status.hearIdState ?: return null
        if (on && state != HearIdState.READY) return null
        return liberty5(status.equalizer ?: return null, status.hearId ?: return null, on)
    }

    /** The preset number and bands inside a command made by [liberty5], as [SoundcoreStatus.equalizer] keeps them. */
    fun equalizerOf(body: ByteArray) = body.copyOfRange(0, 2) + body.copyOfRange(4, 24)

    /** Ends with the curve that sounds from now on, a zero after every band. */
    private fun liberty5(equalizer: ByteArray, hearId: ByteArray, on: Boolean): SoundcoreCommand {
        val bands = equalizer.copyOfRange(2, 22)
        val sounding = when {
            !on -> bands
            hearId[SoundcoreStatus.HEAR_ID_TYPE] == SoundcoreStatus.CUSTOM -> hearId.copyOfRange(26, 46)
            else -> hearId.copyOfRange(1, 21)
        }
        return SoundcoreCommand(
            EQUALIZER_WITH_HEAR_ID,
            equalizer.copyOfRange(0, 2) + hearId.copyOfRange(46, 48) + bands + byteArrayOf(0, 0, if (on) 1 else 0) +
                hearId.copyOfRange(1, 46) + sounding.flatMap { listOf(it, 0) }.toByteArray() + byteArrayOf(0, 0),
        )
    }

    /** The eight bands of a preset in tenths of a dB, or null for Samsung's own presets. */
    fun bands(preset: EqPreset): IntArray? = preset.soundcoreId?.let { BANDS[it].copyOf() }

    /** Eight bands, then a flat ninth and an unused tenth one. */
    private fun bytes(bands: IntArray) = ByteArray(10) { if (it < 8) (bands[it] + 120).toByte() else if (it == 8) 120 else 0 }

    /** Softens the bands so that loud presets do not distort. Tenths of a dB in and out. */
    fun drc(bands: IntArray): IntArray {
        val gains = DoubleArray(8) { bands[it] / 10.0 }
        return IntArray(8) { row ->
            var sum = 0.0
            for (band in 0 until 8) {
                sum += when {
                    (row == 1 || row == 3) && band == 2 -> -gains[2] * (0.81 * SMALLER)
                    (row == 4 || row == 6) && band == 5 -> -gains[5] * (0.81 * SMALLER)
                    else -> gains[band] * DRC[row][band]
                }
            }
            (sign(sum) * floor(abs(sum) + 0.5)).toInt().coerceIn(-120, 134)
        }
    }

    private const val SMALLER = 0.85
    private const val LARGER = 0.95
    private val DRC = arrayOf(
        doubleArrayOf(1.26, -0.71 * SMALLER, 0.177, -0.0494, 0.0345, -0.0197, 0.0075, -0.00217),
        doubleArrayOf(-0.71 * SMALLER, 1.73 * LARGER, 0.0, 0.204, -0.068, 0.045, -0.0235, 0.0075),
        doubleArrayOf(0.177, -0.81 * SMALLER, 1.73 * LARGER, -0.81 * SMALLER, 0.208, -0.07, 0.045, -0.0197),
        doubleArrayOf(-0.0494, 0.204, 0.0, 1.73 * LARGER, -0.82 * SMALLER, 0.208, -0.068, 0.0345),
        doubleArrayOf(0.0345, -0.068, 0.208, -0.82 * SMALLER, 1.73 * LARGER, 0.0, 0.204, -0.0494),
        doubleArrayOf(-0.0197, 0.045, -0.07, 0.208, -0.81 * SMALLER, 1.73 * LARGER, -0.81 * SMALLER, 0.177),
        doubleArrayOf(0.0075, -0.0235, 0.045, -0.068, 0.204, 0.0, 1.83 * LARGER, -0.71 * SMALLER),
        doubleArrayOf(-0.00217, 0.0075, -0.0197, 0.0345, -0.0494, 0.177, -0.71 * SMALLER, 1.5),
    )

    /** Tenths of a dB for 100, 200, 400 and 800 Hz and 1.6, 3.2, 6.4 and 12.8 kHz, by preset number. */
    private val BANDS = arrayOf(
        intArrayOf(0, 0, 0, 0, 0, 0, 0, 0), // 0 SoundcoreSignature
        intArrayOf(40, 10, 20, 20, 40, 40, 40, 20), // 1 Acoustic
        intArrayOf(40, 30, 10, 0, 0, 0, 0, 0), // 2 BassBooster
        intArrayOf(-40, -30, -10, 0, 0, 0, 0, 0), // 3 BassReducer
        intArrayOf(30, 30, -20, -20, 0, 20, 30, 40), // 4 Classical
        intArrayOf(-30, 20, 40, 40, 30, 20, 0, -20), // 5 Podcast
        intArrayOf(20, -30, -10, 10, 20, 20, 10, -30), // 6 Dance
        intArrayOf(20, 10, 30, 30, 20, -20, -40, -50), // 7 Deep
        intArrayOf(30, 20, -20, 20, 10, 20, 30, 30), // 8 Electronic
        intArrayOf(-20, -20, -10, 0, 0, 0, -20, -20), // 9 Flat
        intArrayOf(20, 30, -10, -10, 20, -10, 20, 30), // 10 HipHop
        intArrayOf(20, 20, -20, -20, 0, 20, 30, 40), // 11 Jazz
        intArrayOf(0, 0, -20, -20, -20, 0, 30, 50), // 12 Latin
        intArrayOf(-10, 20, 40, 30, 0, -20, 20, 10), // 13 Lounge
        intArrayOf(0, 30, 30, 20, 40, 50, 30, 40), // 14 Piano
        intArrayOf(-10, 10, 30, 30, 10, -10, -20, -30), // 15 Pop
        intArrayOf(60, 20, -20, -20, 20, 30, 30, 40), // 16 RnB
        intArrayOf(30, 20, -10, -10, 10, 30, 40, 50), // 17 Rock
        intArrayOf(40, 30, 10, 0, -20, -30, -40, -40), // 18 SmallSpeakers
        intArrayOf(-30, -20, 10, 20, 20, 10, 0, -30), // 19 SpokenWord
        intArrayOf(-20, -20, -20, -10, 10, 20, 20, 40), // 20 TrebleBooster
        intArrayOf(0, 0, 0, -20, -30, -40, -40, -60), // 21 TrebleReducer
    )
}
