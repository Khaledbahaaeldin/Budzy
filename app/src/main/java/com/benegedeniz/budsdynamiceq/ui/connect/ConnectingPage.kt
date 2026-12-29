@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.connect

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.home.drawBud
import com.benegedeniz.budsdynamiceq.ui.kit.Btn
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.Statement
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.display
import com.benegedeniz.budsdynamiceq.ui.kit.drawShape
import com.benegedeniz.budsdynamiceq.ui.kit.loadingAt
import com.benegedeniz.budsdynamiceq.ui.kit.rememberClock
import com.benegedeniz.budsdynamiceq.ui.kit.rememberEarbudArt
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import com.benegedeniz.budsdynamiceq.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val GAP = 46f

/** The whole wait for the earbuds, from the first search to their batteries. */
@Composable
fun ConnectingPage(buds: BudsUiState, name: String, onOther: () -> Unit, onCancel: () -> Unit, onRetry: () -> Unit, onDone: () -> Unit, officialApp: String? = null, brand: BudsBrand = BudsBrand.SAMSUNG, onOfficialApp: () -> Unit = {}) {
    val isConnected = buds.isConnected
    // The search takes a moment to start, so silence only counts as a failure after a while.
    var gaveUp by remember { mutableStateOf(false) }
    LaunchedEffect(isConnected, buds.isConnecting) {
        gaveUp = false
        if (!isConnected && !buds.isConnecting) {
            delay(1500)
            gaveUp = true
        }
    }
    val haptics = LocalHapticFeedback.current
    var seenSearching by remember { mutableStateOf(!isConnected) }
    LaunchedEffect(isConnected) {
        if (isConnected) {
            if (seenSearching) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            delay(6000)
            onDone()
        } else seenSearching = true
    }

    val scheme = MaterialTheme.colorScheme
    // Text keeps its own height, up to a share of the screen, and the picture gets everything that is left.
    BoxWithConstraints(Modifier.fillMaxSize().background(scheme.background)) {
        val textMax = maxHeight * .5f
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ConnectingStage(buds.finish, isConnected, gaveUp, Modifier.weight(1f).fillMaxWidth())
            Column(
                Modifier.heightIn(max = textMax).verticalScroll(rememberScrollState()).widthIn(max = 560.dp).padding(horizontal = 22.dp).padding(bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Statement(
                    stringResource(if (isConnected) R.string.connected else if (!gaveUp) R.string.connecting else if (buds.isDropping) R.string.connect_dropped else R.string.connect_failed), name,
                    Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, size = 38,
                )
                if (isConnected) {
                    Row(Modifier.widthIn(max = 340.dp).fillMaxWidth().heightIn(min = 104.dp).padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        CountedBattery(stringResource(R.string.home_left), buds.batteryL, Modifier.weight(1f))
                        CountedBattery(stringResource(R.string.home_right), buds.batteryR, Modifier.weight(1f))
                        CountedBattery(stringResource(R.string.buds_case), buds.batteryCase, Modifier.weight(1f))
                    }
                } else {
                    Text(
                        when {
                            !gaveUp -> stringResource(if (buds.isDropping) R.string.connecting_again else R.string.connecting_hint)
                            buds.isDropping && officialApp != null -> stringResource(R.string.connect_dropped_app, officialApp)
                            buds.isDropping -> stringResource(if (brand == BudsBrand.SOUNDCORE) R.string.connect_dropped_soundcore else R.string.connect_dropped_text)
                            officialApp != null -> stringResource(R.string.connect_failed_text) + " " + stringResource(R.string.connect_failed_app, officialApp)
                            else -> stringResource(R.string.connect_failed_text)
                        },
                        style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp), color = scheme.onSurfaceVariant, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp, bottom = 12.dp).widthIn(max = 340.dp),
                    )
                    if (gaveUp && officialApp != null) Btn(stringResource(R.string.app_settings), onOfficialApp, kind = ButtonKind.TONAL)
                }
            }
            Row(Modifier.widthIn(max = 592.dp).fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    isConnected -> WideBtn(stringResource(R.string.done), onDone)
                    gaveUp -> {
                        Btn(stringResource(R.string.other_earbuds), onOther, Modifier.weight(1f), ButtonKind.NEUTRAL)
                        WideBtn(stringResource(R.string.try_again), onRetry)
                    }
                    else -> {
                        WideBtn(stringResource(R.string.other_earbuds), onOther, ButtonKind.NEUTRAL)
                        Btn(stringResource(R.string.cancel), onCancel, kind = ButtonKind.TEXT)
                    }
                }
            }
        }
    }
}

/** While searching, the shape keeps changing and the two earbuds circle apart; an answer pulls them together. */
@Composable
private fun ConnectingStage(finish: BudsFinish?, isConnected: Boolean, gaveUp: Boolean, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val still = LocalReduceMotion.current
    val clock by rememberClock(running = !isConnected && !gaveUp)
    val art by rememberEarbudArt(finish)
    val apart = remember { Animatable(0f) }
    val found = remember { Animatable(if (isConnected) 1f else 0f) }
    val color by animateColorAsState(
        if (isConnected) scheme.primary else if (gaveUp) scheme.surfaceContainerHighest else scheme.primaryContainer,
        MaterialTheme.motionScheme.defaultEffectsSpec(), label = "stage",
    )
    LaunchedEffect(isConnected) {
        if (isConnected) {
            found.animateTo(1f, spring(.5f, 260f))
        } else {
            launch { found.animateTo(0f, spring(.8f, 200f)) }
            if (!still) apart.animateTo(1f, spring(.8f, 200f))
        }
    }
    val radii = remember { FloatArray(RadialShape.POINTS) }
    val path = remember { Path() }
    Box(modifier.heightIn(min = 180.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            // 340 units fit the stage in both directions on any screen.
            val u = minOf(size.height / 340f, size.width / 380f, 1.25.dp.toPx())
            val f = found.value
            val turn = loadingAt(clock, radii)
            val settled = RadialShape.Cookie9.radii
            for (i in radii.indices) radii[i] += (settled[i] - radii[i]) * f
            drawShape(path, radii, color, (124f + 26f * f) * u, turn * (1f - f) + f * .7f)
            val buds = art ?: return@Canvas
            val a = clock * 1.9f
            val gap = GAP * apart.value * (1f - f)
            val sway = apart.value * (1f - f)
            val tilt = -24f * (1f - f) * (if (isConnected) 1f else 0f)
            val left = Offset(center.x + (-56f - gap * .5f + cos(a) * 7f * sway) * u, center.y + (-27f + sin(a) * 9f * sway) * u)
            val right = Offset(center.x + (58f + gap * .5f - cos(a) * 7f * sway) * u, center.y + (29f - sin(a) * 9f * sway) * u)
            val yaw = if (isConnected) (1f - f) * .5f else 0f
            val shown = if (gaveUp) .45f else 1f
            rotate(sin(a) * 5f * sway + tilt, left) { drawBud(buds.left, left, u * 1.12f, yaw, shown) }
            rotate(-sin(a) * 5f * sway - tilt, right) { drawBud(buds.right, right, u * 1.12f, -yaw, shown) }
        }
        if (finish == null) {
            Icon(Icons.AutoMirrored.Rounded.BluetoothSearching, null, Modifier.size(88.dp), tint = if (isConnected) scheme.onPrimary else scheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun CountedBattery(label: String, percent: Int, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val level = remember { Animatable(0f) }
    val still = LocalReduceMotion.current
    val spring = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(percent) { if (still) level.snapTo(percent.coerceAtLeast(0).toFloat()) else level.animateTo(percent.coerceAtLeast(0).toFloat(), spring) }
    val spoken = if (percent > 0) "$label $percent%" else label
    Column(modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Text(if (percent > 0) "${level.value.roundToInt().coerceIn(0, 100)}%" else "--", style = display(28), color = if (percent > 0) scheme.onBackground else scheme.onSurfaceVariant, maxLines = 1)
        LinearWavyProgressIndicator(
            { (level.value / 100f).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(vertical = 4.dp), trackColor = scheme.outlineVariant,
            amplitude = { if (percent > 0) 1f else 0f }, wavelength = 22.dp, waveSpeed = 0.dp,
        )
        Text(label, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
    }
}
