@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.sound

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.HearingDisabled
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.audio.HearingFinding
import com.benegedeniz.budsdynamiceq.audio.HearingRun
import com.benegedeniz.budsdynamiceq.audio.HearingTest
import com.benegedeniz.budsdynamiceq.audio.HearingTonePlayer
import com.benegedeniz.budsdynamiceq.audio.HearingTones
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.EarCurves
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.SoundcoreStatus
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.hearIdProfile
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.ui.buds.BudsViewModel
import com.benegedeniz.budsdynamiceq.ui.home.BUD_SIZE
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.home.blendAt
import com.benegedeniz.budsdynamiceq.ui.home.bothWorn
import com.benegedeniz.budsdynamiceq.ui.home.drawBud
import com.benegedeniz.budsdynamiceq.ui.kit.BarButton
import com.benegedeniz.budsdynamiceq.ui.kit.Blob
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.Choice
import com.benegedeniz.budsdynamiceq.ui.kit.EarbudStage
import com.benegedeniz.budsdynamiceq.ui.kit.IconBlob
import com.benegedeniz.budsdynamiceq.ui.kit.Lead
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.SMALL
import com.benegedeniz.budsdynamiceq.ui.kit.Segments
import com.benegedeniz.budsdynamiceq.ui.kit.Statement
import com.benegedeniz.budsdynamiceq.ui.kit.TURN
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.display
import com.benegedeniz.budsdynamiceq.ui.kit.drawShape
import com.benegedeniz.budsdynamiceq.ui.kit.rememberClock
import com.benegedeniz.budsdynamiceq.ui.kit.rememberEarbudArt
import com.benegedeniz.budsdynamiceq.ui.theme.LocalReduceMotion
import java.text.NumberFormat
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class HearStep { INTRO, WAITING, TONES, SWAP, RESULT, LISTEN, STOPPED, FAILED }

/** More petals for higher tones. */
private val BLOOMS = listOf(4 to .13f, 5 to .1f, 6 to .1f, 8 to .085f, 10 to .07f, 12 to .055f).map { (count, depth) -> RadialShape.petals(count, depth) }

/** Longer than the earbuds need for three silent tries and an answer. */
private const val PATIENCE_MS = 15_000L

/** A second tap right after the first is the same finger, not an answer. */
private const val CALM_MS = 300L

@Composable
fun HearTestScreen(viewModel: BudsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val buds by viewModel.uiState.collectAsState()
    val status by viewModel.soundcoreStatus.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val context = LocalContext.current
    val tones = remember { HearingTonePlayer(context.applicationContext) }
    var modeBefore by remember { mutableStateOf<NoiseControlMode?>(null) }
    DisposableEffect(Unit) { onDispose { modeBefore?.let(viewModel::applyImmediateNoiseControl) } }
    HearTestFlow(
        status, buds.bothWorn, buds.finish, isPlaying, tones,
        onStart = {
            if (modeBefore == null) modeBefore = buds.activeNoiseControl
            viewModel.applyImmediateNoiseControl(NoiseControlMode.NOISE_CANCELLATION)
            viewModel.startHearingTest()
        },
        onTry = viewModel::tryHearing, onFinish = viewModel::finishHearingTest, onPlayPause = viewModel::togglePlayback, onBack = onBack, modifier = modifier,
    )
}

/** [onTry] gets the curves to use, or null for what the owner had before. [onFinish] is told whether to keep them, and may be called again. */
@Composable
fun HearTestFlow(
    status: SoundcoreStatus?, isWorn: Boolean, finish: BudsFinish?, isPlaying: Boolean, tones: HearingTones,
    onStart: () -> Unit, onTry: (EarCurves?) -> Unit, onFinish: (keep: Boolean) -> Unit, onPlayPause: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier,
) {
    var step by remember { mutableStateOf(HearStep.INTRO) }
    var run by remember { mutableStateOf(HearingRun()) }
    var attempt by remember { mutableIntStateOf(0) }
    var isEarly by remember { mutableStateOf(false) }
    var isArmed by remember { mutableStateOf(false) }
    var isAfter by remember { mutableStateOf(true) }
    val isTesting = step == HearStep.WAITING || step == HearStep.TONES || step == HearStep.SWAP
    val result = remember(run) { if (run.isDone) HearingTest.curves(run.left, run.right) else EarCurves.EVEN }

    fun end(next: HearStep) {
        tones.close()
        onFinish(false)
        step = next
    }
    fun leave() {
        tones.close()
        onFinish(false)
        onBack()
    }
    fun start() {
        run = HearingRun()
        isEarly = false
        isAfter = true
        step = HearStep.WAITING
        onStart()
    }
    fun answer(level: Float) {
        isArmed = false
        isEarly = false
        tones.quiet()
        val before = run.ear
        run = run.answered(level)
        if (run.isDone) {
            tones.close()
            step = HearStep.RESULT
        } else if (run.ear != before) step = HearStep.SWAP
    }
    fun tap() {
        if (!isArmed) return
        val seconds = tones.seconds
        if (HearingTest.isEarly(seconds)) {
            isArmed = false
            isEarly = true
            attempt++
        } else answer(HearingTest.level(seconds - HearingTest.REACTION))
    }

    BackHandler { leave() }
    val finishNow by rememberUpdatedState(onFinish)
    DisposableEffect(Unit) {
        onDispose {
            tones.close()
            finishNow(false)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (isTesting) end(HearStep.STOPPED) }
    val view = LocalView.current
    DisposableEffect(isTesting) {
        view.keepScreenOn = isTesting
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(isWorn, status == null, step) {
        if (isTesting && !isWorn || status == null && (isTesting || step == HearStep.RESULT || step == HearStep.LISTEN)) end(HearStep.STOPPED)
    }

    // The tones begin once the earbuds say that nothing colors them.
    val latest by rememberUpdatedState(status)
    LaunchedEffect(step) {
        if (step != HearStep.WAITING) return@LaunchedEffect
        var hasAsked = false
        repeat((PATIENCE_MS / 100).toInt()) {
            delay(100)
            val now = latest ?: return@LaunchedEffect
            if (now.isHearIdWaiting) hasAsked = true
            else if (now.isHearIdOn && now.hearIdProfile?.shown == EarCurves.EVEN) {
                if (tones.open()) step = HearStep.TONES else end(HearStep.STOPPED)
                return@LaunchedEffect
            } else if (hasAsked && now.isHearIdRefused) {
                end(HearStep.FAILED)
                return@LaunchedEffect
            }
        }
        end(HearStep.FAILED)
    }
    LaunchedEffect(step, run, attempt) {
        if (step != HearStep.TONES) return@LaunchedEffect
        tones.play(run.ear, HearingTest.TONES[run.tone], Random.nextDouble(.9, 3.1).toFloat())
        delay(CALM_MS)
        isArmed = true
        while (true) {
            if (!tones.isUndisturbed) return@LaunchedEffect end(HearStep.STOPPED)
            if (tones.seconds > HearingTest.SECONDS + HearingTest.REACTION) return@LaunchedEffect answer(HearingTest.LOUD)
            delay(100)
        }
    }

    val motion = MaterialTheme.motionScheme
    // One page for all the tones, so the shape can spring from each into the next.
    AnimatedContent(
        step, modifier.background(MaterialTheme.colorScheme.background),
        transitionSpec = {
            (slideInHorizontally(motion.defaultSpatialSpec()) { it / 5 } + fadeIn(motion.defaultEffectsSpec())) togetherWith
                (slideOutHorizontally(motion.fastSpatialSpec()) { -it / 8 } + fadeOut(motion.fastEffectsSpec()))
        },
        label = "step",
    ) { shown ->
        val again = stringResource(R.string.hearing_start_again)
        val name = stringResource(R.string.hear_test)
        when (shown) {
            HearStep.INTRO -> Page(name, onClose = ::leave, foot = { WideBtn(stringResource(R.string.hearing_start), ::start, enabled = isWorn && status != null) }) { Intro(finish) }
            HearStep.WAITING -> Page(name, onClose = ::leave) {
                Bloom(0, 0, Modifier.fillMaxWidth().height(360.dp))
                Statement(stringResource(R.string.hear_test_waiting), null, size = 30)
            }
            HearStep.TONES -> Tones(run, isEarly, attempt, ::tap, ::leave)
            HearStep.SWAP -> Page(name, onClose = ::leave, foot = { WideBtn(stringResource(R.string.hear_test_continue), { step = HearStep.TONES }) }) {
                val art by rememberEarbudArt(finish)
                Blob(BLOOMS[1], 300.dp, earColors(1).first, Modifier.align(Alignment.CenterHorizontally).padding(vertical = 16.dp)) {
                    Canvas(Modifier.size(210.dp)) { art?.let { drawBud(it.right, center, size.width / BUD_SIZE, 0f, 1f) } }
                }
                Statement(stringResource(R.string.hear_test_swap), stringResource(R.string.hear_test_swap_text))
            }
            HearStep.RESULT -> Page(
                name, onClose = ::leave,
                foot = {
                    WideBtn(stringResource(R.string.hearing_again), ::start, ButtonKind.NEUTRAL, enabled = isWorn)
                    WideBtn(stringResource(R.string.hear_test_listen), {
                        isAfter = true
                        onTry(result)
                        step = HearStep.LISTEN
                    })
                },
            ) {
                Headline(R.string.hear_test_result, stringResource(findingText(HearingTest.finding(result))))
                val art by rememberEarbudArt(finish)
                EarCards(result, art, editable = false)
            }
            HearStep.LISTEN -> {
                val isReady = status?.isHearIdWaiting == false && !status.isHearIdRefused
                Page(
                    name, onClose = ::leave,
                    actions = { PlayButton(isPlaying, onPlayPause) },
                    foot = {
                        if (isAfter) WideBtn(stringResource(R.string.hear_test_keep), {
                            onFinish(true)
                            onBack()
                        }, enabled = isReady) else WideBtn(stringResource(R.string.hear_test_leave), ::leave)
                    },
                ) {
                    Headline(R.string.hear_test_compare, stringResource(R.string.hear_test_compare_text))
                    Segments(
                        listOf(Choice(stringResource(R.string.hear_test_before)), Choice(stringResource(R.string.hear_test_after))), if (isAfter) 1 else 0,
                        {
                            if ((it == 1) != isAfter) {
                                isAfter = it == 1
                                onTry(if (isAfter) result else null)
                            }
                        },
                        Modifier.padding(bottom = 12.dp),
                    )
                    if (status?.isHearIdRefused == true) Note(stringResource(R.string.hear_id_refused), Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
                    val art by rememberEarbudArt(finish)
                    // "Before" may be off, and then nothing shapes the sound.
                    val before = status?.hearIdProfile?.takeIf { status.isHearIdOn }?.shown ?: EarCurves.EVEN
                    EarCards(if (isAfter) result else before, art, editable = false)
                    if (isAfter) Text(
                        stringResource(R.string.hear_test_keep_text), style = SMALL, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 14.dp),
                    )
                }
            }
            HearStep.STOPPED, HearStep.FAILED -> Page(name, onClose = ::leave, foot = { WideBtn(again, ::start, enabled = isWorn && status != null) }) {
                val scheme = MaterialTheme.colorScheme
                val isStopped = shown == HearStep.STOPPED
                IconBlob(RadialShape.Cookie4, 190.dp, scheme.errorContainer, Icons.Rounded.HearingDisabled, scheme.onErrorContainer, Modifier.align(Alignment.CenterHorizontally).padding(top = 60.dp), 76.dp)
                Statement(
                    stringResource(if (isStopped) R.string.hearing_stopped else R.string.hear_test_failed),
                    stringResource(if (isStopped) R.string.hear_test_stopped_text else R.string.hear_test_failed_text), Modifier.padding(top = 16.dp),
                )
            }
        }
    }
}

private fun findingText(finding: HearingFinding) = when (finding) {
    HearingFinding.LEFT -> R.string.hear_test_find_left
    HearingFinding.RIGHT -> R.string.hear_test_find_right
    HearingFinding.BOTH -> R.string.hear_test_find_both
    HearingFinding.EVEN -> R.string.hear_test_find_even
    HearingFinding.OTHER -> R.string.hear_test_find_other
}

@Composable
private fun Headline(title: Int, text: String) {
    Text(stringResource(title), style = display(34), color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp))
    Lead(text)
}

@Composable
private fun PlayButton(isPlaying: Boolean, onClick: () -> Unit) =
    BarButton(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (isPlaying) R.string.action_pause else R.string.action_play), onClick)

@Composable
private fun ColumnScope.Intro(finish: BudsFinish?) {
    EarbudStage(finish, BLOOMS[3], MaterialTheme.colorScheme.primaryContainer, 210.dp)
    Headline(R.string.hear_test_title, stringResource(R.string.hear_test_lead))
    val rows = listOf(
        Triple(R.string.hear_test_count, R.string.hear_test_count_text, Icons.Rounded.Timer),
        Triple(R.string.hearing_quiet, R.string.hearing_quiet_text, Icons.AutoMirrored.Rounded.VolumeOff),
        Triple(R.string.hear_test_volume, R.string.hear_test_volume_text, Icons.AutoMirrored.Rounded.VolumeUp),
    ).map { (title, text, icon) -> Triple(stringResource(title), stringResource(text), icon) }
    Rows { rows.forEach { (title, text, icon) -> info(title, text, icon) } }
    Text(
        stringResource(R.string.hear_test_medical), style = SMALL, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 14.dp),
    )
}

@Composable
private fun Tones(run: HearingRun, isEarly: Boolean, attempt: Int, onTap: () -> Unit, onStop: () -> Unit) {
    // The last answer moves on to another page, and this one keeps its last tone while it leaves.
    val tone = run.tone.coerceAtMost(BLOOMS.lastIndex)
    val hz = HearingTest.TONES[tone]
    val number = NumberFormat.getInstance(LocalConfiguration.current.locales[0])
    val pitch = if (hz < 1000) stringResource(R.string.hear_test_hz, number.format(hz)) else stringResource(R.string.hear_test_khz, number.format(hz / 1000.0))
    val haptics = LocalHapticFeedback.current
    val label = stringResource(R.string.hear_test_tap)
    val tapped by rememberUpdatedState {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        onTap()
    }
    Page(
        stringResource(if (run.ear == 0) R.string.hear_id_left else R.string.hear_id_right), onClose = onStop,
        actions = { Text(pitch, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 6.dp)) },
        foot = { WideBtn(stringResource(R.string.stop), onStop, ButtonKind.NEUTRAL) },
    ) {
        Progress(tone)
        Bloom(
            tone, run.left.size + run.right.size + attempt,
            Modifier.fillMaxWidth().height((LocalConfiguration.current.screenHeightDp - 350).coerceIn(240, 480).dp)
                .semantics {
                    role = Role.Button
                    contentDescription = label
                    onClick {
                        tapped()
                        true
                    }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown().consume()
                        tapped()
                    }
                },
        )
        Statement(
            stringResource(if (isEarly) R.string.hear_test_early else R.string.hear_test_tap),
            stringResource(if (isEarly) R.string.hear_test_early_text else R.string.hear_test_tap_text),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 26,
        )
    }
}

@Composable
private fun Progress(tone: Int) {
    val scheme = MaterialTheme.colorScheme
    val count = "${tone + 1} / ${BLOOMS.size}"
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).semantics { contentDescription = count }, Arrangement.spacedBy(6.dp)) {
        for (i in BLOOMS.indices) {
            val share by animateFloatAsState(if (i == tone) 2.2f else 1f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "dot")
            val color = if (i < tone) scheme.primary else if (i == tone) scheme.outline else scheme.outlineVariant
            Box(Modifier.weight(share.coerceAtLeast(.5f)).height(12.dp).clip(CircleShape).background(color))
        }
    }
}

/**
 * Breathes at its own pace: nothing here may show when a tone begins, or people would tap by eye.
 * Springs into the shape of the next [tone], and jumps whenever [taps] changes.
 */
@Composable
private fun Bloom(tone: Int, taps: Int, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val still = LocalReduceMotion.current
    val clock by rememberClock()
    val position by animateFloatAsState(tone.toFloat(), spring(.45f, 200f), label = "bloom")
    val pop = remember { Animatable(1f) }
    LaunchedEffect(taps) {
        if (taps == 0 || still) return@LaunchedEffect
        launch {
            pop.snapTo(.86f)
            pop.animateTo(1f, spring(.35f, 380f))
        }
    }
    val radii = remember { FloatArray(RadialShape.POINTS) }
    val path = remember { Path() }
    Canvas(modifier.clip(RoundedCornerShape(40.dp))) {
        blendAt(BLOOMS, position, radii)
        val radius = size.minDimension * .4f * pop.value
        val breath = sin(clock / 3.6f * TURN)
        drawShape(path, radii, scheme.primary, radius * (1f + .035f * breath), clock * .12f + position * .5f)
        drawShape(path, radii, scheme.primaryContainer, radius * .6f * (1f - .035f * breath), -clock * .12f - position * .5f, alpha = .35f)
    }
}
