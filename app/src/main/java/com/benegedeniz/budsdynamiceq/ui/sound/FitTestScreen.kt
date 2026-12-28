@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.sound

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.data.model.FitTestResult
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import com.benegedeniz.budsdynamiceq.ui.buds.BudsViewModel
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.home.bothWorn
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.display
import com.benegedeniz.budsdynamiceq.ui.kit.drawShape
import com.benegedeniz.budsdynamiceq.ui.kit.loadingAt
import com.benegedeniz.budsdynamiceq.ui.kit.rememberClock
import com.benegedeniz.budsdynamiceq.ui.theme.LocalReduceMotion

@Composable
fun FitTestScreen(viewModel: BudsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler { onBack() }
    val buds by viewModel.uiState.collectAsState()
    val haptics = LocalHapticFeedback.current
    var isTesting by remember { mutableStateOf(false) }
    LaunchedEffect(buds.fitTestResultL, buds.fitTestResultR) {
        if (isTesting && (buds.fitTestResultL != FitTestResult.UNKNOWN || buds.fitTestResultR != FitTestResult.UNKNOWN)) {
            isTesting = false
            val good = buds.fitTestResultL == FitTestResult.GOOD && buds.fitTestResultR == FitTestResult.GOOD
            haptics.performHapticFeedback(if (good) HapticFeedbackType.Confirm else HapticFeedbackType.Reject)
        }
    }
    LaunchedEffect(buds.bothWorn) {
        if (!buds.bothWorn && isTesting) {
            viewModel.stopFitTest()
            isTesting = false
        }
    }
    DisposableEffect(Unit) {
        viewModel.setFitTestScreenOpen(true)
        onDispose {
            viewModel.setFitTestScreenOpen(false)
            viewModel.stopFitTest()
        }
    }
    FitTestContent(
        buds.placementL == PlacementState.WEARING, buds.placementR == PlacementState.WEARING, buds.fitTestResultL, buds.fitTestResultR, isTesting,
        onStart = {
            viewModel.startFitTest()
            isTesting = true
        },
        onStop = {
            viewModel.stopFitTest()
            isTesting = false
        },
        onBack = onBack, modifier = modifier,
    )
}

@Composable
fun FitTestContent(
    leftIn: Boolean, rightIn: Boolean, left: FitTestResult, right: FitTestResult, isTesting: Boolean,
    onStart: () -> Unit, onStop: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier,
) {
    val bothIn = leftIn && rightIn
    val hasResult = left != FitTestResult.UNKNOWN || right != FitTestResult.UNKNOWN
    Page(
        stringResource(R.string.earbud_fit_test), modifier, onBack = onBack,
        foot = {
            if (isTesting) WideBtn(stringResource(R.string.stop), onStop, ButtonKind.NEUTRAL)
            else WideBtn(stringResource(if (hasResult) R.string.hearing_again else R.string.hearing_start), onStart, enabled = bothIn)
        },
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 72.dp, bottom = 40.dp), Arrangement.spacedBy(12.dp)) {
            Ear(R.string.home_left, leftIn, left, bothIn, isTesting, 0f, Modifier.weight(1f))
            Ear(R.string.home_right, rightIn, right, bothIn, isTesting, 1.7f, Modifier.weight(1f))
        }
        Text(
            stringResource(
                when {
                    !leftIn && !rightIn -> R.string.fit_put_both
                    !leftIn -> R.string.fit_put_left
                    !rightIn -> R.string.fit_put_right
                    isTesting -> R.string.fit_testing_text
                    !hasResult -> R.string.fit_ready_text
                    left == FitTestResult.BAD && right == FitTestResult.BAD -> R.string.fit_both_text
                    left == FitTestResult.BAD -> R.string.fit_left_text
                    right == FitTestResult.BAD -> R.string.fit_right_text
                    left == FitTestResult.GOOD && right == FitTestResult.GOOD -> R.string.fit_good_text
                    else -> R.string.fit_failed_text
                }
            ),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 24.sp, letterSpacing = 0.sp), textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun Ear(side: Int, isIn: Boolean, result: FitTestResult, bothIn: Boolean, isTesting: Boolean, offset: Float, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val quiet = scheme.surfaceContainerHighest
    val shape: RadialShape
    val color: Color
    val text: Int
    when {
        !isIn -> { shape = RadialShape.Circle; color = quiet; text = R.string.fittest_not_in_ear }
        !bothIn -> { shape = RadialShape.Cookie9; color = scheme.primary; text = R.string.fit_in_ear }
        isTesting -> { shape = RadialShape.Circle; color = scheme.primary; text = R.string.hearing_listening }
        result == FitTestResult.GOOD -> { shape = RadialShape.Cookie9; color = scheme.primary; text = R.string.fittest_good_fit }
        result == FitTestResult.BAD -> { shape = RadialShape.Cookie4; color = scheme.error; text = R.string.fittest_poor_fit }
        result == FitTestResult.TEST_FAILED -> { shape = RadialShape.Circle; color = quiet; text = R.string.fittest_test_failed }
        else -> { shape = RadialShape.Circle; color = quiet; text = side }
    }
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FitShape(shape, color, isTesting && bothIn, offset, Modifier.fillMaxWidth().aspectRatio(1f))
        Text(stringResource(text), style = display(21), color = scheme.onBackground, textAlign = TextAlign.Center)
        if (text != side) Text(stringResource(side), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
    }
}

/** Keeps changing form while the earbud listens, then springs from wherever it was into the answer. */
@Composable
private fun FitShape(target: RadialShape, color: Color, isListening: Boolean, offset: Float, modifier: Modifier) {
    val still = LocalReduceMotion.current
    val clock by rememberClock(isListening)
    val now = remember { target.radii.copyOf() }
    val from = remember { target.radii.copyOf() }
    val turn = remember { floatArrayOf(0f, 0f) }
    val settle = remember { Animatable(1f) }
    val size = remember { Animatable(1f) }
    val shown by animateColorAsState(color, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "fit")
    LaunchedEffect(target, isListening) {
        now.copyInto(from)
        turn[1] = turn[0]
        settle.snapTo(0f)
        if (still) settle.snapTo(1f) else {
            if (!isListening) size.snapTo(.86f)
            settle.animateTo(1f, spring(.5f, 300f))
        }
    }
    LaunchedEffect(target, isListening) { if (!still) size.animateTo(1f, spring(.4f, 300f)) }
    val path = remember { Path() }
    val moving = remember { FloatArray(RadialShape.POINTS) }
    Canvas(modifier) {
        val s = settle.value
        val aim = if (isListening) loadingAt(clock + offset, moving) else 0f
        val goal = if (isListening) moving else target.radii
        for (i in now.indices) now[i] = from[i] + (goal[i] - from[i]) * s
        turn[0] = turn[1] + (aim - turn[1]) * s
        drawShape(path, now, shown, this.size.minDimension / 2 * .86f * size.value, turn[0])
    }
}
