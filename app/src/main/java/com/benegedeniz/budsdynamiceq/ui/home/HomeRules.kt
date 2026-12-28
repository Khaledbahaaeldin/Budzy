package com.benegedeniz.budsdynamiceq.ui.home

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
    add(NoiseControlMode.NOISE_CANCELLATION)
    if (model.supportsAdaptiveNC) add(NoiseControlMode.ADAPTIVE)
    if (model.supportsTransparencyNC) add(NoiseControlMode.TRANSPARENT)
}

fun BudsUiState.canUse(mode: NoiseControlMode): Boolean = when {
    !anyWorn -> false
    bothWorn || oneEarbudNoiseControlEnabled -> true
    mode == NoiseControlMode.OFF -> true
    mode == NoiseControlMode.TRANSPARENT ->
        effectiveModel == BudsModel.BUDS_3_PRO || effectiveModel == BudsModel.BUDS_4_PRO
    else -> false
}

/** A rule owns the equalizer while it matches, unless it says to leave the preset alone. */
val BudsUiState.isEqualizerLockedByRule: Boolean
    get() = lastMatchedRule != null && lastMatchedRule.preset != EqPreset.IGNORE

val BudsUiState.shownPreset: EqPreset?
    get() = lastMatchedRule?.preset?.takeIf { it != EqPreset.DEFAULT && it != EqPreset.IGNORE } ?: manualPreset

/** The rendered earbuds are stemless. Models with stems, and unknown ones, get an icon instead. */
fun hasEarbudArt(model: BudsModel): Boolean = when (model) {
    BudsModel.BUDS_2, BudsModel.BUDS_2_PRO, BudsModel.BUDS_FE -> true
    else -> false
}

fun isChargingShown(charging: Boolean, battery: Int, placement: PlacementState?): Boolean =
    charging && battery > 0 &&
        (placement == null || placement == PlacementState.CASE || placement == PlacementState.CLOSED_CASE)
