package com.benegedeniz.budsdynamiceq.ui.home

import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState

/** What Home may offer for the current earbuds. Kept free of Compose so it can be tested directly. */

/** A pair that never says where it is counts as worn: asking to put it in would never end. */
val BudsUiState.bothWorn: Boolean
    get() = isConnected && (!effectiveModel.reportsWearing || placementL == PlacementState.WEARING && placementR == PlacementState.WEARING)

val BudsUiState.anyWorn: Boolean
    get() = isConnected && (!effectiveModel.reportsWearing || placementL == PlacementState.WEARING || placementR == PlacementState.WEARING)

val BudsUiState.currentMode: NoiseControlMode
    get() = activeNoiseControl?.takeIf { effectiveModel.hasNoiseControl } ?: NoiseControlMode.OFF

/** What stands in the mode's place on a pair without noise modes. Only some of those leave the ears open. */
val BudsModel.withoutModesRes: Int
    get() = if (brand == BudsBrand.SOUNDCORE) R.string.connected else R.string.home_open_ear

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

fun isChargingShown(charging: Boolean, battery: Int, placement: PlacementState?): Boolean =
    charging && battery > 0 &&
        (placement == null || placement == PlacementState.CASE || placement == PlacementState.CLOSED_CASE)

/** One battery reading as it is shown. Earbuds report 0 or less while they do not know. */
data class Battery(val percent: Int, val isCharging: Boolean) {
    val isKnown get() = percent > 0
    val isLow get() = isKnown && percent <= 15 && !isCharging
    val level get() = percent.coerceIn(0, 100) / 100f
    val text get() = if (isKnown) "$percent%" else "--"
}

val BudsUiState.leftBattery get() = Battery(batteryL, isChargingShown(chargingL, batteryL, placementL))
val BudsUiState.rightBattery get() = Battery(batteryR, isChargingShown(chargingR, batteryR, placementR))
val BudsUiState.caseBattery get() = Battery(batteryCase, isChargingShown(chargingCase, batteryCase, null))

/** False until the first reading arrives, so nothing shows an empty battery that is not empty. */
val BudsUiState.hasBattery get() = isConnected && (leftBattery.isKnown || rightBattery.isKnown || caseBattery.isKnown)
