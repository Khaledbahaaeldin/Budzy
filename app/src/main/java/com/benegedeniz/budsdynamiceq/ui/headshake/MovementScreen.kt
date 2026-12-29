package com.benegedeniz.budsdynamiceq.ui.headshake

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.data.model.HeadGesture
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.kit.BarButton
import com.benegedeniz.budsdynamiceq.ui.kit.BudzySwitch
import com.benegedeniz.budsdynamiceq.ui.kit.Card
import com.benegedeniz.budsdynamiceq.ui.kit.CardTitle
import com.benegedeniz.budsdynamiceq.ui.kit.IconBlob
import com.benegedeniz.budsdynamiceq.ui.kit.Lead
import com.benegedeniz.budsdynamiceq.ui.kit.LocalNotices
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.SMALL
import com.benegedeniz.budsdynamiceq.ui.kit.Statement
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.rememberClock
import com.benegedeniz.budsdynamiceq.ui.state.HeadShakeUiState

@Composable
fun MovementScreen(viewModel: HeadShakeViewModel, state: HeadShakeUiState, onBack: () -> Unit) {
    val prefs = LocalContext.current.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE)
    var showsIntro by remember { mutableStateOf(!prefs.getBoolean("has_seen_mc_intro", false)) }
    val notices = LocalNotices.current
    val deleted = stringResource(R.string.moves_deleted)
    val undo = stringResource(R.string.undo)
    MovementContent(
        state.gestures.filter { it.isNoiseProfile }, canRecord = state.isConnected && !state.spatialAudioConflict && !state.doubleTapEdgeConflict,
        onToggle = viewModel::toggleGesture,
        onDelete = {
            viewModel.deleteGesture(it.id)
            notices?.show(deleted, undo) { viewModel.restoreGesture(it) }
        },
        onRecord = viewModel::startNewNoiseProfileSetup, onAbout = { showsIntro = true }, onBack = onBack,
    )
    if (showsIntro) MovementIntro {
        prefs.edit().putBoolean("has_seen_mc_intro", true).apply()
        showsIntro = false
    }
}

@Composable
fun MovementContent(filters: List<HeadGesture>, canRecord: Boolean, onToggle: (HeadGesture, Boolean) -> Unit, onDelete: (HeadGesture) -> Unit, onRecord: () -> Unit, onAbout: () -> Unit, onBack: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Page(
        stringResource(R.string.movement_cancelling), onBack = onBack,
        actions = { BarButton(Icons.Rounded.Info, stringResource(R.string.moves_about), onAbout) },
        foot = { WideBtn(stringResource(R.string.moves_record), onRecord, enabled = canRecord) },
    ) {
        if (filters.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
                IconBlob(RadialShape.Bloom, 200.dp, scheme.secondaryContainer, Icons.AutoMirrored.Rounded.DirectionsWalk, scheme.onSecondaryContainer)
                Statement(stringResource(R.string.moves_none), stringResource(R.string.moves_none_text), size = 30)
            }
        } else {
            Lead(stringResource(R.string.moves_lead))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { filters.forEach { FilterCard(it, { on -> onToggle(it, on) }) { onDelete(it) } } }
        }
        if (!canRecord) Text(stringResource(R.string.gest_offline_text), style = SMALL, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, top = 12.dp))
    }
}

private const val WAVE = 40

@Composable
private fun FilterCard(filter: HeadGesture, onToggle: (Boolean) -> Unit, onDelete: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val color = if (filter.enabled) scheme.primary else scheme.outlineVariant
    // The recorded rhythm, running past like a tape. Its ends are eased together so the loop has no jump.
    val swing = remember(filter.id) {
        val raw = swingOf(filter.templates.take(8).filterIndexed { i, _ -> i % 2 == 0 }.flatten(), WAVE * 2)
        FloatArray(raw.size) { i -> if (i < 8) raw[i] * (i / 8f) + raw[raw.size - 8 + i] * (1 - i / 8f) else raw[i] }.copyOf(raw.size - 8)
    }
    val clock = rememberClock(filter.enabled)
    val window = remember { FloatArray(WAVE) }
    val path = remember { Path() }
    Card(padding = 0.dp) {
        Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                CardTitle(filter.name)
                Text(stringResource(if (filter.enabled) R.string.moves_on else R.string.gest_turned_off), style = SMALL, color = scheme.onSurfaceVariant)
            }
            BarButton(Icons.Rounded.Delete, stringResource(R.string.gest_delete, filter.name), onDelete, tint = scheme.onSurfaceVariant)
            BudzySwitch(filter.enabled, onToggle, modifier = Modifier.semantics { contentDescription = filter.name })
        }
        Canvas(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp).height(52.dp)) {
            val at = clock.value * 9f
            for (i in window.indices) {
                val p = at + i
                val k = p.toInt()
                val a = swing[k % swing.size]
                window[i] = a + (swing[(k + 1) % swing.size] - a) * (p - k)
            }
            drawWave(window, path, color, 4.dp.toPx())
        }
    }
}
