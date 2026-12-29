package com.benegedeniz.budsdynamiceq.bluetooth.soundcore

import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.Recordings.bytes
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class SoundcoreFramesTest {
    private val battery = bytes("09ff000001 0103 0c00 0304 20")

    private fun read(buffer: ByteArray, length: Int = buffer.size): Pair<Int, List<Pair<Int, List<Byte>>>> {
        val found = mutableListOf<Pair<Int, List<Byte>>>()
        val used = SoundcoreFrames.read(buffer, length) { command, body -> found += command to body.toList() }
        return used to found
    }

    @Test
    fun buildsTheStateRequest() {
        assertArrayEquals(bytes("08ee000000 0101 0a00 02"), SoundcoreFrames.build(0x0101))
    }

    @Test
    fun readsABatteryMessage() {
        assertEquals(12 to listOf(0x0103 to listOf<Byte>(3, 4)), read(battery))
    }

    @Test
    fun waitsForTheRest() {
        for (cut in 1 until battery.size) assertEquals("$cut", 0 to emptyList<Any>(), read(battery, cut))
        assertEquals(1, read(battery).second.size)
    }

    @Test
    fun skipsNoiseAndBadChecksums() {
        val broken = battery.copyOf().also { it[it.size - 1] = 0x21 }
        val all = byteArrayOf(0x55) + broken + battery
        assertEquals(all.size to listOf(0x0103 to listOf<Byte>(3, 4)), read(all))
    }

    @Test
    fun survivesImpossibleLengths() {
        val all = bytes("09ff000001 0103 0300") + bytes("09ff000001 0103 ffff") + battery
        assertEquals(all.size to listOf(0x0103 to listOf<Byte>(3, 4)), read(all))
    }
}
