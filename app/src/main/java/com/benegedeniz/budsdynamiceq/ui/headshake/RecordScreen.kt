@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.headshake

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.data.model.FlowAction
import com.benegedeniz.budsdynamiceq.data.model.GestureAction
import com.benegedeniz.budsdynamiceq.gesture.QuaternionSample
import com.benegedeniz.budsdynamiceq.ui.flow.Loading
import com.benegedeniz.budsdynamiceq.ui.flow.Step
import com.benegedeniz.budsdynamiceq.ui.flow.StepEditor
import com.benegedeniz.budsdynamiceq.ui.flow.shortText
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.kit.Btn
import com.benegedeniz.budsdynamiceq.ui.kit.BudzyDialog
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.Card
import com.benegedeniz.budsdynamiceq.ui.kit.CardText
import com.benegedeniz.budsdynamiceq.ui.kit.EarbudStage
import com.benegedeniz.budsdynamiceq.ui.kit.Lead
import com.benegedeniz.budsdynamiceq.ui.kit.MorphShape
import com.benegedeniz.budsdynamiceq.ui.kit.NameField
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.SMALL
import com.benegedeniz.budsdynamiceq.ui.kit.SubHead
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.drawShape
import com.benegedeniz.budsdynamiceq.ui.state.HeadShakeUiState
import com.benegedeniz.budsdynamiceq.ui.theme.LocalReduceMotion
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val NEW_SAMPLES = 5
private const val EXTRA_SAMPLES = 3
private const val FILTER_SECONDS = 30

/** What the recording page shows at one moment. */
data class RecordView(
    val step: RecordingState,
    val title: String = "",
    val isConnected: Boolean = true,
    val isFilter: Boolean = false,
    val isImproving: Boolean = false,
    val recorded: Int = 0,
    val progress: Float = 0f,
    val warning: Int? = null,
    val isCaught: Boolean = false,
) {
    val wanted get() = if (isImproving) EXTRA_SAMPLES else NEW_SAMPLES
}

class RecordActions(
    val onClose: () -> Unit = {}, val onSetUp: () -> Unit = {}, val onRecord: () -> Unit = {}, val onStop: () -> Unit = {},
    val onRedo: () -> Unit = {}, val onAgain: () -> Unit = {}, val onSave: () -> Unit = {}, val onConnect: () -> Unit = {},
)

@Composable
fun RecordScreen(viewModel: HeadShakeViewModel, state: HeadShakeUiState, model: BudsModel, finish: BudsFinish?) {
    val editing by viewModel.editingGesture.collectAsState()
    val isFilter by viewModel.isRecordingNoise.collectAsState()
    val index by viewModel.currentRecordingIndex.collectAsState()
    val progress by viewModel.recordingProgress.collectAsState()
    val warning by viewModel.consistencyWarning.collectAsState()
    val caught by viewModel.testResult.collectAsState()
    val conflict by viewModel.conflictWarning.collectAsState()
    val templates by viewModel.recordedTemplates.collectAsState()
    val intensity = viewModel.currentMotionIntensity.collectAsState()
    var name by rememberSaveable { mutableStateOf("") }
    var steps by remember { mutableStateOf(listOf(Step(FlowAction.SystemAction(GestureAction.PLAY_PAUSE)))) }
    val motion = rememberHeadMotion(viewModel.spatialDataFlow)
    val haptics = LocalHapticFeedback.current
    val step = state.recordingState

    LaunchedEffect(step) {
        when (step) {
            // The eyes are off the screen while the head moves, so the phone answers in the hand.
            RecordingState.SAMPLE_DONE -> haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            RecordingState.ALL_RECORDED -> viewModel.testGesture()
            RecordingState.RECORDING -> motion.recentre()
            else -> {}
        }
    }
    LaunchedEffect(caught) { if (caught != null) haptics.performHapticFeedback(HapticFeedbackType.Confirm) }
    var wasLost by remember { mutableStateOf(false) }
    LaunchedEffect(state.isConnected) {
        if (state.isConnected && wasLost) viewModel.resumeRecording()
        wasLost = !state.isConnected
    }

    val isTrying = step == RecordingState.TESTING || step == RecordingState.ALL_RECORDED
    val save = { viewModel.saveGesture(name.trim(), steps.map { it.action }) }
    RecordContent(
        RecordView(
            step, editing?.name ?: name, state.isConnected, isFilter, editing != null,
            if (step == RecordingState.SAMPLE_DONE) index + 1 else if (step == RecordingState.READY_FOR_SAMPLE) 0 else index, progress, warning, caught != null,
        ),
        RecordActions(
            onClose = viewModel::cancelRecording,
            onSetUp = {
                if (isFilter) viewModel.updateNoiseProfileSettings(name.trim(), true)
                viewModel.startRecordingSetup()
            },
            onRecord = { if (isFilter) viewModel.startContinuousRecording() else if (step == RecordingState.SAMPLE_DONE) viewModel.nextSample() else viewModel.startRecording() },
            onStop = { if (isFilter) viewModel.stopContinuousRecording() else viewModel.stopSample() },
            onRedo = viewModel::redoLastRecording,
            onAgain = {
                viewModel.stopTesting()
                viewModel.redoAll()
            },
            onSave = save, onConnect = viewModel::reconnect,
        ),
        name, { name = it }, steps, { steps = it }, model, finish, motion, { intensity.value },
    )

    conflict?.let { found ->
        val other = found.conflictingGesture
        SimilarDialog(
            other?.name.orEmpty(), templates.lastOrNull().orEmpty(), other?.templates?.firstOrNull().orEmpty(),
            onKeep = {
                viewModel.keepSimilar()
                if (isTrying) save()
            },
            onAgain = {
                viewModel.dismissConflictWarning()
                if (isTrying) {
                    viewModel.stopTesting()
                    viewModel.redoAll()
                } else viewModel.redoLastRecording()
            },
        )
    }
}

@Composable
fun RecordContent(
    view: RecordView, on: RecordActions, name: String, onName: (String) -> Unit, steps: List<Step>, onSteps: (List<Step>) -> Unit,
    model: BudsModel, finish: BudsFinish?, motion: HeadMotion, intensity: () -> Float,
) {
    val scheme = MaterialTheme.colorScheme
    if (!view.isConnected) return Page(view.title.ifBlank { stringResource(R.string.gest_new) }, onClose = on.onClose, foot = { WideBtn(stringResource(R.string.gest_connect), on.onConnect) }) {
        EarbudStage(finish, null, Color.Transparent, 260.dp, alpha = .5f)
        Status(stringResource(R.string.gest_lost), stringResource(R.string.gest_lost_text), size = 34)
    }
    if (view.step == RecordingState.SETUP) return SetUp(view.isFilter, on, name, onName, steps, onSteps, model, motion)

    val isTrying = view.step == RecordingState.TESTING || view.step == RecordingState.ALL_RECORDED
    val isBusy = view.step == RecordingState.RECORDING || view.step == RecordingState.CONTINUOUS_RECORDING || view.step == RecordingState.COUNTDOWN
    val isLast = view.recorded >= view.wanted
    Page(
        view.title, onClose = on.onClose,
        foot = {
            when {
                view.step == RecordingState.SAVING -> {}
                view.step == RecordingState.CONTINUOUS_RECORDING -> WideBtn(stringResource(R.string.gest_stop_save), on.onStop, ButtonKind.DANGER)
                isBusy -> WideBtn(stringResource(R.string.gest_stop), on.onStop, ButtonKind.NEUTRAL)
                isTrying -> {
                    WideBtn(stringResource(R.string.gest_again), on.onAgain, ButtonKind.NEUTRAL)
                    WideBtn(stringResource(R.string.gest_save), on.onSave)
                }
                view.step == RecordingState.SAMPLE_DONE -> {
                    WideBtn(stringResource(R.string.gest_redo), on.onRedo, ButtonKind.NEUTRAL)
                    WideBtn(stringResource(if (isLast) R.string.gest_try else R.string.gest_record), on.onRecord)
                }
                else -> WideBtn(stringResource(R.string.gest_record), on.onRecord)
            }
        },
    ) {
        if (view.step == RecordingState.SAVING) {
            Loading()
            Status(stringResource(R.string.gest_saving), "", size = 34)
            return@Page
        }
        HeadStage(motion, null, Color.Transparent, 300.dp) { Ring(isBusy, view.isCaught, if (isTrying) scheme.tertiaryContainer else scheme.primaryContainer, intensity) }
        val (title, text) = when {
            isTrying && view.isCaught -> {
                val run = mutableListOf<String>()
                for (s in steps) if (s.action !is FlowAction.DelayAction) run += s.action.shortText(model)
                stringResource(R.string.gest_caught) to if (view.isImproving) "" else stringResource(R.string.gest_caught_text, run.joinToString(", "))
            }
            isTrying -> stringResource(R.string.gest_try_title) to stringResource(R.string.gest_try_text)
            view.step == RecordingState.CONTINUOUS_RECORDING -> stringResource(R.string.gest_keep) to stringResource(R.string.gest_left, ceil(FILTER_SECONDS * (1 - view.progress)).roundToInt())
            isBusy -> stringResource(R.string.gest_now) to stringResource(R.string.gest_now_text)
            view.step == RecordingState.SAMPLE_DONE && isLast -> stringResource(R.string.gest_all) to stringResource(R.string.gest_all_text)
            view.step == RecordingState.SAMPLE_DONE -> stringResource(R.string.gest_good) to stringResource(R.string.gest_good_text)
            view.isFilter -> stringResource(R.string.gest_ready) to stringResource(R.string.gest_ready_filter)
            else -> stringResource(R.string.gest_ready) to stringResource(R.string.gest_ready_text, view.wanted)
        }
        Status(title, text, size = 34, height = 100)
        if (!view.isFilter) SampleDots(view.recorded, view.wanted)
        if (view.warning != null && !isBusy && !isTrying) Card(Modifier.padding(top = 16.dp), scheme.errorContainer, scheme.onErrorContainer, 16.dp) { CardText(stringResource(view.warning)) }
    }
}

@Composable
private fun SetUp(isFilter: Boolean, on: RecordActions, name: String, onName: (String) -> Unit, steps: List<Step>, onSteps: (List<Step>) -> Unit, model: BudsModel, motion: HeadMotion) {
    val scheme = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    Page(
        stringResource(if (isFilter) R.string.gest_filter_new else R.string.gest_new), onClose = on.onClose, scroll = scroll,
        foot = { WideBtn(stringResource(R.string.gest_record_it), on.onSetUp, enabled = name.isNotBlank() && (isFilter || steps.canSave())) },
    ) {
        HeadStage(motion, RadialShape.Bloom, scheme.surfaceContainerHighest, 220.dp)
        if (isFilter) Lead(stringResource(R.string.gest_filter_how), Modifier.padding(top = 12.dp))
        NameField(name, onName, label = stringResource(R.string.gest_name), hint = stringResource(if (isFilter) R.string.gest_filter_hint else R.string.gest_name_hint))
        if (!isFilter) {
            SubHead(stringResource(R.string.step_what))
            StepEditor(steps, onSteps, model, scroll)
        }
    }
}

/** Turns slowly while waiting; spikes and speeds up while the movement is being recorded. */
@Composable
private fun BoxScope.Ring(isBusy: Boolean, isCaught: Boolean, color: Color, intensity: () -> Float) {
    val still = LocalReduceMotion.current
    val spikes by animateFloatAsState(if (isBusy || isCaught) 1f else 0f, spring(.5f, 380f), label = "spikes")
    val push by animateFloatAsState(if (isBusy) (intensity() / 6f).coerceIn(0f, 1f) else if (isCaught) 1f else 0f, spring(.7f, 300f), label = "push")
    var turn by remember { mutableFloatStateOf(0f) }
    val busy by rememberUpdatedState(isBusy)
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            turn += (now - last) / 1e9f * if (busy) .7f else .12f
            last = now
        }
    }
    val radii = remember { FloatArray(RadialShape.POINTS) }
    val path = remember { Path() }
    val shapes = remember { listOf(RadialShape.Cookie12, RadialShape.Burst) }
    Canvas(Modifier.fillMaxSize()) {
        com.benegedeniz.budsdynamiceq.ui.home.blendAt(shapes, spikes, radii)
        drawShape(path, radii, color, size.height * (.45f + .02f * spikes + .03f * push), turn)
    }
}

@Composable
private fun SampleDots(recorded: Int, wanted: Int) {
    val scheme = MaterialTheme.colorScheme
    val label = stringResource(R.string.gest_count, recorded, wanted)
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = label }, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(wanted) { i ->
                val isIn = i < recorded
                val scale by animateFloatAsState(if (isIn) 1f else .76f, spring(.4f, 400f), label = "sample")
                MorphShape(if (isIn) RadialShape.Cookie9 else RadialShape.Circle, if (isIn) scheme.primary else scheme.surfaceContainerHighest, Modifier.size(52.dp), scale = scale)
            }
        }
        Text(label, style = SMALL, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
fun SimilarDialog(other: String, mine: List<QuaternionSample>, theirs: List<QuaternionSample>, onKeep: () -> Unit, onAgain: () -> Unit) {
    BudzyDialog(onKeep, stringResource(R.string.gest_similar, other), stringResource(R.string.gest_similar_text), art = { SimilarArt(other, mine, theirs) }) {
        Btn(stringResource(R.string.gest_keep_both), onKeep, kind = ButtonKind.TEXT)
        Btn(stringResource(R.string.gest_again), onAgain)
    }
}

/** The two movements one above the other, drawn from what the sensor measured. */
@Composable
fun SimilarArt(other: String, mine: List<QuaternionSample>, theirs: List<QuaternionSample>) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(Triple(stringResource(R.string.gest_similar_new), mine, scheme.primary), Triple(other, theirs, scheme.tertiary)).forEach { (name, samples, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val swing = remember(samples) { swingOf(samples, 28) }
                val path = remember { Path() }
                Canvas(Modifier.weight(1f).height(48.dp)) { drawWave(swing, path, color, 5.dp.toPx()) }
                Text(name, style = SMALL, color = scheme.onSurfaceVariant, textAlign = TextAlign.Start, maxLines = 2, modifier = Modifier.width(88.dp))
            }
        }
    }
}

/** A soft line through [values], each between -1 and 1. */
internal fun DrawScope.drawWave(values: FloatArray, path: Path, color: Color, stroke: Float) {
    fun at(i: Int) = Offset(stroke / 2 + i * (size.width - stroke) / (values.size - 1), size.height / 2 - values[i] * (size.height - stroke) / 2)
    path.rewind()
    path.moveTo(at(0).x, at(0).y)
    for (i in 1 until values.size) {
        val a = at(i - 1)
        val b = at(i)
        path.quadraticTo(a.x, a.y, (a.x + b.x) / 2, (a.y + b.y) / 2)
    }
    path.lineTo(at(values.size - 1).x, at(values.size - 1).y)
    drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
