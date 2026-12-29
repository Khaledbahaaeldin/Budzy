package com.benegedeniz.budsdynamiceq.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/** One serial connection to the earbuds. [close] also ends a [connect] or a read that is still waiting. */
interface BudsLink {
    val input: InputStream
    val output: OutputStream
    fun connect()
    fun close()
}

class SocketLink(private val socket: BluetoothSocket) : BudsLink {
    override val input: InputStream get() = socket.inputStream
    override val output: OutputStream get() = socket.outputStream
    @SuppressLint("MissingPermission") override fun connect() = socket.connect()
    override fun close() = socket.close()

    companion object {
        @SuppressLint("MissingPermission")
        fun open(device: BluetoothDevice, service: UUID): BudsLink = SocketLink(device.createRfcommSocketToServiceRecord(service))
    }
}

/**
 * Decides whether to try again after a failed or lost connection.
 * Samsung's own app takes the earbuds back within seconds, so a short connection is worth repeating a few times.
 */
class ReconnectPolicy {
    private var failures = 0
    private var hadLink = false
    private var quickDrops = 0

    /** The earbuds answered, but do not stay. */
    val isDropping: Boolean get() = quickDrops > 0

    fun retryAfterFailure(): Boolean = ++failures < if (hadLink) 3 else 5

    /**
     * [audioConnected]: the phone still plays through the earbuds. Without it they left on purpose,
     * and connecting again would pull them away from another device.
     */
    fun retryAfterDrop(lastedMs: Long, audioConnected: Boolean, inCase: Boolean): Boolean {
        failures = 0
        hadLink = true
        if (lastedMs >= STABLE_MS) {
            quickDrops = 0
            return audioConnected && !inCase
        }
        quickDrops++
        return quickDrops <= MAX_QUICK_DROPS
    }

    companion object {
        const val STABLE_MS = 30_000L
        const val MAX_QUICK_DROPS = 3
    }
}
