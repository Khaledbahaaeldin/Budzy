package com.benegedeniz.budsdynamiceq.bluetooth.soundcore

import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.Recordings.bytes
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.ui.rules.presetsFor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundcoreCommandsTest {
    private fun status(body: ByteArray) = SoundcoreStatus.read(body)!!
    private fun decimal(text: String) = text.trim().split(" ").map { it.toInt() }
    private fun ByteArray.unsigned() = map { it.toInt() and 0xFF }

    private fun assertNoise(expected: String, model: BudsModel, current: String, mode: NoiseControlMode) {
        val command = SoundcoreCommands.noise(model, bytes(current), mode)!!
        assertEquals(0x0681, command.id)
        assertArrayEquals(bytes(expected), command.body)
    }

    @Test
    fun noiseKeepsTheOwnersSettings() {
        val p30i = "00 55 00 00 01 ff 01"
        assertNoise("01 55 01 00 01 ff 01", BudsModel.SOUNDCORE_P30I, p30i, NoiseControlMode.TRANSPARENT)
        assertNoise("02 55 02 00 01 ff 01", BudsModel.SOUNDCORE_P30I, p30i, NoiseControlMode.OFF)
        assertNoise("02 50 01 00 01 01 03", BudsModel.SOUNDCORE_LIBERTY_4_NC, "00 50 01 00 01 01 03", NoiseControlMode.OFF)
        assertNoise("01 50 00 00 00 00 00", BudsModel.SOUNDCORE_LIBERTY_5, "00 50 00 00 00 00 00", NoiseControlMode.TRANSPARENT)
    }

    @Test
    fun noNoiseWhereThereIsNone() {
        assertNull(SoundcoreCommands.noise(BudsModel.SOUNDCORE_P20I, ByteArray(7), NoiseControlMode.OFF))
        assertNull(SoundcoreCommands.noise(BudsModel.SOUNDCORE_P30I, ByteArray(7), NoiseControlMode.ADAPTIVE))
        assertNull(SoundcoreCommands.noise(BudsModel.SOUNDCORE_P30I, ByteArray(7), NoiseControlMode.IGNORE))
        assertNull(SoundcoreCommands.noise(BudsModel.SOUNDCORE_OTHER, ByteArray(7), NoiseControlMode.OFF))
    }

    @Test
    fun pianoMatchesAnkersApp() {
        val command = SoundcoreCommands.equalizer(status(Recordings.R50I), EqPreset.PIANO)!!
        assertEquals(0x0283, command.id)
        assertEquals(decimal("14 0 120 150 150 140 160 170 150 160 120 0 119 123 122 120 123 124 120 125 120 0"), command.body.unsigned())
    }

    @Test
    fun rockUsesTheEarbudsBands() {
        val command = SoundcoreCommands.equalizer(status(Recordings.P30I), EqPreset.ROCK)!!
        assertEquals(0x0283, command.id)
        assertEquals(decimal("17 0 150 140 110 110 130 150 160 170 120 0 122 122 118 119 121 122 122 126 120 0"), command.body.unsigned())
    }

    @Test
    fun liberty4SwitchesHearIdOffButKeepsIt() {
        val now = status(Recordings.LIBERTY_4_NC)
        val command = SoundcoreCommands.equalizer(now, EqPreset.NORMAL)!!
        val body = command.body.toList()
        val hearId = now.hearId!!.toList()
        assertEquals(0x0387, command.id)
        assertEquals(93, body.size)
        assertEquals(listOf<Byte>(0, 0, hearId[46], 0), body.subList(0, 4))
        assertEquals(0.toByte(), body[26])
        assertEquals(hearId.subList(1, 21), body.subList(27, 47))
        assertEquals(hearId.subList(1, 46), body.subList(27, 72))
        val flat = decimal("120 120 120 120 120 120 120 120 120 0")
        assertEquals(flat + flat, command.body.unsigned().subList(4, 24))
        assertEquals(flat + flat + 0, command.body.unsigned().subList(72, 93))
    }

    @Test
    fun liberty5GetsItsOwnEnding() {
        val now = status(Recordings.LIBERTY_5)
        val command = SoundcoreCommands.equalizer(now, EqPreset.ROCK)!!
        val body = command.body.unsigned()
        assertEquals(0x0387, command.id)
        assertEquals(114, body.size)
        val rock = decimal("150 140 110 110 130 150 160 170 120 0")
        assertEquals(decimal("17 0 0 0") + rock + rock + decimal("0 0 0"), body.subList(0, 27))
        assertEquals(now.hearId!!.unsigned().subList(1, 46), body.subList(27, 72))
        val spaced = decimal("150 0 140 0 110 0 110 0 130 0 150 0 160 0 170 0 120 0 0 0")
        assertEquals(spaced + spaced + decimal("0 0"), body.subList(72, 114))
    }

    @Test
    fun anOwnersRockIsOurRock() {
        val ours = SoundcoreCommands.equalizer(status(Recordings.P30I), EqPreset.ROCK)!!.body.toList()
        assertEquals(Recordings.LIBERTY_4_NC_ROCK.toList().subList(37, 49), ours.subList(0, 12))
    }

    @Test
    fun drcMatchesOpenSCQ30() {
        assertEquals(
            listOf(-11, 14, -8, 16, 3, -18, 6, 1),
            SoundcoreCommands.drc(intArrayOf(-60, 60, 23, 120, 22, -120, -4, 16)).toList(),
        )
    }

    @Test
    fun everyNumberIsUsedOnce() {
        assertEquals((0..21).toList(), EqPreset.entries.mapNotNull { it.soundcoreId }.sorted())
        for (preset in EqPreset.entries.filter { it.soundcoreId != null }) {
            assertEquals("$preset", preset.soundcoreId, SoundcoreCommands.equalizer(status(Recordings.P20I), preset)!!.body[0].toInt())
        }
    }

    @Test
    fun presetsFollowTheBrand() {
        val older = listOf(
            EqPreset.DEFAULT, EqPreset.IGNORE, EqPreset.NORMAL, EqPreset.BASS_BOOST, EqPreset.SOFT, EqPreset.DYNAMIC, EqPreset.CLEAR, EqPreset.TREBLE_BOOST,
        )
        assertEquals(older, presetsFor(BudsModel.BUDS_2_PRO))
        assertEquals(older + EqPreset.CUSTOM_1 + EqPreset.CUSTOM_2 + EqPreset.CUSTOM_3, presetsFor(BudsModel.BUDS_3_PRO))
        val soundcore = presetsFor(BudsModel.SOUNDCORE_P20I)
        assertTrue(soundcore.containsAll(listOf(EqPreset.DEFAULT, EqPreset.IGNORE)))
        assertEquals(24, soundcore.size)
        assertFalse(EqPreset.SOFT.isFor(BudsModel.SOUNDCORE_P20I))
        assertFalse(EqPreset.ROCK.isFor(BudsModel.BUDS_2_PRO))
        assertEquals(listOf(EqPreset.DEFAULT, EqPreset.IGNORE), presetsFor(BudsModel.SOUNDCORE_OTHER))
        assertNull(SoundcoreCommands.equalizer(status(Recordings.P20I), EqPreset.SOFT))
        assertNull(SoundcoreCommands.equalizer(status(Recordings.SPACE_A40), EqPreset.ROCK))
    }
}
