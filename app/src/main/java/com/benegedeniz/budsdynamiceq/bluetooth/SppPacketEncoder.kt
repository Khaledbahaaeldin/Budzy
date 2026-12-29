package com.benegedeniz.budsdynamiceq.bluetooth

object SppPacketEncoder {
    
    internal const val SOM: Byte = 0xFD.toByte()
    internal const val EOM: Byte = 0xDD.toByte()
    internal const val ORIGINAL_SOM: Byte = 0xFE.toByte()
    internal const val ORIGINAL_EOM: Byte = 0xEE.toByte()
    const val MSG_ID_EQUALIZER: Byte = 0x86.toByte()
    const val MSG_ID_CUSTOM_EQUALIZE_SEND: Byte = 137.toByte() // 0x89; Buds 3/4 custom 9-band table
    const val MSG_ID_NOISE_CONTROLS: Byte = 0x78.toByte()
    const val MSG_ID_SET_CALL_PATH_CONTROL: Byte = 0x6E.toByte() // 110 (0x6E)
    const val MSG_ID_SET_ANC_WITH_ONE_EARBUD: Byte = 0x6F.toByte() // 111 (0x6F)
    const val MSG_ID_SET_SIDETONE: Byte = 0x8B.toByte() // 139 (0x8B)
    const val MSG_ID_SET_SPATIAL_AUDIO: Byte = 0x7C.toByte()
    const val MSG_ID_SPATIAL_AUDIO_CONTROL: Byte = 0xC3.toByte()
    const val MSG_ID_SPATIAL_AUDIO_DATA: Byte = 0xC2.toByte()
    const val MSG_ID_PAUSE_MEDIA_WHEN_ONE_BUD_REMOVED: Byte = 0x6C.toByte() // 108 (0x6C)
    const val MSG_ID_HEARING_ENHANCEMENTS: Byte = 0x8F.toByte() // 143 (0x8F)
    const val MSG_ID_AMBIENT_VOLUME: Byte = 132.toByte() // 0x84; Ambient sound volume
    const val MSG_ID_NOISE_REDUCTION_LEVEL: Byte = 131.toByte() // 0x83; ANC / Noise reduction level

    const val MSG_ID_MANAGER_INFO: Byte = 136.toByte() // 0x88; who is connected

    /** Introduces the app after the first full status, the way Samsung's app and GalaxyBudsClient do. */
    fun managerInfo(androidSdk: Int): ByteArray = byteArrayOf(1, DEVICE_TYPE_SAMSUNG, androidSdk.toByte())

    private const val DEVICE_TYPE_SAMSUNG: Byte = 1

    /**
     * Builds a Samsung SPP packet.
     * Packet structure for modern Buds (e.g., Buds 2, Buds Pro, Buds FE):
     * 1 byte: SOM (0xFD)
     * 2 bytes: header (Little-endian Size. Size = MsgId (1) + Payload Length + CRC (2)). Bit 12 = Type (Request=0), Bit 13 = Fragment (No=0).
     * 1 byte: message ID
     * N bytes: payload
     * 2 bytes: CRC16 over message ID + payload
     * 1 byte: EOM (0xDD)
     *
     * The first Galaxy Buds use the markers 0xFE and 0xEE, and a type byte (Request=0) plus a one-byte size as header.
     */
    fun buildPacket(msgId: Byte, payload: ByteArray, wire: BudsWire = BudsWire.MODERN): ByteArray {
        val original = wire == BudsWire.ORIGINAL
        val size = 1 + payload.size + 2 // MsgId (1) + Payload + CRC (2)
        
        // Header bytes (2 bytes)
        val headerBytes = if (original) byteArrayOf(0, size.toByte()) else byteArrayOf(
            (size and 0xFF).toByte(),
            ((size shr 8) and 0xFF).toByte() // Type=Request (0), IsFragment=No (0)
        )

        // Calculate CRC16 over MsgId + Payload only
        val crcData = ByteArray(1 + payload.size)
        crcData[0] = msgId
        System.arraycopy(payload, 0, crcData, 1, payload.size)
        val crc = calculateCrc16(crcData)

        val packet = ByteArray(1 + 2 + 1 + payload.size + 2 + 1)
        var offset = 0
        packet[offset++] = if (original) ORIGINAL_SOM else SOM
        packet[offset++] = headerBytes[0]
        packet[offset++] = headerBytes[1]
        packet[offset++] = msgId
        System.arraycopy(payload, 0, packet, offset, payload.size)
        offset += payload.size
        
        // CRC in little endian
        packet[offset++] = (crc and 0xFF).toByte()
        packet[offset++] = ((crc shr 8) and 0xFF).toByte()
        
        packet[offset] = if (original) ORIGINAL_EOM else EOM
        
        return packet
    }

    fun buildCustomEqualizerPayload(gains: List<Int>): ByteArray {
        val clamped = com.benegedeniz.budsdynamiceq.data.model.CustomEqualizer.clamp(gains)
        val payload = ByteArray(1 + clamped.size)
        payload[0] = clamped.size.toByte()
        for (i in clamped.indices) {
            payload[i + 1] = clamped[i].toByte()
        }
        return payload
    }

    /**
     * Calculates CRC16 matching the GalaxyBudsClient implementation.
     */
    private fun calculateCrc16(data: ByteArray): Int {
        var crc = 0x0000
        for (b in data) {
            crc = (((crc shr 8) and 0xFF) or ((crc shl 8) and 0xFF00)) and 0xFFFF
            crc = crc xor (b.toInt() and 0xFF)
            crc = crc xor ((crc and 0xFF) shr 4)
            crc = crc xor ((crc shl 12) and 0xFFFF)
            crc = crc xor (((crc and 0xFF) shl 5) and 0xFFFF)
        }
        return crc and 0xFFFF
    }
}
