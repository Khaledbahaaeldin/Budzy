@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.sound

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.HearingDisabled
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.audio.HearingTestManager
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.ui.buds.BudsViewModel
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.home.bothWorn
import com.benegedeniz.budsdynamiceq.ui.home.blendAt
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.IconBlob
import com.benegedeniz.budsdynamiceq.ui.kit.Lead
import com.benegedeniz.budsdynamiceq.ui.kit.NoticeCard
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.Statement
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.display
import com.benegedeniz.budsdynamiceq.ui.kit.drawShape
import com.benegedeniz.budsdynamiceq.ui.kit.rememberClock
import kotlinx.coroutines.launch
import kotlin.math.sin

enum class HearingStep { INTRO, LEFT, RIGHT, RESULT, STOPPED }

/** Let go this early and nothing was really heard, so the ear is tried again. */
private const val TOO_SOON = .88f

/** A side that needed a louder tone gets more of the balance. */
internal fun balanceFor(left: Float, right: Float) = (CENTER - (left - right) * 16).toInt().coerceIn(0, 32)

@Composable
fun HearingTestScreen(viewModel: BudsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val buds by viewModel.uiState.collectAsState()
    val tone = remember { HearingTestManager(context) }
    var step by remember { mutableStateOf(HearingStep.INTRO) }
    var isPreparing by remember { mutableStateOf(false) }
    var gain by remember { mutableFloatStateOf(1f) }
    var left by remember { mutableFloatStateOf(0f) }
    var right by remember { mutableFloatStateOf(0f) }
    val balanceBefore = remember { buds.stereoBalance }
    val modeBefore = remember { buds.activeNoiseControl }
    var isApplied by remember { mutableStateOf(false) }

    LaunchedEffect(buds.bothWorn) {
        if (!buds.bothWorn && step != HearingStep.RESULT) {
            tone.restoreVolumeImmediately()
            step = HearingStep.STOPPED
        }
    }
    DisposableEffect(Unit) {
        viewModel.setStereoBalance(CENTER)
        viewModel.applyImmediateNoiseControl(NoiseControlMode.NOISE_CANCELLATION)
        onDispose {
            tone.restoreVolumeImmediately()
            if (!isApplied) viewModel.setStereoBalance(balanceBefore)
            modeBefore?.let(viewModel::applyImmediateNoiseControl)
        }
    }

    HearingTestContent(
        step, balanceFor(left, right), gain, isPreparing, canStart = buds.bothWorn,
        onStart = {
            if (!isPreparing) {
                isPreparing = true
                scope.launch {
                    tone.prepareAndMaximizeVolume()
                    isPreparing = false
                    if (buds.bothWorn) step = HearingStep.LEFT else tone.restoreVolumeImmediately()
                }
            }
        },
        onHold = {
            gain = 1f
            tone.startTone(step == HearingStep.LEFT) { gain = it }
        },
        onRelease = {
            tone.stop()
            val heard = tone.currentGain
            gain = 1f
            when {
                step != HearingStep.LEFT && step != HearingStep.RIGHT -> true // An earbud came out while holding.
                heard > TOO_SOON -> false
                step == HearingStep.LEFT -> {
                    left = heard
                    step = HearingStep.RIGHT
                    true
                }
                else -> {
                    right = heard
                    step = HearingStep.RESULT
                    scope.launch { tone.restoreVolume() }
                    true
                }
            }
        },
        onUse = {
            isApplied = true
            viewModel.setStereoBalance(balanceFor(left, right))
            onBack()
        },
        onBack = onBack, modifier = modifier,
    )
}

@Composable
fun HearingTestContent(
    step: HearingStep, result: Int, gain: Float, isPreparing: Boolean, canStart: Boolean,
    onStart: () -> Unit, onHold: () -> Unit, onRelease: () -> Boolean, onUse: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        step, modifier.background(MaterialTheme.colorScheme.background),
        transitionSpec = {
            (slideInHorizontally(motion.defaultSpatialSpec()) { it / 5 } + fadeIn(motion.defaultEffectsSpec())) togetherWith
                (slideOutHorizontally(motion.fastSpatialSpec()) { -it / 8 } + fadeOut(motion.fastEffectsSpec()))
        },
        label = "step",
    ) { shown ->
        val start = stringResource(if (shown == HearingStep.INTRO) R.string.hearing_start else R.string.hearing_start_again)
        Page(
            stringResource(R.string.sound_balance_test), onClose = onBack,
            foot = when (shown) {
                HearingStep.INTRO, HearingStep.STOPPED -> ({ WideBtn(start, onStart, enabled = canStart && !isPreparing) })
                HearingStep.RESULT -> ({
                    WideBtn(stringResource(R.string.hearing_again), onStart, ButtonKind.NEUTRAL, enabled = canStart && !isPreparing)
                    WideBtn(stringResource(R.string.hearing_use), onUse)
                })
                else -> null
            },
        ) {
            when (shown) {
                HearingStep.INTRO -> Intro()
                HearingStep.LEFT -> Ear(R.string.hearing_left, R.string.hearing_left_text, gain, step == shown, onHold, onRelease)
                HearingStep.RIGHT -> Ear(R.string.hearing_right, R.string.hearing_right_text, gain, step == shown, onHold, onRelease)
                HearingStep.RESULT -> {
                    Lobes(result, Modifier.fillMaxWidth().padding(top = 20.dp))
                    Statement(balanceName(result), stringResource(if (result == CENTER) R.string.hearing_result_even else R.string.hearing_result_text), Modifier.padding(top = 8.dp), 38)
                }
                HearingStep.STOPPED -> {
                    val scheme = MaterialTheme.colorScheme
                    IconBlob(RadialShape.Cookie4, 190.dp, scheme.errorContainer, Icons.Rounded.HearingDisabled, scheme.onErrorContainer, Modifier.align(Alignment.CenterHorizontally).padding(top = 60.dp), 76.dp)
                    Statement(stringResource(R.string.hearing_stopped), stringResource(R.string.hearing_stopped_text), Modifier.padding(top = 16.dp), 38)
                }
            }
        }
    }
}

@Composable
private fun Intro() {
    Text(stringResource(R.string.hearing_title), style = display(36), color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp))
    Lead(stringResource(R.string.hearing_lead))
    val quiet = stringResource(R.string.hearing_quiet)
    val quietText = stringResource(R.string.hearing_quiet_text)
    val pause = stringResource(R.string.hearing_pause)
    val pauseText = stringResource(R.string.hearing_pause_text)
    Rows {
        info(quiet, quietText, Icons.AutoMirrored.Rounded.VolumeOff)
        info(pause, pauseText, Icons.Rounded.Pause)
    }
    Spacer(Modifier.height(8.dp))
    NoticeCard(stringResource(R.string.hearing_tone), stringResource(R.string.hearing_tone_text), isError = true)
}

/** The shape around the button shrinks with the tone, down to the button itself. */
@Composable
private fun Ear(title: Int, text: Int, gain: Float, isCurrent: Boolean, onHold: () -> Unit, onRelease: () -> Boolean) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    var isHeld by remember { mutableStateOf(false) }
    var isTooSoon by remember { mutableStateOf(false) }
    val hold by rememberUpdatedState(onHold)
    val release by rememberUpdatedState(onRelease)
    val current by rememberUpdatedState(isCurrent)
    val clock by rememberClock(isHeld)
    val level by animateFloatAsState(if (isHeld) gain else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "tone")
    val press by animateFloatAsState(if (isHeld) .94f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "press")
    val radii = remember { FloatArray(RadialShape.POINTS) }
    val path = remember { Path() }
    Statement(stringResource(title), stringResource(text), Modifier.padding(top = 14.dp), 38)
    Box(Modifier.fillMaxWidth().height(400.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            blendAt(TONE, level, radii)
            val shiver = if (isHeld) 1f + .015f * sin(clock * 22f) * level else 1f
            drawShape(path, radii, scheme.primaryContainer, (92f + 68f * level) * shiver * 1.dp.toPx(), clock * .15f)
        }
        Box(
            Modifier.size(176.dp).graphicsLayer { scaleX = press; scaleY = press }.clip(CircleShape).background(scheme.primary)
                .semantics(mergeDescendants = true) { role = Role.Button }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (!current) return@awaitEachGesture
                        down.consume()
                        isTooSoon = false
                        isHeld = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        hold()
                        try {
                            // Sliding off the button is not letting go, so every way of lifting ends here.
                            do {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        } finally {
                            isHeld = false
                            val counted = release()
                            isTooSoon = !counted
                            haptics.performHapticFeedback(if (counted) HapticFeedbackType.Confirm else HapticFeedbackType.Reject)
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(if (isHeld) R.string.hearing_listening else if (isTooSoon) R.string.hearing_hold_longer else R.string.hearing_hold),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onPrimary, textAlign = TextAlign.Center, modifier = Modifier.padding(16.dp),
            )
        }
    }
    Text(stringResource(R.string.hearing_let_go), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

private val TONE = listOf(RadialShape.Cookie9, RadialShape.Bloom)
