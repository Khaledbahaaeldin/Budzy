package com.benegedeniz.budsdynamiceq.bluetooth

import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.SoundcoreFrames
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue

/**
 * Earbuds that answer or refuse, and can hang up. Soundcore ones answer each command in [answers] with its body,
 * the way real pairs do.
 */
class FakeLink(
    private val refuses: Boolean = false,
    private val hangs: Boolean = false,
    @Volatile var answers: Map<Int, ByteArray> = emptyMap(),
) : BudsLink {
    private val incoming = LinkedBlockingQueue<ByteArray>()
    private val closing = CountDownLatch(1)
    @Volatile var isClosed = false

    /** A message that is already on its way when the link closes. */
    @Volatile var lastWords: ByteArray? = null

    override val output = object : ByteArrayOutputStream() {
        @Synchronized
        override fun write(b: ByteArray, off: Int, len: Int) {
            super.write(b, off, len)
            val command = if (len > 6) (b[off + 5].toInt() and 0xFF shl 8) or (b[off + 6].toInt() and 0xFF) else return
            answers[command]?.let { say(soundcore(command, it)) }
        }
    }

    override val input = object : InputStream() {
        override fun read() = throw UnsupportedOperationException()
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val next = incoming.take()
            if (next.isEmpty()) throw IOException("bt socket closed, read return: -1")
            next.copyInto(b, off)
            return next.size
        }
    }

    override fun connect() {
        if (hangs) closing.await()
        if (refuses || hangs) throw IOException("read failed, socket might closed or timeout")
    }

    fun say(bytes: ByteArray) = incoming.put(bytes)
    fun say(command: Int, vararg body: Int) = say(soundcore(command, body.map { it.toByte() }.toByteArray()))
    fun hangUp() = incoming.put(ByteArray(0))
    override fun close() {
        isClosed = true
        closing.countDown()
        lastWords?.let(::say)
        hangUp()
    }

    fun sent(msgId: Byte): Boolean = messages().any { it.first == msgId }
    fun messages() = mutableListOf<Pair<Byte, ByteArray>>().also { found ->
        val bytes = output.toByteArray()
        SppFrames.read(bytes, bytes.size, BudsWire.STANDARD) { id, payload -> found += id to payload }
    }

    /** Everything written so far, as Soundcore commands. Fails on a single byte that is not part of one. */
    fun commands(): List<Pair<Int, List<Byte>>> {
        val bytes = output.toByteArray()
        val found = mutableListOf<Pair<Int, List<Byte>>>()
        var at = 0
        while (at < bytes.size) {
            check(bytes[at] == 0x08.toByte() && bytes[at + 1] == 0xEE.toByte()) { "not a Soundcore message at byte $at" }
            val size = (bytes[at + 7].toInt() and 0xFF) or (bytes[at + 8].toInt() and 0xFF shl 8)
            found += ((bytes[at + 5].toInt() and 0xFF shl 8) or (bytes[at + 6].toInt() and 0xFF)) to bytes.toList().subList(at + 9, at + size - 1)
            at += size
        }
        return found
    }

    fun soundcore(command: Int, body: ByteArray): ByteArray {
        val message = SoundcoreFrames.build(command, body)
        byteArrayOf(0x09, 0xFF.toByte(), 0, 0, 1).copyInto(message)
        message[message.size - 1] = message.dropLast(1).sumOf { it.toInt() }.toByte()
        return message
    }
}
