package com.benegedeniz.budsdynamiceq.bluetooth.soundcore

import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.Recordings.bytes
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundcoreStatusTest {
    private fun read(body: ByteArray) = SoundcoreStatus.read(body)!!
    private fun mode(body: ByteArray) = SoundcoreStatus.noiseMode(read(body).noise!!)

    private fun assertUnknown(body: ByteArray) = read(body).run {
        assertEquals(BudsModel.SOUNDCORE_OTHER, model)
        assertEquals(listOf(null, null, null, null, null), listOf(left, right, case, noise, hearId))
        assertFalse(chargingLeft || chargingRight || isHearIdOn)
    }

    @Test
    fun readsEveryRecording() {
        fun check(body: ByteArray, model: BudsModel, left: Int, right: Int, case: Int? = null) =
            read(body).let { assertEquals(listOf(model, left, right, case), listOf(it.model, it.left, it.right, it.case)) }
        check(Recordings.P20I, BudsModel.SOUNDCORE_P20I, 60, 80)
        check(Recordings.R50I, BudsModel.SOUNDCORE_P20I, 60, 60)
        check(Recordings.P25I, BudsModel.SOUNDCORE_P20I, 100, 100)
        check(Recordings.P30I, BudsModel.SOUNDCORE_P30I, 50, 60)
        check(Recordings.P30I_NEWER, BudsModel.SOUNDCORE_P30I, 60, 60)
        check(Recordings.LIBERTY_4_NC, BudsModel.SOUNDCORE_LIBERTY_4_NC, 40, 80, 40)
        check(Recordings.LIBERTY_4_NC_ROCK, BudsModel.SOUNDCORE_LIBERTY_4_NC, 100, 100, 60)
        check(Recordings.LIBERTY_4_NC_NEWER, BudsModel.SOUNDCORE_LIBERTY_4_NC, 100, 100, 80)
        check(Recordings.LIBERTY_5, BudsModel.SOUNDCORE_LIBERTY_5, 90, 90, 30)
    }

    @Test
    fun aMissingEarbudIsNotABattery() {
        assertNull(read(Recordings.P20I_LEFT_MISSING).left)
        assertEquals(80, read(Recordings.P20I_LEFT_MISSING).right)
    }

    @Test
    fun onlyOneMeansCharging() {
        val worn = read(Recordings.P30I)
        assertFalse(worn.chargingLeft || worn.chargingRight)
        val docked = read(Recordings.P30I.copyOf().also { it[4] = 1 })
        assertTrue(docked.chargingLeft)
        assertFalse(docked.chargingRight)
    }

    @Test
    fun readsTheNoiseMode() {
        assertArrayEquals(bytes("00 55 00 00 01 ff 01"), read(Recordings.P30I).noise)
        assertArrayEquals(bytes("00 50 01 00 01 01 03"), read(Recordings.LIBERTY_4_NC).noise)
        assertArrayEquals(bytes("00 50 00 00 00 00 00"), read(Recordings.LIBERTY_5).noise)
        for (body in listOf(Recordings.P30I, Recordings.LIBERTY_4_NC, Recordings.LIBERTY_5)) assertEquals(NoiseControlMode.NOISE_CANCELLATION, mode(body))
        assertEquals(NoiseControlMode.OFF, mode(Recordings.LIBERTY_4_NC_NEWER))
        assertEquals(NoiseControlMode.TRANSPARENT, SoundcoreStatus.noiseMode(byteArrayOf(1)))
        assertNull(SoundcoreStatus.noiseMode(byteArrayOf(9)))
        assertNull(SoundcoreStatus.noiseMode(byteArrayOf()))
        assertNull(read(Recordings.P20I).noise)
    }

    @Test
    fun readsLdacWhereThePlaceIsKnown() {
        assertEquals(false, read(Recordings.LIBERTY_5).ldac)
        assertEquals(true, read(Recordings.LIBERTY_5.copyOf().also { it[129] = 1 }).ldac)
        for (body in listOf(Recordings.P20I, Recordings.P30I, Recordings.LIBERTY_4_NC)) assertNull(read(body).ldac)
    }

    @Test
    fun seesHearId() {
        for (body in listOf(Recordings.LIBERTY_4_NC, Recordings.LIBERTY_5)) {
            assertEquals(48, read(body).hearId!!.size)
            assertTrue(read(body).isHearIdOn)
        }
        assertFalse(read(Recordings.LIBERTY_4_NC_ROCK).isHearIdOn)
    }

    @Test
    fun anUnknownModelStillConnects() = assertUnknown(Recordings.SPACE_A40)

    @Test
    fun liberty5ProIsNotALiberty5() {
        assertUnknown(Recordings.LIBERTY_5_PRO)
        val serialInFrontOfLiberty5 = Recordings.LIBERTY_5_PRO.copyOf().also { "3957ABCDEFABCDEF".toByteArray().copyInto(it, 31) }
        assertUnknown(serialInFrontOfLiberty5)
    }

    @Test
    fun shortOrEmptyBodiesAreRefused() {
        assertNull(SoundcoreStatus.read(byteArrayOf()))
        assertNull(SoundcoreStatus.read(Recordings.P20I.copyOf(31)))
    }

    @Test
    fun aKnownCodeWithAStrangeReplyIsUnknown() {
        assertUnknown(Recordings.LIBERTY_4_NC.copyOf(100))
        assertUnknown(Recordings.LIBERTY_5.copyOf(120))
    }

    @Test
    fun nothingReadsMoreThanFull() {
        assertEquals(100, SoundcoreStatus.percent(BudsModel.SOUNDCORE_P20I, 9))
        assertEquals(0, SoundcoreStatus.percent(BudsModel.SOUNDCORE_P20I, 0))
        assertEquals(10, SoundcoreStatus.percent(BudsModel.SOUNDCORE_LIBERTY_5, 0))
        assertEquals(100, SoundcoreStatus.percent(BudsModel.SOUNDCORE_LIBERTY_5, 9))
        for (model in BudsModel.entries.filter { it.soundcoreCode != null }) assertNull("$model", SoundcoreStatus.percent(model, 255))
    }
}
