package com.benegedeniz.budsdynamiceq.bluetooth.soundcore

/**
 * Soundcore messages: 5 marker bytes, the command (2), the whole length (2, little endian), the body, and a checksum.
 * Facts from OpenSCQ30 (GPL-3.0). A command is written as 0x0101 for the bytes 01 01.
 */
object SoundcoreFrames {
    private val TO_EARBUDS = byteArrayOf(0x08, 0xEE.toByte(), 0, 0, 0)
    private val FROM_EARBUDS = byteArrayOf(0x09, 0xFF.toByte(), 0, 0, 1)
    private const val HEADER = 9
    private val LENGTHS = HEADER + 1..1024

    fun build(command: Int, body: ByteArray = byteArrayOf()): ByteArray {
        val size = HEADER + body.size + 1
        val start = TO_EARBUDS + byteArrayOf((command shr 8).toByte(), command.toByte(), size.toByte(), (size shr 8).toByte()) + body
        return start + checksum(start, 0, start.size)
    }

    /** Hands every complete message in the first [length] bytes to [onMessage]; returns how many bytes are used up. */
    fun read(buffer: ByteArray, length: Int, onMessage: (command: Int, body: ByteArray) -> Unit): Int {
        fun at(i: Int) = buffer[i].toInt() and 0xFF
        var at = 0
        while (at < length) {
            val left = length - at
            if ((0 until minOf(left, FROM_EARBUDS.size)).any { buffer[at + it] != FROM_EARBUDS[it] }) {
                at++
                continue
            }
            if (left < HEADER) break
            val size = at(at + 7) or (at(at + 8) shl 8)
            if (size !in LENGTHS) {
                at++
                continue
            }
            if (left < size) break
            val last = at + size - 1
            if (buffer[last] != checksum(buffer, at, last)) {
                at++
                continue
            }
            onMessage((at(at + 5) shl 8) or at(at + 6), buffer.copyOfRange(at + HEADER, last))
            at += size
        }
        return at
    }

    private fun checksum(bytes: ByteArray, from: Int, until: Int): Byte {
        var sum = 0
        for (i in from until until) sum += bytes[i]
        return sum.toByte()
    }
}
