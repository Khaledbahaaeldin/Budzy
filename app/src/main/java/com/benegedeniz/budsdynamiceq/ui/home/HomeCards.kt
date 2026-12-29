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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Balance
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.data.model.CustomEqualizer
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.EqRule
import com.benegedeniz.budsdynamiceq.media.SongMetadata
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import com.benegedeniz.budsdynamiceq.ui.theme.robotoFlexDisplay

private val CARD_CORNER = 28.dp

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
    val model = ui.buds.effectiveModel
    val scheme = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Pairs with nothing to put beside the equalizer give it the whole row.
        if (model.hasEqualizer) Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EqualizerTile(ui, actions.onEqualizer, Modifier.weight(1.15f).fillMaxHeight())
            if (model.supportsFind || model.supportsFitTest) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (model.supportsFind) ActionTile(R.string.find_my_earbuds, Icons.Rounded.NotificationsActive, scheme.secondaryContainer, scheme.onSecondaryContainer, actions.onFindEarbuds, Modifier.weight(1f))
                if (model.supportsFitTest) {
                    ActionTile(R.string.earbud_fit_test, Icons.Rounded.Hearing, scheme.surface, scheme.onSurface, actions.onFitTest, Modifier.weight(1f))
                }
            }
        }
        if (model.reportsWearing || model.supportsBalance) Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (model.reportsWearing) ActionTile(R.string.wear_state_actions, Icons.Rounded.AccessibilityNew, scheme.surface, scheme.onSurface, actions.onWearActions, Modifier.weight(1f).fillMaxHeight())
            if (model.supportsBalance) ActionTile(R.string.left_right_sound_balance, Icons.Rounded.Balance, scheme.surface, scheme.onSurface, actions.onBalance, Modifier.weight(1.15f).fillMaxHeight())
        }
    }
}

@Composable
private fun ActionTile(
    @StringRes label: Int,
    icon: ImageVector,
    container: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .springClickable(CARD_CORNER, onClick = onClick)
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
    Column(
        modifier
            .springClickable(CARD_CORNER, onClick = onClick)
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
        val bands = CustomEqualizer.previewBands(preset, ui.customBands, buds.effectiveModel)
        key(bands.size) { EqCurve(bands, scheme.onTertiaryContainer, Modifier.fillMaxWidth().height(88.dp)) }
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
