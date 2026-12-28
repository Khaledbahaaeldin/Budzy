@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.home

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.data.model.CustomEqualizer
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.EqRule
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import com.benegedeniz.budsdynamiceq.media.SongMetadata
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import com.benegedeniz.budsdynamiceq.ui.theme.robotoFlexDisplay

private val CARD_CORNER = 28.dp

// ---- Batteries ----

@Composable
internal fun Batteries(buds: BudsUiState, modifier: Modifier = Modifier) {
    Row(modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Battery(stringResource(R.string.home_left), buds.batteryL, buds.placementL, buds.chargingL, buds.temperatureL, Modifier.weight(1f))
        Battery(stringResource(R.string.home_right), buds.batteryR, buds.placementR, buds.chargingR, buds.temperatureR, Modifier.weight(1f))
        Battery(stringResource(R.string.buds_case), buds.batteryCase, null, buds.chargingCase, null, Modifier.weight(1f))
    }
}

@Composable
private fun Battery(
    label: String,
    percent: Int,
    placement: PlacementState?,
    charging: Boolean,
    temperature: Double?,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val isKnown = percent > 0
    val isCharging = isChargingShown(charging, percent, placement)
    val level by animateFloatAsState(if (isKnown) percent / 100f else 0f, MaterialTheme.motionScheme.slowSpatialSpec(), label = "battery")
    val isLow = isKnown && percent <= 15 && !isCharging
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (isKnown) "$percent%" else "--",
                style = TextStyle(fontFamily = robotoFlexDisplay(92f), fontSize = 26.sp, lineHeight = 32.sp),
                color = if (isKnown) scheme.onBackground else scheme.onSurfaceVariant,
            )
            if (isCharging) {
                Icon(Icons.Rounded.Bolt, stringResource(R.string.charging), Modifier.padding(start = 2.dp).size(20.dp), tint = scheme.primary)
            }
        }
        LinearWavyProgressIndicator(
            progress = { level.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            color = if (isLow) scheme.error else scheme.primary,
            trackColor = scheme.outlineVariant,
            amplitude = { if (isKnown) 1f else 0f },
            wavelength = 22.dp,
            // Only a charging battery moves.
            waveSpeed = if (isCharging) 18.dp else 0.dp,
        )
        Text(label, style = MaterialTheme.typography.labelLarge, color = scheme.onBackground)
        val detail = listOfNotNull(
            placement?.takeIf { it != PlacementState.UNKNOWN }?.let { stringResource(it.displayNameRes) },
            temperature?.takeIf { isKnown }?.let { "%.1f°C".format(it) },
        ).joinToString("\n")
        if (detail.isNotEmpty()) {
            Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

// ---- Now playing ----

@Composable
internal fun NowPlaying(
    song: SongMetadata,
    isPlaying: Boolean,
    rule: EqRule?,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    // The cover shape turns one petal per song.
    var songs by remember { mutableIntStateOf(0) }
    val previous = remember { arrayOf<String?>(null) }
    LaunchedEffect(song.displayString) {
        if (previous[0] != null) songs++
        previous[0] = song.displayString
    }
    val turn by animateFloatAsState(songs * 40f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "cover")

    Column(modifier.clip(RoundedCornerShape(CARD_CORNER)).background(scheme.surface).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(56.dp)
                        .graphicsLayer { rotationZ = turn }
                        .clip(remember { RadialClip(RadialShape.Cookie9) })
                        .background(scheme.tertiaryContainer)
                )
                Icon(Icons.Rounded.GraphicEq, null, tint = scheme.onTertiaryContainer)
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(
                    song.title?.takeIf { it.isNotBlank() } ?: song.displayString,
                    style = MaterialTheme.typography.titleMedium, color = scheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                song.artist?.takeIf { it.isNotBlank() && !song.title.isNullOrBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            FilledIconButton(onPlayPause, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp)) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    stringResource(if (isPlaying) R.string.action_pause else R.string.action_play),
                )
            }
            IconButton(onNext, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipNext, stringResource(R.string.action_next_track), tint = scheme.onSurface)
            }
        }
        SpringVisibility(rule != null) {
            Row(Modifier.padding(start = 6.dp, top = 10.dp, end = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, Modifier.size(18.dp), tint = scheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.home_rule_active, rule?.keyword.orEmpty()),
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ---- Tiles ----

@Composable
internal fun HomeTiles(ui: HomeUi, actions: HomeActions, modifier: Modifier = Modifier) {
    val buds = ui.buds
    val scheme = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EqualizerTile(ui, actions.onEqualizer, Modifier.weight(1.15f).fillMaxHeight())
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionTile(R.string.find_my_earbuds, Icons.Rounded.NotificationsActive, scheme.secondaryContainer, scheme.onSecondaryContainer, buds.isConnected, actions.onFindEarbuds, Modifier.weight(1f))
                if (buds.effectiveModel.supportsFitTest) {
                    ActionTile(R.string.earbud_fit_test, Icons.Rounded.Hearing, scheme.surface, scheme.onSurface, buds.bothWorn, actions.onFitTest, Modifier.weight(1f))
                }
            }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionTile(R.string.wear_state_actions, Icons.Rounded.AccessibilityNew, scheme.surface, scheme.onSurface, buds.isConnected, actions.onWearActions, Modifier.weight(1f).fillMaxHeight())
            if (buds.effectiveModel.supportsBalance) ActionTile(R.string.left_right_sound_balance, Icons.Rounded.Balance, scheme.surface, scheme.onSurface, buds.isConnected, actions.onBalance, Modifier.weight(1.15f).fillMaxHeight())
        }
    }
}

@Composable
private fun ActionTile(
    @StringRes label: Int,
    icon: ImageVector,
    container: Color,
    content: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .graphicsLayer { alpha = if (enabled) 1f else .5f }
            .springClickable(CARD_CORNER, enabled = enabled, onClick = onClick)
            .background(container)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(icon, null, tint = content, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(12.dp))
        Text(stringResource(label), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = content)
    }
}

@Composable
private fun EqualizerTile(ui: HomeUi, onClick: () -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val buds = ui.buds
    val preset = buds.shownPreset?.takeIf { it != EqPreset.IGNORE } ?: EqPreset.DEFAULT
    val enabled = buds.isConnected && !buds.isEqualizerLockedByRule
    Column(
        modifier
            .graphicsLayer { alpha = if (enabled || (buds.isConnected && buds.isEqualizerLockedByRule)) 1f else .5f }
            .springClickable(CARD_CORNER, enabled = enabled, onClick = onClick)
            .background(scheme.tertiaryContainer)
            .testTag("equalizer_tile"),
    ) {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp)) {
            Text(stringResource(R.string.equalizer), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = scheme.onTertiaryContainer)
            Text(
                stringResource(preset.displayNameRes), maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = robotoFlexDisplay(112f), fontSize = 23.sp, lineHeight = 28.sp),
                color = scheme.onTertiaryContainer,
            )
            if (buds.isEqualizerLockedByRule) {
                Text(stringResource(R.string.home_eq_by_rule), style = MaterialTheme.typography.bodySmall, color = scheme.onTertiaryContainer)
            }
        }
        Spacer(Modifier.weight(1f))
        EqCurve(CustomEqualizer.previewBands(preset, ui.customBands), scheme.onTertiaryContainer, Modifier.fillMaxWidth().height(88.dp))
    }
}

/** The preset's gain curve; a new preset springs over from the one before it. */
@Composable
private fun EqCurve(bands: List<Int>, color: Color, modifier: Modifier) {
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val from = remember { FloatArray(bands.size) { bands[it].toFloat() } }
    val to = remember { FloatArray(bands.size) { bands[it].toFloat() } }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(bands) {
        val p = progress.value
        for (i in from.indices) {
            from[i] += (to[i] - from[i]) * p
            to[i] = bands[i].toFloat()
        }
        progress.snapTo(0f)
        progress.animateTo(1f, spec)
    }
    val line = remember { Path() }
    val fill = remember { Path() }
    Canvas(modifier) {
        val p = progress.value
        val last = from.lastIndex
        val stroke = 5.dp.toPx()
        fun x(i: Int) = size.width * i / last
        fun y(i: Int): Float {
            val k = i.coerceIn(0, last)
            val gain = from[k] + (to[k] - from[k]) * p
            return size.height * .55f - gain / CustomEqualizer.GAIN_MAX * size.height * .5f
        }
        line.rewind()
        line.moveTo(0f, y(0))
        for (i in 0 until last) {
            val step = size.width / last
            line.cubicTo(
                x(i) + step / 3, y(i) + (y(i + 1) - y(i - 1)) / 6,
                x(i + 1) - step / 3, y(i + 1) - (y(i + 2) - y(i)) / 6,
                x(i + 1), y(i + 1),
            )
        }
        fill.rewind()
        fill.addPath(line)
        fill.lineTo(size.width, size.height)
        fill.lineTo(0f, size.height)
        fill.close()
        drawPath(fill, color, alpha = .16f)
        drawPath(line, color, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

// ---- Settings ----

private class SwitchRow(
    @param:StringRes val title: Int,
    @param:StringRes val detail: Int?,
    val checked: Boolean,
    val enabled: Boolean,
    val onChange: (Boolean) -> Unit,
)

@Composable
internal fun AutomaticSettings(ui: HomeUi, actions: HomeActions, modifier: Modifier = Modifier) {
    val buds = ui.buds
    val model = buds.effectiveModel
    SwitchList(
        buildList {
            if (model.supportsConversationDetection) add(
                SwitchRow(
                    R.string.conversation_detection,
                    if (buds.isConnected && !buds.bothWorn) R.string.requires_both_earbuds_to_be_worn else R.string.automatically_switches_to_ambient_mode_w,
                    buds.conversationDetectionEnabled, buds.bothWorn, actions.onConversationDetection,
                )
            )
            if (model.supportsTransparencyNC) add(
                SwitchRow(R.string.auto_pause_media, R.string.pauses_media_when_ambient_mode_is_trigge, ui.pauseOnTransparent, buds.isConnected, actions.onPauseOnTransparent)
            )
            if (model.supportsAnc) add(SwitchRow(R.string.auto_play_on_anc, R.string.plays_media_when_anc_is_triggered, ui.playOnAnc, buds.isConnected, actions.onPlayOnAnc))
        },
        modifier,
    )
}

@Composable
internal fun MoreSettings(buds: BudsUiState, actions: HomeActions, modifier: Modifier = Modifier) {
    val model = buds.effectiveModel
    val on = buds.isConnected
    val rows = buildList {
        if (model.supportsOneEarbudNoiseControl) add(SwitchRow(R.string.noise_control_with_one_earbud, null, buds.oneEarbudNoiseControlEnabled, on, actions.onOneEarbud))
        if (model.supportsAmbientDuringCalls) add(
            SwitchRow(R.string.use_ambient_sound_during_calls, null, buds.useAmbientSoundDuringCalls, on, actions.onAmbientDuringCalls)
        )
        if (model.supportsInEarForCalls) add(SwitchRow(R.string.in_ear_detection_for_calls, R.string.play_calls_through_earbuds_when_in_ear_s, buds.inEarDetectionForCalls, on, actions.onInEarForCalls))
        if (model.supportsDoubleTapEdge) add(
            SwitchRow(R.string.double_tap_earbud_edge, R.string.double_tap_earbud_edge_desc, buds.doubleTapEdgeEnabled, on, actions.onDoubleTapEdge)
        )
    }
    // The scale of the mode in use sits under the mode buttons; the other one stays reachable here.
    val showAmbient = model.supportsTransparentVolume && !(on && buds.currentMode == NoiseControlMode.TRANSPARENT)
    val showAnc = model.supportsAncLevel && !(on && buds.currentMode == NoiseControlMode.NOISE_CANCELLATION)
    if (rows.isEmpty() && !showAmbient && !showAnc) return
    Column(modifier) {
        Text(
            stringResource(R.string.more_settings), style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, bottom = 10.dp).semantics { heading() },
        )
        if (rows.isNotEmpty()) SwitchList(rows)
        if (showAmbient) {
            AmbientVolume(buds, actions.onAmbientVolume, Modifier.padding(top = 18.dp))
        }
        if (showAnc) {
            AncStrength(buds, actions.onAncLevel, Modifier.padding(top = 18.dp))
        }
    }
}

/** Segmented list: outer corners are large, inner ones small, with hairline gaps instead of dividers. */
@Composable
private fun SwitchList(rows: List<SwitchRow>, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        rows.forEachIndexed { i, row ->
            val top = if (i == 0) CARD_CORNER else 8.dp
            val bottom = if (i == rows.lastIndex) CARD_CORNER else 8.dp
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(top, top, bottom, bottom))
                    .background(scheme.surface)
                    .toggleable(row.checked, enabled = row.enabled, role = Role.Switch) {
                        haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                        row.onChange(it)
                    }
                    .graphicsLayer { alpha = if (row.enabled) 1f else .5f }
                    .heightIn(min = 72.dp)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(stringResource(row.title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                    row.detail?.let {
                        Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    }
                }
                Switch(
                    row.checked, onCheckedChange = null, enabled = row.enabled,
                    thumbContent = if (row.checked) {
                        { Icon(Icons.Rounded.Check, null, Modifier.size(SwitchDefaults.IconSize)) }
                    } else null,
                )
            }
        }
    }
}

// ---- Level scales ----

@Composable
internal fun AmbientVolume(buds: BudsUiState, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val max = buds.effectiveModel.maxAmbientVolume.coerceAtLeast(1)
    val steps = if (max <= 2) {
        listOf(R.string.ambient_level_low, R.string.ambient_level_medium, R.string.ambient_level_high).map { stringResource(it) }.take(max + 1)
    } else {
        List(max + 1) { "${it + 1}" }
    }
    LevelSteps(stringResource(R.string.transparent_mode_volume), steps, buds.ambientSoundVolume, buds.isConnected, onChange, modifier.testTag("ambient_volume"))
}

@Composable
internal fun AncStrength(buds: BudsUiState, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val max = buds.effectiveModel.maxAncLevel.coerceAtLeast(1)
    val steps = if (max == 1) {
        listOf(stringResource(R.string.anc_level_low), stringResource(R.string.anc_level_high))
    } else {
        List(max + 1) { "${it + 1}" }
    }
    LevelSteps(stringResource(R.string.anc_level), steps, buds.ancLevel, buds.isConnected, onChange, modifier.testTag("anc_strength"))
}
