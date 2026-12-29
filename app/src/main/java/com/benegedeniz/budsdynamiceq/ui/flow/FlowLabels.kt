package com.benegedeniz.budsdynamiceq.ui.flow

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.FlowAction
import com.benegedeniz.budsdynamiceq.data.model.GestureAction

fun GestureAction.label(model: BudsModel): Int = if (this == GestureAction.NC_TOGGLE && !model.supportsTransparencyNC) R.string.action_nc_toggle_off else displayNameRes

val GestureAction.icon: ImageVector
    get() = when (this) {
        GestureAction.PLAY_PAUSE, GestureAction.PLAY -> Icons.Rounded.PlayArrow
        GestureAction.PAUSE -> Icons.Rounded.Pause
        GestureAction.SET_VOLUME, GestureAction.MODIFY_VOLUME_INCREASE -> Icons.AutoMirrored.Rounded.VolumeUp
        GestureAction.MODIFY_VOLUME_DECREASE -> Icons.AutoMirrored.Rounded.VolumeDown
        GestureAction.NEXT_TRACK -> Icons.Rounded.SkipNext
        GestureAction.PREVIOUS_TRACK -> Icons.Rounded.SkipPrevious
        GestureAction.ANNOUNCE_TRACK -> Icons.Rounded.MusicNote
        GestureAction.NC_TOGGLE -> Icons.Rounded.SwapHoriz
        GestureAction.NC_ACTIVE -> Icons.Rounded.NoiseAware
        GestureAction.NC_OFF -> Icons.Rounded.NoiseControlOff
        GestureAction.NC_TRANSPARENT -> Icons.Rounded.Hearing
        GestureAction.NC_ADAPTIVE -> Icons.Rounded.AutoAwesome
        GestureAction.VOICE_ASSISTANT -> Icons.Rounded.Mic
        GestureAction.ACCEPT_CALL -> Icons.Rounded.Call
        GestureAction.REJECT_CALL -> Icons.Rounded.CallEnd
        GestureAction.READ_NOTIFICATIONS -> Icons.Rounded.Notifications
        GestureAction.LAUNCH_APP -> Icons.Rounded.Apps
        GestureAction.SPEAK_TEXT -> Icons.Rounded.RecordVoiceOver
        GestureAction.FIT_TEST -> Icons.Rounded.Headphones
        GestureAction.NO_ACTION -> Icons.Rounded.Block
    }

/** The entry in the action list a step was made from. Waits are not in that list. */
val FlowAction.kind: GestureAction?
    get() = when (this) {
        is FlowAction.SystemAction -> action
        is FlowAction.AppAction -> GestureAction.LAUNCH_APP
        is FlowAction.VolumeAction -> GestureAction.SET_VOLUME
        is FlowAction.ModifyVolumeAction -> if (increase) GestureAction.MODIFY_VOLUME_INCREASE else GestureAction.MODIFY_VOLUME_DECREASE
        is FlowAction.TtsAction -> GestureAction.SPEAK_TEXT
        is FlowAction.DelayAction -> null
    }

val FlowAction.icon: ImageVector get() = kind?.icon ?: Icons.Rounded.Timer

fun GestureAction.toStep(): FlowAction = when (this) {
    GestureAction.LAUNCH_APP -> FlowAction.AppAction()
    GestureAction.SET_VOLUME -> FlowAction.VolumeAction()
    GestureAction.MODIFY_VOLUME_INCREASE -> FlowAction.ModifyVolumeAction(increase = true)
    GestureAction.MODIFY_VOLUME_DECREASE -> FlowAction.ModifyVolumeAction(increase = false)
    GestureAction.SPEAK_TEXT -> FlowAction.TtsAction()
    else -> FlowAction.SystemAction(this)
}

/** A step in a few words, for the chips on cards. */
@Composable
fun FlowAction.shortText(model: BudsModel): String = shortText(LocalContext.current, model)

fun FlowAction.shortText(context: Context, model: BudsModel): String = when (this) {
    is FlowAction.SystemAction -> context.getString(action.label(model))
    is FlowAction.DelayAction -> context.getString(R.string.action_delay_ms, ms)
    is FlowAction.AppAction -> if (packageName.isEmpty()) context.getString(R.string.action_launch_app) else context.getString(R.string.action_open_app, appName)
    is FlowAction.VolumeAction -> context.getString(R.string.action_set_volume_pct, percentage)
    is FlowAction.ModifyVolumeAction -> context.getString(if (increase) R.string.action_increase_volume_pct else R.string.action_decrease_volume_pct, percentage)
    is FlowAction.TtsAction -> if (text.isBlank()) context.getString(R.string.action_speak_text) else context.getString(R.string.action_say_text, text)
}

@Composable
fun List<FlowAction>.chips(model: BudsModel): List<Pair<String, Boolean>> {
    val out = mutableListOf<Pair<String, Boolean>>()
    for (step in this) out += step.shortText(model) to (step is FlowAction.DelayAction)
    return out
}
