package com.benegedeniz.budsdynamiceq.bluetooth

import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** What a status message said. Null means the message, or this model, does not carry it. */
data class BudsStatus(
    val batteryL: Int? = null,
    val batteryR: Int? = null,
    val batteryCase: Int? = null,
    val placementL: PlacementState? = null,
    val placementR: PlacementState? = null,
    val mode: NoiseControlMode? = null,
    val ambientVolume: Int? = null,
    val ancLevel: Int? = null,
    val conversationDetection: Boolean? = null,
    val oneEarbudNoiseControl: Boolean? = null,
    val ambientDuringCalls: Boolean? = null,
    val inEarForCalls: Boolean? = null,
    val balance: Int? = null,
    val temperatureL: Double? = null,
    val temperatureR: Double? = null,
)

/**
 * Buds, Buds+, Buds Live and Buds Pro, which lay out their messages differently from Buds2 and later.
 * Byte positions follow GalaxyBudsClient (GPL-3.0) and are tested against messages captured from real pairs.
 */
object OlderBuds {
    const val MSG_ID_AMBIENT_MODE: Byte = 128.toByte()
    const val MSG_ID_AMBIENT_MODE_UPDATED: Byte = 129.toByte()
    const val MSG_ID_NOISE_REDUCTION: Byte = 152.toByte()
    const val MSG_ID_NOISE_REDUCTION_UPDATED: Byte = 155.toByte()
    private const val MSG_ID_ALL_DATA: Byte = 0x26
    private const val MSG_ID_STATUS: Byte = 0x60
    private const val MSG_ID_EXTENDED_STATUS: Byte = 0x61

    /** The message that switches to [mode], or null when the pair has no such mode. */
    fun noiseCommand(model: BudsModel, mode: NoiseControlMode): Pair<Byte, ByteArray>? = when {
        !model.supports(mode) -> null
        // One switch instead of a list of modes: ambient sound here, noise cancelling on Buds Live.
        model == BudsModel.BUDS || model == BudsModel.BUDS_PLUS -> MSG_ID_AMBIENT_MODE to flag(mode == NoiseControlMode.TRANSPARENT)
        model == BudsModel.BUDS_LIVE -> MSG_ID_NOISE_REDUCTION to flag(mode == NoiseControlMode.NOISE_CANCELLATION)
        else -> SppPacketEncoder.MSG_ID_NOISE_CONTROLS to byteArrayOf(mode.payloadByte)
    }

    /** The first Buds take an on/off byte and count their presets from 5. */
    fun equalizerPayload(model: BudsModel, preset: EqPreset?): ByteArray {
        val wanted = preset?.payloadByte ?: 0
        return if (model == BudsModel.BUDS) {
            byteArrayOf(if (wanted > 0) 1 else 0, (4 + maxOf(1, wanted.toInt())).toByte())
        } else {
            byteArrayOf(wanted)
        }
    }

    private fun flag(on: Boolean) = byteArrayOf(if (on) 1 else 0)

    /** Reads a status message, or returns null when [msgId] is not one. Older firmware sends shorter messages. */
    fun read(model: BudsModel, msgId: Byte, payload: ByteArray): BudsStatus? {
        fun at(i: Int): Int? = payload.getOrNull(i)?.let { it.toInt() and 0xFF }
        fun on(i: Int): Boolean? = at(i)?.let { it == 1 }
        val first = model == BudsModel.BUDS
        return when (msgId) {
            MSG_ID_STATUS -> worn(first, at(1), at(2), at(5), at(6))
            MSG_ID_EXTENDED_STATUS -> {
                val base = worn(first, at(2), at(3), at(6), at(7))
                when (model) {
                    BudsModel.BUDS -> base.copy(mode = ambient(on(7)), ambientVolume = at(9))
                    BudsModel.BUDS_PLUS -> base.copy(
                        mode = ambient(on(8)), ambientVolume = at(9),
                        ambientDuringCalls = on(19), inEarForCalls = at(23)?.let { it == 0 },
                    )
                    BudsModel.BUDS_LIVE -> base.copy(
                        mode = cancelling(on(12)), balance = at(22), inEarForCalls = at(23)?.let { it == 0 },
                    )
                    else -> base.copy(
                        mode = NoiseControlMode.entries.find { it.payloadByte.toInt() == at(12) },
                        ambientVolume = at(23), ancLevel = at(24), conversationDetection = on(26), balance = at(29),
                        oneEarbudNoiseControl = on(32), ambientDuringCalls = on(36), inEarForCalls = at(37)?.let { it == 0 },
                    )
                }
            }
            MSG_ID_AMBIENT_MODE_UPDATED -> if (first || model == BudsModel.BUDS_PLUS) BudsStatus(mode = ambient(on(0))) else null
            MSG_ID_NOISE_REDUCTION_UPDATED -> if (model == BudsModel.BUDS_LIVE) BudsStatus(mode = cancelling(on(0))) else null
            MSG_ID_ALL_DATA -> if (first) {
                BudsStatus(temperatureL = temperature(payload, 33), temperatureR = temperature(payload, 41))
            } else null
            else -> null
        }
    }

    private fun worn(first: Boolean, left: Int?, right: Int?, placement: Int?, case: Int?): BudsStatus {
        val high = placement?.shr(4)
        val low = placement?.and(0x0F)
        if (first) {
            // The first Buds only report "worn or not", and their case has no battery reading.
            fun state(nibble: Int?) = nibble?.let { if (it == 1) PlacementState.WEARING else PlacementState.IDLE }
            return BudsStatus(left, right, -1, state(high), state(low))
        }
        val l = high?.let(PlacementState::fromId)
        val r = low?.let(PlacementState::fromId)
        val docked = listOf(l, r).any { it == PlacementState.CASE || it == PlacementState.CLOSED_CASE }
        // 101 means the case is out of touch.
        return BudsStatus(left, right, if (docked && case != null && case <= 100) case else -1, l, r)
    }

    private fun ambient(on: Boolean?) = on?.let { if (it) NoiseControlMode.TRANSPARENT else NoiseControlMode.OFF }
    private fun cancelling(on: Boolean?) = on?.let { if (it) NoiseControlMode.NOISE_CANCELLATION else NoiseControlMode.OFF }

    private fun temperature(payload: ByteArray, at: Int): Double? =
        if (payload.size < at + 8) null
        else ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN).getDouble(at).takeIf { it > 0.0 && it < 100.0 }
}
