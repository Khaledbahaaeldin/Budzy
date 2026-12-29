package com.benegedeniz.budsdynamiceq.bluetooth

import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Test

class BudsBrandTest {
    private val soundcore = UUID.fromString("0cf12d31-fac3-4553-bd80-d6832e7b3947")
    private val serial = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")

    @Test
    fun theServiceGivesSoundcoreAway() {
        assertEquals(BudsBrand.SOUNDCORE, BudsBrand.of("My buds", listOf(serial, soundcore)))
        assertEquals(soundcore, BudsBrand.soundcoreService(listOf(serial, soundcore)))
    }

    @Test
    fun aRenamedSoundcoreIsStillOne() {
        assertEquals(BudsBrand.SOUNDCORE, BudsBrand.of("Galaxy Buds2", listOf(soundcore)))
    }

    @Test
    fun budsPlusStayWithSamsung() {
        assertEquals(BudsBrand.SAMSUNG, BudsBrand.of("Galaxy Buds+", listOf(serial)))
        assertEquals(BudsBrand.SAMSUNG, BudsBrand.of(null, emptyList()))
    }

    @Test
    fun theNameHelpsBeforeServicesAreKnown() {
        assertEquals(BudsBrand.SOUNDCORE, BudsBrand.of("soundcore P30i", emptyList()))
        assertEquals(serial, BudsBrand.soundcoreService(emptyList()))
    }

    @Test
    fun namesMapToModels() {
        val names = mapOf(
            "soundcore P20i" to BudsModel.SOUNDCORE_P20I, "soundcore P25i" to BudsModel.SOUNDCORE_P20I, "soundcore R50i" to BudsModel.SOUNDCORE_P20I,
            "soundcore P30i" to BudsModel.SOUNDCORE_P30I, "soundcore R50i NC" to BudsModel.SOUNDCORE_P30I,
            "soundcore Liberty 4 NC" to BudsModel.SOUNDCORE_LIBERTY_4_NC, "soundcore Liberty 5" to BudsModel.SOUNDCORE_LIBERTY_5,
            "soundcore Liberty 5 Pro" to BudsModel.SOUNDCORE_OTHER, "soundcore Liberty 5 Pro Max" to BudsModel.SOUNDCORE_OTHER,
            "soundcore Liberty 4" to BudsModel.SOUNDCORE_OTHER, "soundcore Space A40" to BudsModel.SOUNDCORE_OTHER,
            "Galaxy Buds2 Pro" to BudsModel.BUDS_2_PRO,
        )
        assertEquals(names, names.mapValues { BudsModel.fromName(it.key) })
    }

    @Test
    fun serialsDecide() {
        assertEquals(BudsModel.SOUNDCORE_P20I, BudsModel.fromSoundcoreSerial("3949ABCDEFABCDEF"))
        assertEquals(BudsModel.SOUNDCORE_LIBERTY_5, BudsModel.fromSoundcoreSerial("3957ABCDEFABCDEF"))
        for (serial in listOf("3936abcdefabcdef", "", "3949", "3949ABCDEF ABCDE")) assertEquals(serial, BudsModel.SOUNDCORE_OTHER, BudsModel.fromSoundcoreSerial(serial))
    }

    @Test fun shortNamesLeaveTheBrandOut() {
        assertEquals("Buds2 Pro", BudsBrand.shorten("Galaxy Buds2 Pro"))
        assertEquals("P25i", BudsBrand.shorten("soundcore P25i"))
        assertEquals("Liberty 4 NC", BudsBrand.shorten("Soundcore Liberty 4 NC"))
        for (whole in listOf("Soundcore earbuds", "soundcore", "soundcore ", "My earbuds")) assertEquals(whole, BudsBrand.shorten(whole))
    }
}
