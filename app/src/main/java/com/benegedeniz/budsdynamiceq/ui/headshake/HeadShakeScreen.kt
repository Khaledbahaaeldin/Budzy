@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.headshake

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.data.model.FlowAction
import com.benegedeniz.budsdynamiceq.data.model.HeadGesture
import com.benegedeniz.budsdynamiceq.ui.flow.chips
import com.benegedeniz.budsdynamiceq.ui.flow.shortText
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.kit.BarButton
import com.benegedeniz.budsdynamiceq.ui.kit.Btn
import com.benegedeniz.budsdynamiceq.ui.kit.BudzyDialog
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.Card
import com.benegedeniz.budsdynamiceq.ui.kit.CardText
import com.benegedeniz.budsdynamiceq.ui.kit.CardTitle
import com.benegedeniz.budsdynamiceq.ui.kit.FlowChips
import com.benegedeniz.budsdynamiceq.ui.kit.FullScreen
import com.benegedeniz.budsdynamiceq.ui.kit.IconBlob
import com.benegedeniz.budsdynamiceq.ui.kit.NoticeCard
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.SMALL
import com.benegedeniz.budsdynamiceq.ui.kit.Statement
import com.benegedeniz.budsdynamiceq.ui.kit.SubHead
import com.benegedeniz.budsdynamiceq.ui.kit.cardColor
import com.benegedeniz.budsdynamiceq.ui.state.HeadShakeUiState
import com.benegedeniz.budsdynamiceq.ui.theme.LocalReduceMotion

internal enum class Mood { OFFLINE, BLOCKED, OFF, ONE_OUT, MUTED, LISTENING }

internal val HeadShakeUiState.mood: Mood
    get() = when {
        !isConnected -> Mood.OFFLINE
        spatialAudioConflict || doubleTapEdgeConflict -> Mood.BLOCKED
        !headShakeEnabled -> Mood.OFF
        isMissingEarbud -> Mood.ONE_OUT
        lastDetectedGesture?.let { it.isNoiseProfile && it.blockGesturesOnMatch } == true -> Mood.MUTED
        else -> Mood.LISTENING
    }

@Composable
fun HeadShakeScreen(viewModel: HeadShakeViewModel, model: BudsModel, finish: BudsFinish?, onOpenSearch: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()
    val prefs = LocalContext.current.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE)
    var seenIntro by remember { mutableStateOf(prefs.getBoolean("has_seen_gestures_intro", false)) }
    var showsIntro by remember { mutableStateOf(false) }
    var showsSensor by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<HeadGesture?>(null) }
    val motion = rememberHeadMotion(viewModel.spatialDataFlow)

    LaunchedEffect(state.isConnected) { if (state.isConnected) viewModel.checkSpatialSensorAvailability() }

    GesturesContent(
        state, model, motion,
        onToggle = viewModel::toggleHeadShake, onRequireBoth = viewModel::toggleRequireBothEarbuds, onRetry = viewModel::checkSpatialSensorAvailability,
        onTurnOffDoubleTap = viewModel::turnOffDoubleTap, onFilters = { viewModel.isMovementCancellingScreenOpen = true },
        onImprove = viewModel::improveDetection, onEdit = { viewModel.editingFlowForGesture = it }, onDelete = { deleting = it },
        onAbout = { showsIntro = true }, onSensor = { showsSensor = true }, onSearch = onOpenSearch, modifier = modifier,
    )

    if (showsIntro || (state.headShakeEnabled && !seenIntro)) GesturesIntro(finish) {
        prefs.edit().putBoolean("has_seen_gestures_intro", true).apply()
        seenIntro = true
        showsIntro = false
    }
    if (showsSensor) SensorSheet(viewModel, state, onCollect = { viewModel.isSensorDebugScreenOpen = true }) { showsSensor = false }
    deleting?.let { gesture ->
        DeleteDialog(gesture.name, { deleting = null }) {
            viewModel.deleteGesture(gesture.id)
            deleting = null
        }
    }
    viewModel.editingFlowForGesture?.let { gesture ->
        val close = { viewModel.editingFlowForGesture = null }
        FullScreen(close) {
            GestureEditor(
                gesture, model, canImprove = state.mood == Mood.LISTENING, onClose = close,
                onImprove = {
                    close()
                    viewModel.improveDetection(gesture)
                },
            ) { name, actions, chime, enabled ->
                viewModel.updateGestureNameAndActions(gesture.id, name, actions, chime, enabled)
                close()
            }
        }
    }
    if (viewModel.isMovementCancellingScreenOpen) FullScreen({ viewModel.isMovementCancellingScreenOpen = false }) {
        MovementScreen(viewModel, state) { viewModel.isMovementCancellingScreenOpen = false }
    }
    if (viewModel.isSensorDebugScreenOpen) FullScreen({ viewModel.isSensorDebugScreenOpen = false }) {
        CollectScreen { viewModel.isSensorDebugScreenOpen = false }
    }
    if (state.recordingState != RecordingState.IDLE) FullScreen(viewModel::cancelRecording) { RecordScreen(viewModel, state, model, finish) }
}

@Composable
fun GesturesContent(
    state: HeadShakeUiState, model: BudsModel, motion: HeadMotion, onToggle: (Boolean) -> Unit, onRequireBoth: (Boolean) -> Unit, onRetry: () -> Unit,
    onTurnOffDoubleTap: () -> Unit, onFilters: () -> Unit, onImprove: (HeadGesture) -> Unit, onEdit: (HeadGesture) -> Unit, onDelete: (HeadGesture) -> Unit,
    onAbout: () -> Unit, onSensor: () -> Unit, onSearch: () -> Unit, modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val mood = state.mood
    val gestures = state.gestures.filter { !it.isNoiseProfile }
    val hit = state.lastDetectedGesture?.takeIf { !it.isNoiseProfile && mood == Mood.LISTENING }
    val isDim = mood != Mood.LISTENING && mood != Mood.MUTED

    Page(
        stringResource(R.string.tab_gestures), modifier, hasNavBar = true, onSearch = onSearch,
        actions = {
            BarButton(Icons.Rounded.MonitorHeart, stringResource(R.string.gest_sensor), onSensor)
            BarButton(Icons.Rounded.Info, stringResource(R.string.gest_about), onAbout)
        },
    ) {
        HeadStage(
            motion, if (mood == Mood.MUTED) RadialShape.Cookie4 else if (hit != null) RadialShape.Burst else RadialShape.Bloom,
            if (mood == Mood.MUTED) scheme.tertiaryContainer else if (hit != null) scheme.primaryContainer else scheme.surfaceContainerHighest,
            270.dp, alpha = if (isDim) .4f else 1f,
        )
        val steps = hit?.actions?.filter { it !is FlowAction.DelayAction }?.map { it.shortText(model) }?.joinToString(", ")
        Status(
            hit?.name ?: when (mood) {
                Mood.OFFLINE -> stringResource(R.string.gest_offline)
                Mood.BLOCKED -> stringResource(R.string.gest_blocked)
                Mood.OFF -> stringResource(R.string.gest_off)
                Mood.ONE_OUT -> stringResource(R.string.gest_one_out)
                Mood.MUTED -> stringResource(R.string.gest_muted, state.lastDetectedGesture?.name.orEmpty())
                Mood.LISTENING -> stringResource(R.string.gest_listening)
            },
            steps ?: when (mood) {
                Mood.OFFLINE -> stringResource(R.string.gest_offline_text)
                Mood.BLOCKED -> ""
                Mood.OFF -> stringResource(R.string.gest_off_text)
                Mood.ONE_OUT -> stringResource(R.string.gest_one_out_text)
                Mood.MUTED -> stringResource(R.string.gest_muted_text)
                Mood.LISTENING -> stringResource(R.string.gest_listening_text)
            },
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mood == Mood.BLOCKED && state.doubleTapEdgeConflict) NoticeCard(stringResource(R.string.gest_tap_title), stringResource(R.string.gest_tap_text)) {
                Btn(stringResource(R.string.gest_tap_off), onTurnOffDoubleTap, Modifier.padding(top = 14.dp), small = true)
            }
            if (mood == Mood.BLOCKED && state.spatialAudioConflict) Card {
                CardTitle(stringResource(R.string.gest_360_title))
                CardText(stringResource(R.string.gest_360_text))
                Btn(stringResource(R.string.gest_try_again), onRetry, Modifier.padding(top = 14.dp), ButtonKind.TONAL, small = true)
            }
            if (mood == Mood.ONE_OUT) Btn(stringResource(R.string.gest_one_is_enough), { onRequireBoth(false) }, Modifier.fillMaxWidth(), ButtonKind.TONAL)
            val title = stringResource(R.string.gest_switch)
            val detail = when {
                !state.headShakeEnabled -> stringResource(R.string.gest_switch_off)
                gestures.isEmpty() -> stringResource(R.string.gest_switch_none)
                else -> stringResource(R.string.gest_switch_on, gestures.size)
            }
            val both = stringResource(R.string.gest_both)
            val filters = stringResource(R.string.movement_cancelling)
            val filtersText = stringResource(R.string.gest_filters_text)
            Rows {
                switch(title, state.headShakeEnabled, detail, enabled = mood != Mood.OFFLINE && mood != Mood.BLOCKED, onChange = onToggle)
                switch(both, state.requireBothEarbuds, onChange = onRequireBoth)
                link(filters, filtersText, onClick = onFilters)
            }
        }
        if (gestures.isEmpty()) {
            Statement(stringResource(R.string.gest_first), stringResource(R.string.gest_first_text), Modifier.padding(vertical = 30.dp), size = 30)
        } else {
            SubHead(stringResource(R.string.gest_yours))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                gestures.forEach { gesture ->
                    GestureCard(
                        gesture, model, isHit = gesture.id == hit?.id, isDim, canImprove = mood == Mood.LISTENING,
                        onPlay = { motion.play(gesture.templates.firstOrNull().orEmpty()) }, onImprove = { onImprove(gesture) }, onEdit = { onEdit(gesture) }, onDelete = { onDelete(gesture) },
                    )
                }
            }
        }
    }
}

/** Two centred lines that speak up when they change. */
@Composable
internal fun Status(title: String, text: String, size: Int = 24, height: Int = 58) {
    Box(Modifier.fillMaxWidth().heightIn(min = height.dp).padding(bottom = 14.dp).semantics { liveRegion = LiveRegionMode.Polite }) { Statement(title, text, size = size) }
}

@Composable
private fun GestureCard(
    gesture: HeadGesture, model: BudsModel, isHit: Boolean, isDim: Boolean, canImprove: Boolean,
    onPlay: () -> Unit, onImprove: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val still = LocalReduceMotion.current
    val fill by animateColorAsState(if (isHit) scheme.primaryContainer else cardColor, MaterialTheme.motionScheme.fastEffectsSpec(), label = "gesture")
    val bump = remember { Animatable(1f) }
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    LaunchedEffect(isHit) {
        if (isHit && !still) {
            bump.snapTo(.96f)
            bump.animateTo(1f, spec)
        }
    }
    Column(
        Modifier.fillMaxWidth().graphicsLayer {
            scaleX = bump.value
            scaleY = bump.value
            alpha = if (isDim || !gesture.enabled) .6f else 1f
        }.clip(RoundedCornerShape(28.dp)).background(fill).padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(gesture.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!gesture.enabled) Text(stringResource(R.string.gest_turned_off), style = SMALL, color = scheme.onSurfaceVariant)
            }
            BarButton(Icons.Rounded.PlayArrow, stringResource(R.string.gest_play, gesture.name), onPlay)
            BarButton(Icons.Rounded.Tune, stringResource(R.string.gest_improve, gesture.name), onImprove, enabled = canImprove)
            BarButton(Icons.Rounded.Edit, stringResource(R.string.edit_named, gesture.name), onEdit)
            BarButton(Icons.Rounded.Delete, stringResource(R.string.gest_delete, gesture.name), onDelete)
        }
        FlowChips(gesture.actions.chips(model), Modifier.padding(end = 10.dp, top = 4.dp))
    }
}

@Composable
internal fun DeleteDialog(name: String, onClose: () -> Unit, onDelete: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    BudzyDialog(
        onClose, stringResource(R.string.gest_del_title, name), stringResource(R.string.gest_del_text),
        art = { IconBlob(RadialShape.Cookie4, 76.dp, scheme.errorContainer, Icons.Rounded.Delete, scheme.onErrorContainer) },
    ) {
        Btn(stringResource(R.string.gest_keep_it), onClose, kind = ButtonKind.TEXT)
        Btn(stringResource(R.string.delete), onDelete, kind = ButtonKind.DANGER)
    }
}
