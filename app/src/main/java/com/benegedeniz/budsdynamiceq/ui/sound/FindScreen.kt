@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.sound

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import com.benegedeniz.budsdynamiceq.ui.buds.BudsViewModel
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.home.blendAt
import com.benegedeniz.budsdynamiceq.ui.home.springClickable
import com.benegedeniz.budsdynamiceq.ui.kit.Card
import com.benegedeniz.budsdynamiceq.ui.kit.CardText
import com.benegedeniz.budsdynamiceq.ui.kit.NoticeCard
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.SMALL
import com.benegedeniz.budsdynamiceq.ui.kit.cardColor
import com.benegedeniz.budsdynamiceq.ui.kit.drawShape
import com.benegedeniz.budsdynamiceq.ui.kit.rememberClock
import com.benegedeniz.budsdynamiceq.ui.theme.LocalReduceMotion
import kotlinx.coroutines.launch

@Composable
fun FindScreen(viewModel: BudsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler { onBack() }
    val buds by viewModel.uiState.collectAsState()
    val leftIn = buds.placementL == PlacementState.WEARING
    val rightIn = buds.placementR == PlacementState.WEARING
    // The earbuds forget muting when a search starts, so a choice made before is kept here.
    var leftMuted by remember { mutableStateOf(false) }
    var rightMuted by remember { mutableStateOf(false) }
    LaunchedEffect(leftIn || rightIn) { if ((leftIn || rightIn) && buds.isSearching) viewModel.stopFindMyEarbuds() }
    DisposableEffect(Unit) { onDispose { viewModel.stopFindMyEarbuds() } }
    fun mute(left: Boolean, right: Boolean) {
        leftMuted = left
        rightMuted = right
        if (buds.isSearching) viewModel.muteEarbud(left, right)
    }
    FindContent(
        buds.isSearching, leftIn, rightIn, leftMuted, rightMuted,
        onToggle = {
            if (buds.isSearching) viewModel.stopFindMyEarbuds() else {
                viewModel.startFindMyEarbuds()
                if (leftMuted || rightMuted) viewModel.muteEarbud(leftMuted, rightMuted)
            }
        },
        onMuteLeft = { mute(it, rightMuted) }, onMuteRight = { mute(leftMuted, it) }, onBack = onBack, modifier = modifier,
    )
}

@Composable
fun FindContent(
    isBeeping: Boolean, leftIn: Boolean, rightIn: Boolean, leftMuted: Boolean, rightMuted: Boolean,
    onToggle: () -> Unit, onMuteLeft: (Boolean) -> Unit, onMuteRight: (Boolean) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier,
) {
    val isWorn = leftIn || rightIn
    Page(stringResource(R.string.find_my_earbuds), modifier, onBack = onBack) {
        Beacon(isBeeping, enabled = !isWorn || isBeeping, onToggle)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Side(R.string.home_left, leftIn, leftMuted, isBeeping, true, Modifier.weight(1f), onMuteLeft)
            Side(R.string.home_right, rightIn, rightMuted, isBeeping, false, Modifier.weight(1f), onMuteRight)
        }
        if (isWorn) {
            NoticeCard(
                stringResource(if (leftIn && rightIn) R.string.find_take_both else if (leftIn) R.string.find_take_left else R.string.find_take_right),
                stringResource(R.string.find_take_text), isError = true, modifier = Modifier.padding(top = 12.dp),
            )
        } else {
            Card(Modifier.padding(top = 12.dp)) { CardText(stringResource(R.string.find_ready)) }
        }
    }
}

private const val BEEP_EVERY = .8f
private const val RING_LIVES = 1.7f

/** Every beep kicks the shape and sends a ring out across the page. */
@Composable
private fun Beacon(isBeeping: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val still = LocalReduceMotion.current
    val clock by rememberClock(isBeeping)
    val kick = remember { Animatable(1f) }
    val rings = remember { mutableListOf<Float>() }
    val form = remember { Animatable(if (isBeeping) 1f else 0f) }
    val color by animateColorAsState(if (enabled) scheme.primary else scheme.surfaceContainerHighest, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "beacon")
    val ink by animateColorAsState(if (enabled) scheme.onPrimary else scheme.onSurfaceVariant, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "ink")
    LaunchedEffect(isBeeping) {
        launch { form.animateTo(if (isBeeping) 1f else 0f, spring(.5f, 260f)) }
        if (!isBeeping) {
            rings.clear()
            return@LaunchedEffect
        }
        if (still) return@LaunchedEffect
        var next = clock
        while (true) {
            withFrameNanos { }
            if (clock >= next) {
                next = clock + BEEP_EVERY
                rings += clock
                launch { kick.animateTo(1f, spring(.45f, 500f), initialVelocity = 2.4f) }
            }
            rings.removeAll { clock - it > RING_LIVES }
        }
    }
    val path = remember { Path() }
    val radii = remember { FloatArray(RadialShape.POINTS) }
    Box(Modifier.fillMaxWidth().height(380.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val u = 1.dp.toPx()
            if (isBeeping && still) {
                RadialShape.trace(path, RadialShape.Cookie9.radii, center.x, center.y, 170f * u)
                drawPath(path, scheme.primary, .3f, Stroke(4f * u))
            }
            if (isBeeping) for (born in rings.toList()) {
                val life = ((clock - born) / RING_LIVES).coerceIn(0f, 1f)
                val out = 1f - (1f - life) * (1f - life) * (1f - life)
                blendAt(RING, out, radii)
                RadialShape.trace(path, radii, center.x, center.y, (104f + out * 108f) * u, out * .5f)
                drawPath(path, scheme.primary, .6f * (1f - life), Stroke((9f * (1f - out) + 1f) * u))
            }
            blendAt(CORE, form.value, radii)
            drawShape(path, radii, color, 112f * u * kick.value, clock * .15f)
        }
        Column(
            Modifier.size(200.dp).springClickable(100.dp, 100.dp, .94f, enabled, onClick = onToggle),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(if (isBeeping) Icons.Rounded.Stop else Icons.Rounded.NotificationsActive, null, Modifier.size(60.dp), tint = ink)
            Text(stringResource(if (isBeeping) R.string.stop else R.string.start), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ink)
        }
    }
}

private val CORE = listOf(RadialShape.Cookie9, RadialShape.Burst)
private val RING = listOf(RadialShape.Burst, RadialShape.Cookie9)

/** Left and right sit together as one control, round on the outside. */
@Composable
private fun Side(name: Int, isIn: Boolean, isMuted: Boolean, isBeeping: Boolean, isLeft: Boolean, modifier: Modifier, onMute: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.Dp>()
    val inner by animateDpAsState(if (isMuted) 40.dp else 14.dp, spec, label = "side")
    val fill by animateColorAsState(if (isMuted) scheme.surfaceContainerHighest else cardColor, MaterialTheme.motionScheme.fastEffectsSpec(), label = "side")
    val i = inner.coerceAtLeast(8.dp)
    val shape = if (isLeft) RoundedCornerShape(40.dp, i, i, 40.dp) else RoundedCornerShape(i, 40.dp, 40.dp, i)
    Row(
        modifier.clip(shape).background(fill)
            .toggleable(isMuted, role = Role.Switch) {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                onMute(it)
            }
            .heightIn(min = 84.dp).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, null, tint = if (isMuted) scheme.onSurfaceVariant else scheme.primary)
        Column {
            Text(stringResource(name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onSurface)
            Text(
                stringResource(if (isIn) R.string.fit_in_ear else if (isMuted) R.string.find_muted else if (isBeeping) R.string.find_beeping else R.string.find_will_beep),
                style = SMALL, color = scheme.onSurfaceVariant,
            )
        }
    }
}
