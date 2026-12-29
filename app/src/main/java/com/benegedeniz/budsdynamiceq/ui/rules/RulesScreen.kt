@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.rules

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.EqRule
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.rules.RulesEngine
import com.benegedeniz.budsdynamiceq.ui.flow.Handle
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.home.springClickable
import com.benegedeniz.budsdynamiceq.ui.kit.BarButton
import com.benegedeniz.budsdynamiceq.ui.kit.Btn
import com.benegedeniz.budsdynamiceq.ui.kit.BudzySheet
import com.benegedeniz.budsdynamiceq.ui.kit.BudzySwitch
import com.benegedeniz.budsdynamiceq.ui.kit.Card
import com.benegedeniz.budsdynamiceq.ui.kit.CardText
import com.benegedeniz.budsdynamiceq.ui.kit.CardTitle
import com.benegedeniz.budsdynamiceq.ui.kit.FullScreen
import com.benegedeniz.budsdynamiceq.ui.kit.IconBlob
import com.benegedeniz.budsdynamiceq.ui.kit.LocalNotices
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.SMALL
import com.benegedeniz.budsdynamiceq.ui.kit.SortColumn
import com.benegedeniz.budsdynamiceq.ui.kit.Statement
import com.benegedeniz.budsdynamiceq.ui.kit.SubHead
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.cardColor
import com.benegedeniz.budsdynamiceq.ui.state.RulesUiState

private enum class RulesSheet { ABOUT, PRESET, NOISE }

@Composable
fun RulesScreen(viewModel: RulesViewModel, onOpenSearch: () -> Unit = {}, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()
    val notices = LocalNotices.current
    val deleted = stringResource(R.string.rules_deleted)
    val undo = stringResource(R.string.undo)
    var sheet by remember { mutableStateOf<RulesSheet?>(null) }

    RulesContent(
        state,
        onOrder = viewModel::updateRulesOrder, onToggle = viewModel::toggleRule,
        onEdit = {
            viewModel.editingRule = it
            viewModel.isEditScreenOpen = true
        },
        onNew = {
            viewModel.editingRule = null
            viewModel.isEditScreenOpen = true
        },
        onAbout = { sheet = RulesSheet.ABOUT }, onPreset = { sheet = RulesSheet.PRESET }, onNoise = { sheet = RulesSheet.NOISE },
        onSearch = onOpenSearch, modifier = modifier,
    )

    if (viewModel.isEditScreenOpen || viewModel.editingRule != null) {
        val rule = viewModel.editingRule
        val close = {
            viewModel.isEditScreenOpen = false
            viewModel.editingRule = null
        }
        FullScreen(close) {
            RuleEditor(
                rule, state.currentMetadata, state.recentHistory, state.effectiveModel, onClose = close,
                onSave = { keyword, preset, noise ->
                    if (rule != null) viewModel.updateRule(rule.copy(keyword = keyword, preset = preset, noiseControl = noise)) else viewModel.addRule(keyword, preset, noise)
                    close()
                },
                onDelete = {
                    close()
                    rule?.let {
                        viewModel.deleteRule(it.id)
                        notices?.show(deleted, undo) { viewModel.restoreRule(it) }
                    }
                },
            )
        }
    }

    val model = state.effectiveModel
    when (sheet) {
        RulesSheet.ABOUT -> BudzySheet(
            { sheet = null }, stringResource(R.string.rules_how), stringResource(R.string.rules_how_text),
            buttons = { s -> WideBtn(stringResource(R.string.got_it), { s.close() }) },
        ) { AboutRules() }
        RulesSheet.PRESET -> PickSheet(
            R.string.equalizer, presetsFor(model).filter { it != EqPreset.DEFAULT }.map { it to it.displayNameRes }, state.manualPreset, viewModel::setManualPreset,
        ) { sheet = null }
        RulesSheet.NOISE -> PickSheet(
            R.string.noise_control, modesFor(model).filter { it != NoiseControlMode.DEFAULT }.map { it to it.displayNameRes }, state.manualNoiseControl, viewModel::setManualNoiseControl,
        ) { sheet = null }
        null -> {}
    }
}

@Composable
private fun <T> PickSheet(title: Int, options: List<Pair<T, Int>>, selected: T?, onPick: (T) -> Unit, onClose: () -> Unit) {
    val named = mutableListOf<Pair<T, String>>()
    for ((option, name) in options) named += option to stringResource(name)
    BudzySheet(onClose, stringResource(title), stringResource(R.string.rules_otherwise)) { sheet ->
        Rows { named.forEach { (option, name) -> radio(name, option == selected) { sheet.close { onPick(option) } } } }
    }
}

@Composable
fun AboutRules() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("jazz" to R.string.rules_how_1, "title: Hello artist: Adele" to R.string.rules_how_2).forEach { (keyword, text) ->
            Card {
                CardTitle(keyword)
                CardText(stringResource(text))
            }
        }
    }
}

@Composable
fun RulesContent(
    state: RulesUiState, onOrder: (List<EqRule>) -> Unit, onToggle: (EqRule, Boolean) -> Unit, onEdit: (EqRule) -> Unit, onNew: () -> Unit,
    onAbout: () -> Unit, onPreset: () -> Unit, onNoise: () -> Unit, onSearch: () -> Unit, modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    // Saving takes a moment; until then the new order is shown from here.
    var rules by remember(state.rules) { mutableStateOf(state.rules) }
    val song = state.currentMetadata?.takeIf { !it.title.isNullOrBlank() || !it.artist.isNullOrBlank() }
    val hit = remember(rules, song) { RulesEngine().evaluate(song, rules) }

    Page(
        stringResource(R.string.tab_rules), modifier, hasNavBar = true, onSearch = onSearch, scroll = scroll,
        actions = { BarButton(Icons.Rounded.Info, stringResource(R.string.rules_about), onAbout) },
    ) {
        NowPlaying(song?.title, song?.artist, song != null, hit)
        if (rules.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = 34.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Statement(stringResource(R.string.rules_first_title), stringResource(R.string.rules_first_text), size = 30)
                Btn(stringResource(if (song != null) R.string.rules_use_song else R.string.rules_add), onNew, Modifier.padding(top = 18.dp))
            }
        } else {
            SubHead(stringResource(R.string.rules_first_wins))
            SortColumn(rules, { it.id }, { rules = it; onOrder(it) }, scroll) { rule, handle, isHeld ->
                RuleRow(rule, rule.id == hit?.id, handle, isHeld, { onEdit(rule) }) { onToggle(rule, it) }
            }
        }
        SubHead(stringResource(R.string.rules_otherwise))
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Fallback(R.string.equalizer, state.manualPreset?.displayNameRes ?: R.string.eq_ignore, state.isConnected, true, Modifier.weight(1f), onPreset)
            if (state.effectiveModel.hasNoiseControl) Fallback(R.string.noise_control, state.manualNoiseControl?.displayNameRes ?: R.string.nc_ignore, state.isConnected, false, Modifier.weight(1f), onNoise)
        }
    }
}

/** What a rule sets, leaving out the parts it does not touch. */
@Composable
private fun EqRule.summary(): String {
    val parts = mutableListOf<String>()
    if (preset != EqPreset.IGNORE && preset != EqPreset.DEFAULT) parts += stringResource(preset.displayNameRes)
    if (noiseControl != NoiseControlMode.IGNORE && noiseControl != NoiseControlMode.DEFAULT) parts += stringResource(noiseControl.displayNameRes)
    return if (parts.isEmpty()) stringResource(R.string.rules_changes_nothing) else parts.joinToString(", ")
}

@Composable
private fun NowPlaying(title: String?, artist: String?, isPlaying: Boolean, hit: EqRule?) {
    val scheme = MaterialTheme.colorScheme
    Card(Modifier.clip(RoundedCornerShape(36.dp, 36.dp, 28.dp, 28.dp)), scheme.primaryContainer, scheme.onPrimaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBlob(if (isPlaying) RadialShape.Cookie9 else RadialShape.Circle, 60.dp, scheme.primary, if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicOff, scheme.onPrimary)
            Column(Modifier.weight(1f)) {
                Text(
                    if (isPlaying) title ?: stringResource(R.string.unknown_title) else stringResource(R.string.rules_nothing_playing),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (isPlaying) artist ?: stringResource(R.string.unknown_artist) else stringResource(R.string.rules_nothing_playing_text),
                    style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (isPlaying) Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(if (hit != null) Icons.Rounded.DoneAll else Icons.Rounded.Remove, null)
            Text(
                if (hit != null) stringResource(R.string.rules_matched, hit.keyword, hit.summary()) else stringResource(R.string.rules_no_match),
                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun RuleRow(rule: EqRule, isHit: Boolean, handle: Modifier, isHeld: Boolean, onEdit: () -> Unit, onToggle: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val lift by animateFloatAsState(if (isHeld) 1f else 0f, motion.fastSpatialSpec(), label = "lift")
    val fill by animateColorAsState(if (isHit) scheme.primaryContainer else cardColor, motion.fastEffectsSpec(), label = "rule")
    val ink = if (isHit) scheme.onPrimaryContainer else scheme.onSurface
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier.fillMaxWidth()
            .graphicsLayer {
                scaleX = 1f + .02f * lift
                scaleY = scaleX
                shadowElevation = 14.dp.toPx() * lift.coerceAtLeast(0f)
                this.shape = shape
                clip = true
            }
            .background(fill).heightIn(min = 76.dp).padding(start = 6.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Handle(stringResource(R.string.step_move, rule.keyword), handle)
        Column(
            Modifier.weight(1f).springClickable(16.dp, onClick = onEdit).heightIn(min = 60.dp).padding(vertical = 8.dp, horizontal = 4.dp).graphicsLayer { alpha = if (rule.enabled) 1f else .5f },
            verticalArrangement = Arrangement.Center,
        ) {
            Text(rule.keyword, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(rule.summary(), style = SMALL, color = if (isHit) ink else scheme.onSurfaceVariant)
        }
        val name = stringResource(R.string.rule_switch, rule.keyword)
        BudzySwitch(rule.enabled, onToggle, modifier = Modifier.padding(start = 10.dp).semantics { contentDescription = name })
    }
}

@Composable
private fun Fallback(title: Int, value: Int, enabled: Boolean, isLeft: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = if (isLeft) RoundedCornerShape(40.dp, 14.dp, 14.dp, 40.dp) else RoundedCornerShape(14.dp, 40.dp, 40.dp, 14.dp)
    Box(modifier.fillMaxHeight().clip(shape)) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight().springClickable(14.dp, enabled = enabled, onClick = onClick).background(cardColor).heightIn(min = 84.dp)
                .padding(horizontal = 24.dp, vertical = 12.dp).graphicsLayer { alpha = if (enabled) 1f else .5f },
            verticalArrangement = Arrangement.Center,
        ) {
            Text(stringResource(title), style = SMALL, color = scheme.onSurfaceVariant)
            Text(stringResource(value), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onSurface)
        }
    }
}
