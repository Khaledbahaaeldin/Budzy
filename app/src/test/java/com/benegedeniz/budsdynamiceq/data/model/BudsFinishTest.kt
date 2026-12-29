package com.benegedeniz.budsdynamiceq.data.model

import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.bluetooth.SppFrames
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BudsFinishTest {
    private fun bytes(hex: String) = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun reported(model: BudsModel, packet: String): BudsFinish? {
        var found: BudsFinish? = null
        bytes(packet).let { SppFrames.read(it, it.size, model.wire) { _, payload -> found = BudsFinish.fromStatus(model, payload) } }
        return found
    }

    @Test
    fun everyPairHasColoursAndEveryColourItsOwnArt() {
        for (model in BudsModel.entries.filter { it.brand == BudsBrand.SAMSUNG } - BudsModel.UNKNOWN) assertTrue("$model", BudsFinish.of(model).size >= if (model == BudsModel.BUDS_ON) 1 else 2)
        assertTrue(BudsFinish.of(BudsModel.UNKNOWN).isEmpty())
        assertEquals(BudsFinish.entries.size * 2, BudsFinish.entries.flatMap { listOf(it.left, it.right) }.toSet().size)
        for (model in BudsModel.entries) BudsFinish.of(model).map { it.nameRes }.let { assertEquals("$model", it.size, it.toSet().size) }
        val ids = BudsFinish.entries.flatMap { it.ids }
        assertEquals(ids.size, ids.toSet().size)
    }

    /** Messages captured from real pairs by the GalaxyBudsClient project. */
    @Test
    fun earbudsReportTheirOwnColour() {
        assertEquals(BudsFinish.BUDS_PLUS_BLACK, reported(BudsModel.BUDS_PLUS, "fd1b10610d00575401001165000000030022010401040100000003001e55dd"))
        assertEquals(BudsFinish.BUDS_LIVE_WHITE, reported(BudsModel.BUDS_LIVE, "fd1c106109010f610100116400000022010017011701000003001000000281dd"))
        assertEquals(BudsFinish.BUDS_PRO_BLACK, reported(BudsModel.BUDS_PRO, "fd290c610a02595e010113640001002200002a012a0101000355000201000002001000010000220200009d24dd"))
        assertEquals(BudsFinish.BUDS_2_OLIVE, reported(BudsModel.BUDS_2, "fd2810610a0364640101113300033f2201003c013c0102000366000100100000000011020101000000bea3dd"))
        assertEquals(BudsFinish.BUDS_2_PRO_GRAPHITE, reported(BudsModel.BUDS_2_PRO, "fd3100610d046464010033580001bf220001460146010000033500030010010101013203010101000cae0100030001000101b637dd"))
        assertNull(reported(BudsModel.BUDS, "fe0112610300465f0100000000020107002201a575ee"))
        assertNull(BudsFinish.fromStatus(BudsModel.BUDS_2_PRO, bytes("0d04")))
        // No capture from Buds Core yet, so only its colour codes: 322 is black, 323 is white.
        fun core(id: Int) = BudsFinish.fromStatus(BudsModel.BUDS_CORE, ByteArray(44).also { for (at in listOf(14, 16)) { it[at] = id.toByte(); it[at + 1] = (id shr 8).toByte() } })
        assertEquals(BudsFinish.BUDS_CORE_BLACK, core(322))
        assertEquals(BudsFinish.BUDS_CORE_WHITE, core(323))
        // The Buds On status from GalaxyBudsClient's tests, up to the colour: 0x016B is black.
        assertEquals(BudsFinish.BUDS_ON_BLACK, BudsFinish.fromStatus(BudsModel.BUDS_ON, bytes("010f594a0100132a0106ad6600006b016b01") + ByteArray(45)))
    }

    @Test
    fun asksOnceAndAgainAfterTheModelChanges() {
        val connected = BudsUiState(isConnected = true, connectedModel = BudsModel.BUDS_2_PRO, effectiveModel = BudsModel.BUDS_2_PRO)
        assertTrue(connected.needsFinish)
        assertEquals("a stand-in until known", BudsFinish.BUDS_2_PRO_GRAPHITE, connected.finish)

        val told = connected.copy(detectedFinish = BudsFinish.BUDS_2_PRO_VIOLET)
        assertTrue(told.needsFinish)
        assertEquals(BudsFinish.BUDS_2_PRO_VIOLET, told.finish)

        val picked = told.copy(savedFinish = BudsFinish.BUDS_2_PRO_WHITE)
        assertFalse(picked.needsFinish)
        assertEquals("the pick wins", BudsFinish.BUDS_2_PRO_WHITE, picked.finish)

        val other = picked.copy(modelOverride = BudsModel.BUDS_FE, effectiveModel = BudsModel.BUDS_FE)
        assertTrue(other.needsFinish)
        assertEquals(BudsFinish.BUDS_FE_WHITE, other.finish)

        val single = connected.copy(connectedModel = BudsModel.BUDS_ON, effectiveModel = BudsModel.BUDS_ON)
        assertFalse("one colour leaves nothing to ask", single.needsFinish)
        assertEquals(BudsFinish.BUDS_ON_BLACK, single.finish)

        assertFalse(connected.copy(isConnected = false).needsFinish)
        assertFalse(connected.copy(effectiveModel = BudsModel.UNKNOWN).needsFinish)
        assertNull(connected.copy(effectiveModel = BudsModel.UNKNOWN).finish)
    }
}
