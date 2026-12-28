package com.benegedeniz.budsdynamiceq.bluetooth

import java.util.UUID

/** How a pair talks over Bluetooth serial. Facts from GalaxyBudsClient's device specifications. */
enum class BudsWire(uuid: String) {
    /** The 2019 Galaxy Buds: own markers and a one-byte length. */
    ORIGINAL("00001102-0000-1000-8000-00805f9b34fd"),

    /** Buds+, Buds Live and Buds Pro: today's frames on the generic serial service. */
    STANDARD("00001101-0000-1000-8000-00805f9b34fb"),

    /** Buds2 and everything after. */
    MODERN("2e73a4ad-332d-41fc-90e2-16bef06523f2");

    val serviceUuid: UUID = UUID.fromString(uuid)

    companion object {
        /** A renamed pair has no recognisable model, but the services it offers still give its generation away. */
        fun of(model: BudsModel, services: Collection<UUID>): BudsWire = when {
            model != BudsModel.UNKNOWN -> model.wire
            MODERN.serviceUuid in services -> MODERN
            ORIGINAL.serviceUuid in services -> ORIGINAL
            STANDARD.serviceUuid in services -> STANDARD
            else -> MODERN
        }
    }
}

/** Splits the incoming byte stream into messages. */
object SppFrames {
    private const val MAX_FRAME = 1024

    /** Hands every complete message in the first [length] bytes to [onMessage]; returns how many bytes are used up. */
    fun read(buffer: ByteArray, length: Int, wire: BudsWire, onMessage: (msgId: Byte, payload: ByteArray) -> Unit): Int {
        val original = wire == BudsWire.ORIGINAL
        val start = if (original) SppPacketEncoder.ORIGINAL_SOM else SppPacketEncoder.SOM
        val end = if (original) SppPacketEncoder.ORIGINAL_EOM else SppPacketEncoder.EOM
        var at = 0
        while (at < length) {
            if (buffer[at] != start) {
                at++
                continue
            }
            if (length - at < 3) break
            val size = if (original) {
                buffer[at + 2].toInt() and 0xFF
            } else {
                ((buffer[at + 1].toInt() and 0xFF) or ((buffer[at + 2].toInt() and 0xFF) shl 8)) and 0x3FF
            }
            val frame = 4 + size
            if (size < 3 || frame > MAX_FRAME) {
                at++
                continue
            }
            if (length - at < frame) break
            if (buffer[at + frame - 1] != end) {
                at++
                continue
            }
            onMessage(buffer[at + 3], buffer.copyOfRange(at + 4, at + 1 + size))
            at += frame
        }
        return at
    }
}
