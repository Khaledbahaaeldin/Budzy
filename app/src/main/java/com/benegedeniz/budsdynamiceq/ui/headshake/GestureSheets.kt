package com.benegedeniz.budsdynamiceq.ui.headshake

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.SpatialAudioOff
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsController.ImuSide
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.data.model.FlowAction
import com.benegedeniz.budsdynamiceq.data.model.HeadGesture
import com.benegedeniz.budsdynamiceq.gesture.QuaternionSample
import com.benegedeniz.budsdynamiceq.ui.flow.Step
import com.benegedeniz.budsdynamiceq.ui.flow.StepEditor
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.kit.BarButton
import com.benegedeniz.budsdynamiceq.ui.kit.BudzySheet
import com.benegedeniz.budsdynamiceq.ui.kit.EarbudStage
import com.benegedeniz.budsdynamiceq.ui.kit.Head3D
import com.benegedeniz.budsdynamiceq.ui.kit.HeadPose
import com.benegedeniz.budsdynamiceq.ui.kit.MorphShape
import com.benegedeniz.budsdynamiceq.ui.kit.NameField
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.SMALL
import com.benegedeniz.budsdynamiceq.ui.kit.StepDots
import com.benegedeniz.budsdynamiceq.ui.kit.SubHead
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.rememberClock
import com.benegedeniz.budsdynamiceq.ui.state.HeadShakeUiState
import java.util.Locale
import kotlin.math.max
import kotlin.math.sin

internal fun List<Step>.canSave() = isNotEmpty() && none { (it.action as? FlowAction.AppAction)?.packageName?.isEmpty() == true }

@Composable
fun GestureEditor(
    gesture: HeadGesture, model: BudsModel, canImprove: Boolean, onClose: () -> Unit, onImprove: () -> Unit,
    onSave: (name: String, actions: List<FlowAction>, chime: Boolean, enabled: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(gesture.name) }
    var chime by remember { mutableStateOf(gesture.playChime) }
    var enabled by remember { mutableStateOf(gesture.enabled) }
    var steps by remember { mutableStateOf(gesture.actions.map { Step(it) }) }
    val scroll = rememberScrollState()
    Page(
        stringResource(R.string.gest_edit), onClose = onClose, scroll = scroll,
        actions = { BarButton(Icons.Rounded.FiberManualRecord, stringResource(R.string.gest_improve, gesture.name), onImprove, enabled = canImprove) },
        foot = { WideBtn(stringResource(R.string.save), { onSave(name.trim(), steps.map { it.action }, chime, enabled) }, enabled = name.isNotBlank() && steps.canSave()) },
    ) {
        NameField(name, { name = it }, label = stringResource(R.string.gest_name))
        val on = stringResource(R.string.gest_on)
        val tone = stringResource(R.string.gest_chime)
        Rows(Modifier.padding(top = 12.dp)) {
            switch(on, enabled) { enabled = it }
            switch(tone, chime) { chime = it }
        }
        SubHead(stringResource(R.string.step_what))
        StepEditor(steps, { steps = it }, model, scroll, canInsist = false)
    }
}

private const val INTRO_PAGES = 3

@Composable
fun GesturesIntro(finish: BudsFinish?, onClose: () -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    BudzySheet(
        onClose, null,
        buttons = { sheet -> WideBtn(stringResource(if (page < INTRO_PAGES - 1) R.string.gest_next else R.string.got_it), { if (page < INTRO_PAGES - 1) page++ else sheet.close() }) },
    ) { IntroPage(page, finish) }
}

@Composable
fun ColumnScope.IntroPage(page: Int, finish: BudsFinish?) {
    val scheme = MaterialTheme.colorScheme
    val shape = listOf(RadialShape.Bloom, RadialShape.Cookie4, RadialShape.Cookie9)[page]
    val color = listOf(scheme.surfaceContainerHighest, scheme.errorContainer, scheme.primary)[page]
    Box(Modifier.fillMaxWidth().height(270.dp), Alignment.Center) {
        MorphShape(shape, color, Modifier.size(250.dp), rollIn = true)
        when (page) {
            0 -> {
                val clock by rememberClock()
                Head3D(Modifier.offset(y = (-8).dp).size(210.dp)) { HeadPose.of(.3f, .1f + .3f * max(0f, sin(clock * 3.2f))) }
            }
            1 -> Icon(Icons.Rounded.SpatialAudioOff, null, Modifier.size(92.dp), tint = scheme.onErrorContainer)
            else -> EarbudStage(finish, null, color, 250.dp)
        }
    }
    val title = listOf(R.string.gest_intro1, R.string.gest_intro2, R.string.gest_intro3)[page]
    val text = listOf(R.string.gest_intro1_text, R.string.gest_intro2_text, R.string.gest_intro3_text)[page]
    SheetWords(stringResource(title), stringResource(text))
    StepDots(INTRO_PAGES, page, Modifier.padding(top = 16.dp))
}

@Composable
private fun SheetWords(title: String, text: String) {
    Text(title, style = com.benegedeniz.budsdynamiceq.ui.kit.display(26), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp))
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp))
}

@Composable
fun MovementIntro(onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    BudzySheet(onClose, null, buttons = { sheet -> WideBtn(stringResource(R.string.got_it), { sheet.close() }) }) {
        Box(Modifier.fillMaxWidth().height(230.dp), Alignment.Center) {
            MorphShape(RadialShape.Bloom, scheme.secondaryContainer, Modifier.size(220.dp), rollIn = true)
            Icon(Icons.Rounded.DirectionsBus, null, Modifier.size(88.dp), tint = scheme.onSecondaryContainer)
        }
        SheetWords(stringResource(R.string.moves_intro), stringResource(R.string.moves_intro_text))
    }
}

@Composable
fun SensorSheet(viewModel: HeadShakeViewModel, state: HeadShakeUiState, onCollect: () -> Unit, onClose: () -> Unit) {
    DisposableEffect(Unit) {
        viewModel.startVisualizer()
        onDispose { viewModel.stopVisualizer() }
    }
    val sample by viewModel.spatialDataFlow.collectAsState(null)
    val motion = rememberHeadMotion(viewModel.spatialDataFlow)
    val from = when (state.activeImuSide) {
        ImuSide.LEFT -> stringResource(R.string.sensor_left)
        ImuSide.RIGHT -> stringResource(R.string.sensor_right)
        ImuSide.UNKNOWN -> null
    }
    BudzySheet(
        onClose, stringResource(R.string.gest_sensor), if (sample == null) stringResource(R.string.sensor_waiting) else from,
        buttons = { sheet -> WideBtn(stringResource(R.string.sensor_done), { sheet.close() }) },
    ) { sheet -> SensorBody(sample, motion, state.invertPitch) { sheet.close(onCollect) } }
}

@Composable
fun ColumnScope.SensorBody(sample: QuaternionSample?, motion: HeadMotion, isFlipped: Boolean, onCollect: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    HeadStage(motion, RadialShape.Cookie12, scheme.surfaceContainerHighest, 230.dp, alpha = if (sample == null) .4f else 1f)
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(6.dp)) {
        listOf("X" to sample?.x, "Y" to sample?.y, "Z" to sample?.z, "W" to sample?.w).forEach { (axis, value) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(axis, style = SMALL, color = scheme.onSurfaceVariant)
                Text(
                    if (value == null) "-" else String.format(Locale.ROOT, "%.2f", value), fontWeight = FontWeight.Bold, color = scheme.onSurface, maxLines = 1,
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                )
            }
        }
    }
    val title = stringResource(if (isFlipped) R.string.sensor_flipped else R.string.sensor_normal)
    val detail = if (isFlipped) stringResource(R.string.sensor_flipped_text) else null
    val help = stringResource(R.string.sensor_help)
    val helpText = stringResource(R.string.sensor_help_text)
    Rows {
        info(title, detail, Icons.Rounded.SwapVert)
        link(help, helpText, Icons.Rounded.BugReport, onClick = onCollect)
    }
}
