package com.benegedeniz.budsdynamiceq.ui.settings

import android.content.Context
import android.graphics.drawable.Drawable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.ui.flow.AppIcon
import com.benegedeniz.budsdynamiceq.ui.flow.Loading
import com.benegedeniz.budsdynamiceq.ui.flow.Nothing
import com.benegedeniz.budsdynamiceq.ui.kit.BudzySheet
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.PlacedRow
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.SearchField
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.util.MediaAppHelper
import com.benegedeniz.budsdynamiceq.util.UpdateChecker.UpdateStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** Each language in its own name. */
internal val languages = listOf("en" to "English", "tr" to "Türkçe", "az" to "Azərbaycanca", "ru" to "Русский")

@Composable
fun LanguageSheet(selected: String, onClose: () -> Unit, onPick: (String) -> Unit) {
    BudzySheet(onClose, stringResource(R.string.language)) { sheet ->
        LanguageList(selected) { code -> if (code == selected) sheet.close() else sheet.close { onPick(code) } }
    }
}

@Composable
fun ColumnScope.LanguageList(selected: String, onPick: (String) -> Unit) {
    val system = stringResource(R.string.system_default)
    val mine = LocalContext.current.resources.configuration.locales[0]
    Rows(Modifier.selectableGroup()) {
        radio(system, selected == "system") { onPick("system") }
        languages.forEach { (code, name) ->
            val here = Locale.forLanguageTag(code).getDisplayLanguage(mine).replaceFirstChar { it.titlecase(mine) }
            radio(name, selected == code, here.takeIf { !it.equals(name, true) }) { onPick(code) }
        }
    }
}

class Player(val packageName: String, val name: String, val icon: Drawable?)

private suspend fun loadPlayers(context: Context) = withContext(Dispatchers.IO) {
    MediaAppHelper.getInstalledMediaApps(context).map { Player(it.packageName, it.name, runCatching { context.packageManager.getApplicationIcon(it.packageName) }.getOrNull()) }
}

@Composable
fun IgnoredSheet(saved: Set<String>, onClose: () -> Unit, onSave: (Set<String>) -> Unit) {
    val context = LocalContext.current
    val players by produceState<List<Player>?>(null) { value = loadPlayers(context) }
    var ignored by remember { mutableStateOf(saved) }
    val all = players.orEmpty().map { it.packageName }.toSet()
    val hasAll = all.isNotEmpty() && ignored.containsAll(all)
    BudzySheet(
        onClose, stringResource(R.string.ignored_media_players), stringResource(R.string.ign_text), scrolls = false,
        buttons = { sheet ->
            WideBtn(stringResource(if (hasAll) R.string.ign_no_one else R.string.ign_all), { ignored = if (hasAll) emptySet() else all }, ButtonKind.NEUTRAL, enabled = all.isNotEmpty())
            WideBtn(if (ignored.isEmpty()) stringResource(R.string.ign_save_none) else stringResource(R.string.ign_save, ignored.size), { sheet.close { onSave(ignored) } })
        },
    ) { PlayerList(players, ignored) { ignored = it } }
}

@Composable
fun ColumnScope.PlayerList(players: List<Player>?, ignored: Set<String>, onIgnored: (Set<String>) -> Unit) {
    var query by remember { mutableStateOf("") }
    SearchField(query, { query = it }, stringResource(R.string.ign_search), Modifier.padding(bottom = 12.dp))
    if (players == null) return Loading()
    val shown = players.filter { it.name.contains(query.trim(), true) }
    if (shown.isEmpty()) return Nothing(R.string.ign_nothing)
    LazyColumn(Modifier.fillMaxWidth().weight(1f, false), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        itemsIndexed(shown, key = { _, player -> player.packageName }) { i, player ->
            PlacedRow(i, shown.lastIndex) {
                switch(player.name, player.packageName in ignored, lead = { AppIcon(player.icon) }) { onIgnored(if (it) ignored + player.packageName else ignored - player.packageName) }
            }
        }
    }
}

@Composable
fun UpdateSheet(version: String, update: UpdateStatus.Available, onClose: () -> Unit) {
    val links = LocalUriHandler.current
    BudzySheet(
        onClose, stringResource(R.string.upd_title), stringResource(R.string.upd_versions, version, update.latestVersion),
        buttons = { sheet ->
            WideBtn(stringResource(R.string.upd_later), { sheet.close() }, ButtonKind.NEUTRAL)
            WideBtn(stringResource(R.string.upd_get), { sheet.close { runCatching { links.openUri(update.downloadUrl) } } })
        },
    ) { Changes(update.notes) }
}

@Composable
fun ColumnScope.Changes(notes: String) {
    val changes = remember(notes) { changesIn(notes) }
    if (changes.isEmpty()) {
        Text(stringResource(R.string.upd_no_notes), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp))
    } else Rows { changes.forEach { info(it) } }
}

private val markup = Regex("""^\s*(?:[-*+]|\d+\.)\s+|\*\*|__|`|\[([^\]]*)]\([^)]*\)""")

/** The lines of a GitHub release that name a change, without headings and Markdown signs. */
internal fun changesIn(notes: String) = notes.lines().filterNot { it.trimStart().startsWith("#") }
    .map { line -> line.replace(markup) { it.groupValues[1] }.trim() }.filter { it.isNotEmpty() }
