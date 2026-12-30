@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.sound

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hearing
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.HearIdState
import com.benegedeniz.budsdynamiceq.data.model.CustomEqualizer
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.ui.kit.Choice
import com.benegedeniz.budsdynamiceq.ui.kit.ChoiceGrid
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.SMALL
import com.benegedeniz.budsdynamiceq.ui.kit.display
import com.benegedeniz.budsdynamiceq.ui.rules.RulesViewModel
import kotlinx.coroutines.delay

private val CUSTOM = listOf(EqPreset.CUSTOM_1, EqPreset.CUSTOM_2, EqPreset.CUSTOM_3)

@Composable
fun EqualizerScreen(viewModel: RulesViewModel, onBack: () -> Unit, onHearIdPage: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler { onBack() }
    val state by viewModel.uiState.collectAsState()
    val custom1 by viewModel.customEqBands1.collectAsState()
    val custom2 by viewModel.customEqBands2.collectAsState()
    val custom3 by viewModel.customEqBands3.collectAsState()
    val byRule = state.lastMatchedRule?.preset?.takeIf { it != EqPreset.DEFAULT && it != EqPreset.IGNORE }
    EqualizerContent(
        preset = byRule ?: state.manualPreset ?: EqPreset.NORMAL,
        custom = listOf(custom1, custom2, custom3),
        canShape = state.effectiveModel.supportsCustomEqualizer,
        isConnected = state.isConnected,
        isByRule = byRule != null,
        onPreset = viewModel::setManualPreset,
        onBands = viewModel::setCustomEqBands,
        onBack = onBack,
        modifier = modifier,
        model = state.effectiveModel,
        isHearIdOn = state.isHearIdOn,
        hearId = state.hearId,
        onHearId = viewModel::setHearId,
        onHearIdPage = onHearIdPage,
    )
}

@Composable
fun EqualizerContent(
    preset: EqPreset, custom: List<List<Int>>, canShape: Boolean, isConnected: Boolean, isByRule: Boolean,
    onPreset: (EqPreset) -> Unit, onBands: (EqPreset, List<Int>) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier,
    model: BudsModel = BudsModel.UNKNOWN, isHearIdOn: Boolean = false,
    hearId: HearIdState? = null, onHearId: (Boolean) -> Unit = {}, onHearIdPage: () -> Unit = {},
) {
    val isSoundcore = model.brand == BudsBrand.SOUNDCORE
    val slot = CUSTOM.indexOf(preset)
    val saved = if (slot >= 0) CustomEqualizer.clamp(custom[slot]) else CustomEqualizer.previewBands(preset, CustomEqualizer.FLAT, model)
    val editable = slot >= 0 && canShape && isConnected
    // What the finger has drawn but the earbuds have not stored yet.
    var draft by remember(preset) { mutableStateOf<List<Int>?>(null) }
    val bands = draft ?: saved
    LaunchedEffect(draft) {
        val drawn = draft ?: return@LaunchedEffect
        delay(250)
        onBands(preset, drawn)
    }
    val presets = remember(model, canShape) {
        if (isSoundcore) EqPreset.entries.filter { it.isFor(model) && it != EqPreset.DEFAULT && it != EqPreset.IGNORE }
        else CustomEqualizer.WEARABLE_PRESETS + if (canShape) CUSTOM else emptyList()
    }
    val labels = CustomEqualizer.labels(model)
    val scheme = MaterialTheme.colorScheme

    Page(stringResource(R.string.equalizer), modifier, onBack = onBack) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(scheme.tertiaryContainer).padding(top = 22.dp, bottom = 16.dp)
                .alpha(if (isConnected) 1f else .5f),
        ) {
            Text(stringResource(preset.displayNameRes), style = display(38), color = scheme.onTertiaryContainer, modifier = Modifier.padding(horizontal = 24.dp))
            key(labels) {
                val names = labels.map { stringResource(R.string.eq_band, it) }
                GainCurve(bands, labels, names, editable, scheme.onTertiaryContainer, scheme.tertiaryContainer) { band, gain ->
                    draft = bands.toMutableList().also { it[band] = gain }
                }
            }
        }
        if (hearId != null) {
            val name = stringResource(R.string.hear_id)
            val about = stringResource(
                when (hearId) {
                    HearIdState.GENRE -> R.string.hear_id_genre_name
                    HearIdState.NONE -> R.string.hear_id_no_profile
                    HearIdState.READY -> R.string.hear_id_row
                }
            )
            val canSwitch = isConnected && (isHearIdOn || hearId == HearIdState.READY)
            Rows(Modifier.padding(top = 12.dp)) { linkSwitch(name, isHearIdOn, about, Icons.Rounded.Hearing, canSwitch, onHearId, onHearIdPage) }
        } else if (isHearIdOn) Text(
            stringResource(R.string.eq_hear_id), style = SMALL, color = scheme.onSecondaryContainer,
            modifier = Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(scheme.secondaryContainer).padding(horizontal = 18.dp, vertical = 14.dp),
        )
        ChoiceGrid(
            presets.map { Choice(stringResource(it.displayNameRes)) }, presets.indexOf(preset), { onPreset(presets[it]) },
            Modifier.padding(top = 16.dp), enabled = isConnected && !isByRule,
        )
        Text(
            stringResource(
                when {
                    isByRule -> R.string.eq_rule_hint
                    hearId != null && isHearIdOn -> R.string.hear_id_preset
                    editable -> R.string.eq_drag_hint
                    canShape -> R.string.eq_pick_custom_hint
                    isSoundcore -> R.string.eq_stored_hint
                    else -> R.string.eq_preset_hint
                }
            ),
            style = SMALL, color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp, vertical = 16.dp),
        )
    }
}
