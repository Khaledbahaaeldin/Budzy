package com.benegedeniz.budsdynamiceq.ui.kit

import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelPicturesTest {
    @Test
    fun everyKnownPairIsListedOnceWithItsOwnPicture() {
        val known = BudsModel.entries - BudsModel.UNKNOWN - BudsModel.SOUNDCORE_OTHER
        assertEquals(known.toSet(), MODELS_IN_ORDER.toSet())
        assertEquals(known.size, MODELS_IN_ORDER.size)
        assertEquals(known.size, known.mapNotNull { it.picture }.toSet().size)
        assertNull(BudsModel.SOUNDCORE_OTHER.picture)
    }
}
