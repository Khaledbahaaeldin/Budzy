package com.benegedeniz.budsdynamiceq.ui.home

import androidx.annotation.DrawableRes
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState

/** What Home may offer for the current earbuds. Kept free of Compose so it can be tested directly. */

val BudsUiState.bothWorn: Boolean
    get() = isConnected && placementL == PlacementState.WEARING && placementR == PlacementState.WEARING

val BudsUiState.anyWorn: Boolean
    get() = isConnected && (placementL == PlacementState.WEARING || placementR == PlacementState.WEARING)

val BudsUiState.currentMode: NoiseControlMode
    get() = activeNoiseControl ?: NoiseControlMode.OFF

/** Ordered from closed off to open, so neighbours in the row are neighbours in sound. */
fun availableModes(model: BudsModel): List<NoiseControlMode> = buildList {
    add(NoiseControlMode.OFF)
    if (model.supportsAnc) add(NoiseControlMode.NOISE_CANCELLATION)
    if (model.supportsAdaptiveNC) add(NoiseControlMode.ADAPTIVE)
    if (model.supportsTransparencyNC) add(NoiseControlMode.TRANSPARENT)
}

fun BudsUiState.canUse(mode: NoiseControlMode): Boolean = when {
    !anyWorn -> false
    bothWorn || oneEarbudNoiseControlEnabled -> true
    mode == NoiseControlMode.OFF -> true
    mode == NoiseControlMode.TRANSPARENT -> effectiveModel.allowsAmbientWithOneEarbud
    else -> false
}

/** A rule owns the equalizer while it matches, unless it says to leave the preset alone. */
val BudsUiState.isEqualizerLockedByRule: Boolean
    get() = lastMatchedRule != null && lastMatchedRule.preset != EqPreset.IGNORE

val BudsUiState.shownPreset: EqPreset?
    get() = lastMatchedRule?.preset?.takeIf { it != EqPreset.DEFAULT && it != EqPreset.IGNORE } ?: manualPreset

/** The rendered sheets of a pair: left shows its touch face, right shows the side that goes in the ear. */
class EarbudSheets(@param:DrawableRes val left: Int, @param:DrawableRes val right: Int)

/** Every model has its own render; an unknown one gets an icon instead. */
fun earbudSheets(model: BudsModel): EarbudSheets? = when (model) {
    BudsModel.BUDS -> EarbudSheets(R.drawable.bud_buds_left, R.drawable.bud_buds_right)
    BudsModel.BUDS_PLUS -> EarbudSheets(R.drawable.bud_buds_plus_left, R.drawable.bud_buds_plus_right)
    BudsModel.BUDS_LIVE -> EarbudSheets(R.drawable.bud_buds_live_left, R.drawable.bud_buds_live_right)
    BudsModel.BUDS_PRO -> EarbudSheets(R.drawable.bud_buds_pro_left, R.drawable.bud_buds_pro_right)
    BudsModel.BUDS_2 -> EarbudSheets(R.drawable.bud_buds_2_left, R.drawable.bud_buds_2_right)
    BudsModel.BUDS_2_PRO -> EarbudSheets(R.drawable.bud_buds_2_pro_left, R.drawable.bud_buds_2_pro_right)
    BudsModel.BUDS_FE -> EarbudSheets(R.drawable.bud_buds_fe_left, R.drawable.bud_buds_fe_right)
    BudsModel.BUDS_3 -> EarbudSheets(R.drawable.bud_buds_3_left, R.drawable.bud_buds_3_right)
    BudsModel.BUDS_3_PRO -> EarbudSheets(R.drawable.bud_buds_3_pro_left, R.drawable.bud_buds_3_pro_right)
    BudsModel.BUDS_3_FE -> EarbudSheets(R.drawable.bud_buds_3_fe_left, R.drawable.bud_buds_3_fe_right)
    BudsModel.BUDS_4 -> EarbudSheets(R.drawable.bud_buds_4_left, R.drawable.bud_buds_4_right)
    BudsModel.BUDS_4_PRO -> EarbudSheets(R.drawable.bud_buds_4_pro_left, R.drawable.bud_buds_4_pro_right)
    BudsModel.UNKNOWN -> null
}

fun isChargingShown(charging: Boolean, battery: Int, placement: PlacementState?): Boolean =
    charging && battery > 0 &&
        (placement == null || placement == PlacementState.CASE || placement == PlacementState.CLOSED_CASE)
