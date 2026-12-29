package com.benegedeniz.budsdynamiceq.bluetooth

import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.content.Context
import com.benegedeniz.budsdynamiceq.data.repository.DeviceStateRepository
import com.benegedeniz.budsdynamiceq.data.repository.SettingsRepository
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ReconnectTest {
    /** Earbuds that answer or refuse, and can hang up. */
    private class FakeLink(private val refuses: Boolean = false, private val hangs: Boolean = false) : BudsLink {
        private val incoming = LinkedBlockingQueue<ByteArray>()
        private val closing = java.util.concurrent.CountDownLatch(1)
        @Volatile var isClosed = false
        override val output = ByteArrayOutputStream()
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
        fun hangUp() = incoming.put(ByteArray(0))
        override fun close() {
            isClosed = true
            closing.countDown()
            hangUp()
        }

        fun sent(msgId: Byte): Boolean = messages().any { it.first == msgId }
        fun messages() = mutableListOf<Pair<Byte, ByteArray>>().also { found ->
            val bytes = synchronized(output) { output.toByteArray() }
            SppFrames.read(bytes, bytes.size, BudsWire.STANDARD) { id, payload -> found += id to payload }
        }
    }

    private val context: Context = RuntimeEnvironment.getApplication()
    private val state = DeviceStateRepository()
    private val links = CopyOnWriteArrayList<FakeLink>()
    private var next: (Int) -> FakeLink = { FakeLink() }
    private val controller = BudsController(context, state, SettingsRepository(context), { _, _ -> next(links.size).also { links += it } }, retryDelayMs = 20)
    private val live = BluetoothAdapter.getDefaultAdapter().getRemoteDevice("A4:C1:38:4E:09:D3")
    private val liveStatus = "fd1c106109010f610100116400000022010017011701000003001000000281dd".chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun until(what: String, timeout: Long = 5000, met: () -> Boolean) {
        val end = System.currentTimeMillis() + timeout
        while (!met()) {
            assertTrue("never happened: $what", System.currentTimeMillis() < end)
            Thread.sleep(5)
        }
    }

    private fun connect() {
        controller.setModelOverride(BudsModel.BUDS_LIVE)
        SettingsRepository(context).saveModelOverride(live.address, BudsModel.BUDS_LIVE)
        controller.connect(live)
    }

    @After fun end() = controller.disconnect()

    @Test
    fun aDroppedConnectionComesBack() {
        connect()
        until("connected") { state.isConnected.value }
        links[0].hangUp()
        until("a second link") { links.size == 2 && state.isConnected.value }
        assertTrue(links[0].isClosed)
        assertFalse(links[1].isClosed)
    }

    @Test
    fun earbudsThatKeepLeavingEndWithAReason() {
        next = { FakeLink().apply { hangUp() } }
        connect()
        until("gave up") { !state.isConnecting.value && !state.isConnected.value }
        assertEquals(1 + ReconnectPolicy.MAX_QUICK_DROPS, links.size)
        assertTrue(state.isDropping.value)
        controller.disconnect() // What the service does when it stops itself.
        assertTrue("the reason stays visible", state.isDropping.value)
        next = { FakeLink() }
        connect()
        assertFalse("a new try starts clean", state.isDropping.value)
    }

    @Test
    fun silentEarbudsAreNotCalledDropping() {
        next = { FakeLink(refuses = true) }
        connect()
        until("gave up") { !state.isConnecting.value }
        assertEquals(5, links.size)
        assertFalse(state.isDropping.value)
    }

    /** Between two tries the service must never see "neither connected nor connecting", or it stops and hangs up for good. */
    @Test
    fun theServiceSeesNoGap() {
        connect()
        until("connected") { state.isConnected.value }
        var gaps = 0
        var stop = false
        val watcher = Thread { while (!stop) if (!state.isConnecting.value && !state.isConnected.value && !state.isConnecting.value) gaps++ }.apply { start() }
        repeat(3) { round ->
            links.last().hangUp()
            until("link ${round + 2}") { links.size == round + 2 && state.isConnected.value }
        }
        stop = true
        watcher.join()
        assertEquals(0, gaps)
    }

    @Test
    fun anOldAttemptCannotCloseTheNewOne() {
        next = { if (it == 0) FakeLink(hangs = true) else FakeLink() }
        connect()
        until("first attempt") { links.size == 1 }
        connect()
        until("connected") { state.isConnected.value }
        Thread.sleep(200)
        assertTrue(links[0].isClosed)
        assertFalse(links[1].isClosed)
        assertTrue(state.isConnected.value)
        assertEquals(2, links.size)
    }

    @Test
    fun disconnectingStaysDisconnected() {
        connect()
        until("connected") { state.isConnected.value }
        controller.disconnect()
        Thread.sleep(200)
        assertFalse(state.isConnected.value || state.isConnecting.value || state.isDropping.value)
        assertEquals(1, links.size)
    }

    @Test
    fun greetsOnceAndLeavesTheMissingSensorAlone() {
        connect()
        until("connected") { state.isConnected.value }
        links[0].say(liveStatus)
        links[0].say(liveStatus)
        until("the greeting") { links[0].sent(SppPacketEncoder.MSG_ID_MANAGER_INFO) }
        controller.kickstartSpatialSensor()
        controller.stopSpatialSensor()
        Thread.sleep(1800)
        val greetings = links[0].messages().filter { it.first == SppPacketEncoder.MSG_ID_MANAGER_INFO }
        assertEquals(listOf(listOf<Byte>(1, 1, 35)), greetings.map { it.second.toList() })
        assertFalse(links[0].sent(SppPacketEncoder.MSG_ID_SET_SPATIAL_AUDIO))
        assertFalse(links[0].sent(SppPacketEncoder.MSG_ID_SPATIAL_AUDIO_CONTROL))
    }

    @Test
    fun aLongConnectionOnlyReturnsWhileThePhoneStillHasTheEarbuds() {
        val long = ReconnectPolicy.STABLE_MS
        assertTrue(ReconnectPolicy().retryAfterDrop(long, audioConnected = true, inCase = false))
        assertFalse("taken by another device", ReconnectPolicy().retryAfterDrop(long, audioConnected = false, inCase = false))
        assertFalse("put away", ReconnectPolicy().retryAfterDrop(long, audioConnected = true, inCase = true))
        val policy = ReconnectPolicy()
        repeat(ReconnectPolicy.MAX_QUICK_DROPS) { assertTrue(policy.retryAfterDrop(3200, audioConnected = false, inCase = false)) }
        assertFalse(policy.retryAfterDrop(3200, audioConnected = true, inCase = false))
        assertTrue(policy.isDropping)
    }
}
