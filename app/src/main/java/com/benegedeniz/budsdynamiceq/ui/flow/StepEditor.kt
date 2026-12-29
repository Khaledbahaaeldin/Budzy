package com.benegedeniz.budsdynamiceq.ui.flow

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.FlowAction
import com.benegedeniz.budsdynamiceq.data.model.GestureAction
import com.benegedeniz.budsdynamiceq.ui.home.springClickable
import com.benegedeniz.budsdynamiceq.ui.kit.BarButton
import com.benegedeniz.budsdynamiceq.ui.kit.BudzySlider
import com.benegedeniz.budsdynamiceq.ui.kit.BudzySwitch
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.Btn
import com.benegedeniz.budsdynamiceq.ui.kit.LocalNotices
import com.benegedeniz.budsdynamiceq.ui.kit.NameField
import com.benegedeniz.budsdynamiceq.ui.kit.SMALL
import com.benegedeniz.budsdynamiceq.ui.kit.SortColumn
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.cardColor
import com.benegedeniz.budsdynamiceq.ui.theme.LocalReduceMotion
import java.util.UUID
import kotlin.math.roundToInt

/** An action with an identity, so two equal waits can still be told apart while sorting. */
data class Step(val action: FlowAction, val id: String = UUID.randomUUID().toString())

private class Picking(val step: Step?)

private val BY_HAND = setOf(GestureAction.PLAY, GestureAction.PAUSE, GestureAction.PLAY_PAUSE)

/** What runs, top to bottom. Used for gestures and wear actions alike. */
@Composable
fun StepEditor(
    steps: List<Step>, onSteps: (List<Step>) -> Unit, model: BudsModel, scroll: ScrollState, modifier: Modifier = Modifier,
    fitTestAlone: Boolean = true, forbidden: List<GestureAction> = emptyList(), canInsist: Boolean = false,
) {
    val notices = LocalNotices.current
    val removed = stringResource(R.string.step_removed)
    val undo = stringResource(R.string.undo)
    var picking by remember { mutableStateOf<Picking?>(null) }
    var appFor by remember { mutableStateOf<Step?>(null) }
    val latest = remember { arrayOf(steps) }.also { it[0] = steps }
    val started = remember { steps.map { it.id }.toSet() }
    val calls = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun update(step: Step, action: FlowAction) = onSteps(latest[0].map { if (it.id == step.id) it.copy(action = action) else it })

    Column(modifier) {
        if (steps.isEmpty()) {
            Text(stringResource(R.string.step_none), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp, vertical = 14.dp))
        }
        SortColumn(steps, { it.id }, onSteps, scroll) { step, handle, isHeld ->
            StepCard(
                step.action, model, handle, isHeld, isNew = step.id !in started, canInsist,
                onChange = { update(step, it) },
                onPickAction = { picking = Picking(step) }, onPickApp = { appFor = step },
                onRemove = {
                    val at = latest[0].indexOfFirst { it.id == step.id }
                    onSteps(latest[0] - step)
                    notices?.show(removed, undo) { onSteps(latest[0].toMutableList().apply { add(at.coerceIn(0, size), step) }) }
                },
            )
        }
        val isFull = fitTestAlone && steps.any { it.action.kind == GestureAction.FIT_TEST }
        if (isFull) Text(stringResource(R.string.step_fit_alone), style = SMALL, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, top = 10.dp))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.spacedBy(6.dp)) {
            WideBtn(stringResource(R.string.action), { picking = Picking(null) }, ButtonKind.TONAL, Icons.Rounded.Add, enabled = !isFull)
            WideBtn(stringResource(R.string.step_wait), { onSteps(steps + Step(FlowAction.DelayAction(500))) }, ButtonKind.TONAL, Icons.Rounded.Timer, enabled = !isFull)
        }
    }

    picking?.let { target ->
        ActionSheet(
            model, hasSteps = steps.any { it.id != target.step?.id }, fitTestAlone, forbidden,
            onPick = { action ->
                if (action == GestureAction.ACCEPT_CALL || action == GestureAction.REJECT_CALL) calls.launch(Manifest.permission.ANSWER_PHONE_CALLS)
                val step = target.step?.let { if (it.action.kind == action) it else it.copy(action = action.toStep()) } ?: Step(action.toStep())
                if (target.step == null) onSteps(latest[0] + step) else update(step, step.action)
                if (action == GestureAction.LAUNCH_APP) appFor = step
            },
            onClose = { picking = null },
        )
    }
    appFor?.let { step ->
        AppSheet(onPick = { packageName, name -> update(step, FlowAction.AppAction(packageName, name)) }, onClose = { appFor = null })
    }
}

@Composable
private fun StepCard(
    action: FlowAction, model: BudsModel, handle: Modifier, isHeld: Boolean, isNew: Boolean, canInsist: Boolean,
    onChange: (FlowAction) -> Unit, onPickAction: () -> Unit, onPickApp: () -> Unit, onRemove: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isWait = action is FlowAction.DelayAction
    val name = stringResource(action.kind?.label(model) ?: R.string.step_wait)
    val still = LocalReduceMotion.current
    val arrival = remember { Animatable(if (isNew && !still) .9f else 1f) }
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    LaunchedEffect(Unit) { arrival.animateTo(1f, spec) }
    val lift by animateFloatAsState(if (isHeld) 1f else 0f, spec, label = "lift")
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.fillMaxWidth()
            .graphicsLayer {
                scaleX = arrival.value + .02f * lift
                scaleY = scaleX
                shadowElevation = 14.dp.toPx() * lift.coerceAtLeast(0f)
                this.shape = shape
                clip = true
            }
            .background(if (isWait) scheme.surfaceContainerHigh else cardColor)
            .padding(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Handle(stringResource(R.string.step_move, name), handle)
            Row(
                Modifier.weight(1f).then(if (isWait) Modifier else Modifier.springClickable(18.dp, onClick = onPickAction)).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(action.icon, null, tint = scheme.primary)
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onSurface)
            }
            BarButton(Icons.Rounded.Close, stringResource(R.string.step_remove, name), onRemove, tint = scheme.onSurfaceVariant)
        }
        val inner = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
        when (action) {
            is FlowAction.DelayAction -> Amount(
                action.ms.toFloat(), 100f..maxOf(2000f, action.ms.toFloat()), 100, stringResource(R.string.step_wait_label), { stringResource(R.string.step_ms, it) }, inner,
            ) { onChange(FlowAction.DelayAction(it.toLong())) }
            is FlowAction.VolumeAction -> Amount(action.percentage.toFloat(), 0f..100f, 5, stringResource(R.string.step_volume_label), { stringResource(R.string.step_to, it) }, inner) { onChange(FlowAction.VolumeAction(it)) }
            is FlowAction.ModifyVolumeAction -> Amount(action.percentage.toFloat(), 5f..100f, 5, stringResource(R.string.step_volume_label), { stringResource(R.string.step_by, it) }, inner) { onChange(action.copy(percentage = it)) }
            is FlowAction.AppAction -> Row(inner, verticalAlignment = Alignment.CenterVertically) {
                if (action.packageName.isNotEmpty()) Text(action.appName, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
                Btn(stringResource(if (action.packageName.isEmpty()) R.string.step_choose_app else R.string.step_change_app), onPickApp, kind = ButtonKind.TONAL, small = true)
            }
            is FlowAction.TtsAction -> Column(inner) {
                NameField(action.text, { onChange(action.copy(text = it)) }, hint = stringResource(R.string.step_say_hint))
                InlineSwitch(stringResource(R.string.step_louder), null, action.asAnnouncement) { onChange(action.copy(asAnnouncement = it)) }
            }
            is FlowAction.SystemAction -> if (canInsist && action.action in BY_HAND) {
                InlineSwitch(stringResource(R.string.step_always), stringResource(R.string.step_always_text), !action.respectManualIntent, inner) { onChange(action.copy(respectManualIntent = !it)) }
            }
        }
    }
}

@Composable
fun Handle(label: String, modifier: Modifier = Modifier) {
    Box(modifier.size(48.dp), Alignment.Center) { Icon(Icons.Rounded.DragIndicator, label, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** The value in words over a slider that stops at every [step]. */
@Composable
private fun Amount(value: Float, range: ClosedFloatingPointRange<Float>, step: Int, label: String, text: @Composable (Int) -> String, modifier: Modifier, onValue: (Int) -> Unit) {
    fun whole(v: Float) = ((v / step).roundToInt() * step).coerceIn(range.start.toInt(), range.endInclusive.toInt())
    Column(modifier) {
        Text(text(value.roundToInt()), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        BudzySlider(value, { v -> whole(v).let { if (it != value.roundToInt()) onValue(it) } }, range, label)
    }
}

@Composable
private fun InlineSwitch(title: String, detail: String?, checked: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Row(
        modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            if (detail != null) Text(detail, style = SMALL, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        BudzySwitch(checked, null)
    }
}
