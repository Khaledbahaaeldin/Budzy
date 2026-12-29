package com.benegedeniz.budsdynamiceq.ui.home

import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.EqRule
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import com.benegedeniz.budsdynamiceq.ui.flow.actionGroups
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeRulesTest {
    private val worn = BudsUiState(
        isConnected = true, effectiveModel = BudsModel.BUDS_2_PRO,
        placementL = PlacementState.WEARING, placementR = PlacementState.WEARING,
    )

    @Test
    fun everyModeIsOpenWithBothEarbudsIn() {
        assertTrue(availableModes(BudsModel.BUDS_2_PRO).all(worn::canUse))
    }

    @Test
    fun oneEarbudOnlyAllowsOffUnlessTheSettingIsOn() {
        val one = worn.copy(placementR = PlacementState.CASE)
        assertTrue(one.canUse(NoiseControlMode.OFF))
        assertFalse(one.canUse(NoiseControlMode.NOISE_CANCELLATION))
        assertFalse(one.canUse(NoiseControlMode.TRANSPARENT))
        assertTrue(one.copy(oneEarbudNoiseControlEnabled = true).canUse(NoiseControlMode.NOISE_CANCELLATION))
        assertTrue(one.copy(effectiveModel = BudsModel.BUDS_3_PRO).canUse(NoiseControlMode.TRANSPARENT))
    }

    @Test
    fun nothingIsOpenWithoutEarbudsInOrConnection() {
        val out = worn.copy(placementL = PlacementState.IDLE, placementR = PlacementState.CASE)
        assertFalse(availableModes(BudsModel.BUDS_2_PRO).any(out::canUse))
        assertFalse(worn.copy(isConnected = false).canUse(NoiseControlMode.OFF))
    }

    @Test
    fun modesFollowTheModel() {
        BudsModel.entries.forEach {
            val modes = availableModes(it)
            assertEquals(it.supportsAdaptiveNC, NoiseControlMode.ADAPTIVE in modes)
            assertEquals(it.supportsTransparencyNC, NoiseControlMode.TRANSPARENT in modes)
        }
    }

    @Test
    fun openEarPairsHaveNoNoiseModes() {
        assertEquals(listOf(BudsModel.BUDS_ON), BudsModel.entries.filter { it.brand == BudsBrand.SAMSUNG && !it.hasNoiseControl })
        assertEquals(listOf(NoiseControlMode.OFF), availableModes(BudsModel.BUDS_ON))
        assertEquals(NoiseControlMode.OFF, worn.copy(effectiveModel = BudsModel.BUDS_ON, activeNoiseControl = NoiseControlMode.TRANSPARENT).currentMode)
        assertEquals(6.toByte(), BudsModel.BUDS_ON.customEqualizerMode)
        assertEquals(7.toByte(), BudsModel.BUDS_4_PRO.customEqualizerMode)
        assertFalse(actionGroups(BudsModel.BUDS_ON).any { it.first == R.string.action_group_noise_controls })
    }

    @Test
    fun ruleOwnsTheEqualizerUnlessItIgnoresIt() {
        val rule = EqRule(keyword = "jazz", preset = EqPreset.BASS_BOOST, priority = 0)
        val matched = worn.copy(lastMatchedRule = rule, manualPreset = EqPreset.CUSTOM_1)
        assertTrue(matched.isEqualizerLockedByRule)
        assertEquals(EqPreset.BASS_BOOST, matched.shownPreset)
        val ignoring = matched.copy(lastMatchedRule = rule.copy(preset = EqPreset.IGNORE))
        assertFalse(ignoring.isEqualizerLockedByRule)
        assertEquals(EqPreset.CUSTOM_1, ignoring.shownPreset)
    }

    @Test
    fun shapesBlendAndStretchPastTheEnds() {
        val shapes = listOf(RadialShape.Circle, RadialShape.Bloom)
        val out = FloatArray(RadialShape.POINTS)
        blendAt(shapes, .5f, out)
        assertEquals((shapes[0].radii[0] + shapes[1].radii[0]) / 2, out[0], 1e-4f)
        blendAt(shapes, 1.2f, out)
        assertTrue(out[0] > shapes[1].radii[0])
        blendAt(listOf(RadialShape.Circle), 3f, out)
        assertEquals(1f, out[0], 1e-4f)
    }
}
