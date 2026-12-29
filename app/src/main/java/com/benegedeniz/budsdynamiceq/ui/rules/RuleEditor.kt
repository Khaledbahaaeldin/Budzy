package com.benegedeniz.budsdynamiceq.ui.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.EqRule
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.media.GenreFetchState
import com.benegedeniz.budsdynamiceq.media.SongMetadata
import com.benegedeniz.budsdynamiceq.rules.RulesEngine
import com.benegedeniz.budsdynamiceq.ui.kit.BarButton
import com.benegedeniz.budsdynamiceq.ui.kit.Card
import com.benegedeniz.budsdynamiceq.ui.kit.Chip
import com.benegedeniz.budsdynamiceq.ui.kit.Choice
import com.benegedeniz.budsdynamiceq.ui.kit.ChoiceGrid
import com.benegedeniz.budsdynamiceq.ui.kit.NameField
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.SMALL
import com.benegedeniz.budsdynamiceq.ui.kit.SubHead
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn

internal fun presetsFor(model: BudsModel) = EqPreset.entries.filter { !it.isCustom || model.supportsCustomEqualizer }

internal fun modesFor(model: BudsModel) = NoiseControlMode.entries.filter { model.supports(it) }

/** The places a rule can look, written the way the rules engine reads them. */
internal enum class SongPart(val tag: String) { TITLE("title"), ARTIST("artist"), GENRE("genre") }

private val TAGS = Regex("(title|artist|genre):\\s*(.*?)(?=\\s+(?:title|artist|genre):|$)", RegexOption.IGNORE_CASE)

internal fun partsOf(keyword: String): Map<SongPart, String> =
    TAGS.findAll(keyword).associate { m -> SongPart.valueOf(m.groupValues[1].uppercase()) to m.groupValues[2].trim() }

internal fun keywordOf(parts: Map<SongPart, String>) = SongPart.entries.mapNotNull { part -> parts[part]?.takeIf { it.isNotBlank() }?.let { "${part.tag}: $it" } }.joinToString(" ")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RuleEditor(
    rule: EqRule?, song: SongMetadata?, history: List<SongMetadata>, model: BudsModel,
    onClose: () -> Unit, onSave: (String, EqPreset, NoiseControlMode) -> Unit, onDelete: () -> Unit,
) {
    var keyword by rememberSaveable { mutableStateOf(rule?.keyword.orEmpty()) }
    var preset by rememberSaveable { mutableStateOf(rule?.preset ?: EqPreset.IGNORE) }
    var noise by rememberSaveable { mutableStateOf(rule?.noiseControl ?: NoiseControlMode.IGNORE) }
    val parts = remember(keyword) { partsOf(keyword) }
    val scheme = MaterialTheme.colorScheme

    Page(
        stringResource(if (rule == null) R.string.rule_new else R.string.rule_edit), onClose = onClose,
        actions = { if (rule != null) BarButton(Icons.Rounded.Delete, stringResource(R.string.rule_delete), onDelete) },
        foot = { WideBtn(stringResource(R.string.save_rule), { onSave(keyword.trim(), preset, noise) }, enabled = keyword.isNotBlank()) },
    ) {
        val known = listOf(SongPart.TITLE to song?.title, SongPart.ARTIST to song?.artist, SongPart.GENRE to song?.genre).filter { !it.second.isNullOrBlank() }
        if (known.isNotEmpty()) {
            Card(container = scheme.primaryContainer, content = scheme.onPrimaryContainer) {
                Text(stringResource(R.string.rule_tap_parts), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    known.forEach { (part, value) ->
                        val icon = when (part) {
                            SongPart.TITLE -> Icons.Rounded.MusicNote
                            SongPart.ARTIST -> Icons.Rounded.Person
                            SongPart.GENRE -> Icons.Rounded.Category
                        }
                        val isOn = parts[part].equals(value, ignoreCase = true)
                        Chip(value!!, isOn, icon) { keyword = keywordOf(if (isOn) parts - part else parts + (part to value)) }
                    }
                    if (song?.genreFetchState == GenreFetchState.LOADING) Chip(stringResource(R.string.rule_finding_genre), icon = Icons.Rounded.HourglassTop)
                }
            }
        }

        SubHead(stringResource(R.string.rule_looks_for))
        NameField(
            keyword, { keyword = it }, hint = stringResource(R.string.rule_hint),
            helper = if (song == null || keyword.isBlank()) null else ({
                val isMatch = remember(keyword, song) { RulesEngine().evaluate(song, listOf(EqRule(keyword = keyword, preset = EqPreset.DEFAULT, priority = 0))) != null }
                Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val ink = if (isMatch) scheme.primary else scheme.onSurfaceVariant
                    Icon(if (isMatch) Icons.Rounded.CheckCircle else Icons.Rounded.DoNotDisturbOn, null, Modifier.size(20.dp), tint = ink)
                    Text(stringResource(if (isMatch) R.string.rule_matches else R.string.rule_no_match), style = SMALL, color = ink)
                }
            }),
        )

        SubHead(stringResource(R.string.equalizer))
        val presets = presetsFor(model)
        ChoiceGrid(presets.map { Choice(stringResource(it.displayNameRes)) }, presets.indexOf(preset), { preset = presets[it] })

        if (model.hasNoiseControl) {
            SubHead(stringResource(R.string.noise_control))
            val modes = modesFor(model)
            ChoiceGrid(modes.map { Choice(stringResource(it.displayNameRes)) }, modes.indexOf(noise), { noise = modes[it] })
        }

        val played = history.filter { !it.title.isNullOrBlank() || !it.artist.isNullOrBlank() }
        if (played.isNotEmpty()) {
            SubHead(stringResource(R.string.rule_recent))
            val noTitle = stringResource(R.string.unknown_title)
            Rows {
                played.forEach { past ->
                    link(past.title ?: noTitle, past.artist, Icons.Rounded.History, Icons.Rounded.Add) {
                        keyword = keywordOf(listOf(SongPart.TITLE to past.title, SongPart.ARTIST to past.artist).filter { !it.second.isNullOrBlank() }.associate { it.first to it.second!! })
                    }
                }
            }
        }
    }
}
