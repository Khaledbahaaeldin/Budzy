package com.benegedeniz.budsdynamiceq.ui.flow

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.GestureAction
import com.benegedeniz.budsdynamiceq.data.model.GestureAction.*
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.kit.BudzySheet
import com.benegedeniz.budsdynamiceq.ui.kit.MorphShape
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.SearchField
import com.benegedeniz.budsdynamiceq.ui.kit.SubHead
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Every action this model can do, in the groups the sheet shows. */
internal fun actionGroups(model: BudsModel, forbidden: List<GestureAction> = emptyList()): List<Pair<Int, List<GestureAction>>> = listOf(
    R.string.action_group_media to listOf(PLAY_PAUSE, PLAY, PAUSE, NEXT_TRACK, PREVIOUS_TRACK, MODIFY_VOLUME_INCREASE, MODIFY_VOLUME_DECREASE, SET_VOLUME, ANNOUNCE_TRACK),
    R.string.action_group_noise_controls to if (!model.hasNoiseControl) emptyList() else listOfNotNull(
        NC_TOGGLE, NC_ACTIVE, NC_TRANSPARENT.takeIf { model.supportsTransparencyNC }, NC_ADAPTIVE.takeIf { model.supportsAdaptiveNC }, NC_OFF,
    ),
    R.string.action_group_system to listOf(ACCEPT_CALL, REJECT_CALL, VOICE_ASSISTANT, READ_NOTIFICATIONS, LAUNCH_APP, SPEAK_TEXT),
    R.string.action_group_other to listOfNotNull(FIT_TEST.takeIf { model.supportsFitTest }, NO_ACTION),
).map { (title, actions) -> title to actions.filter { it !in forbidden } }.filter { it.second.isNotEmpty() }

/** [fitTestAlone] says the fit test may only be the single step, and [hasSteps] that there is already another one. */
@Composable
fun ActionSheet(model: BudsModel, hasSteps: Boolean, fitTestAlone: Boolean, forbidden: List<GestureAction> = emptyList(), onPick: (GestureAction) -> Unit, onClose: () -> Unit) {
    BudzySheet(onClose, stringResource(R.string.actions_title)) { sheet ->
        ActionList(model, hasSteps, fitTestAlone, forbidden) { action -> sheet.close { onPick(action) } }
    }
}

@Composable
fun ColumnScope.ActionList(model: BudsModel, hasSteps: Boolean, fitTestAlone: Boolean, forbidden: List<GestureAction>, onPick: (GestureAction) -> Unit) {
    var query by remember { mutableStateOf("") }
    SearchField(query, { query = it }, stringResource(R.string.search_actions))
    var isEmpty = true
    for ((group, actions) in actionGroups(model, forbidden)) {
        val title = stringResource(group)
        val shown = mutableListOf<Pair<GestureAction, String>>()
        for (action in actions) {
            val name = stringResource(action.label(model))
            if (query.isBlank() || name.contains(query.trim(), true) || title.contains(query.trim(), true)) shown += action to name
        }
        if (shown.isEmpty()) continue
        isEmpty = false
        val alone = stringResource(R.string.action_fit_only)
        SubHead(title)
        Rows {
            shown.forEach { (action, name) ->
                val isLone = action == FIT_TEST && fitTestAlone
                link(name, if (isLone) alone else null, action.icon, end = null, enabled = !(isLone && hasSteps)) { onPick(action) }
            }
        }
    }
    if (isEmpty) Nothing(R.string.no_actions_found)
}

class AppEntry(val name: String, val packageName: String, val icon: Drawable?)

private suspend fun loadApps(context: Context): List<AppEntry> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0).mapNotNull { info ->
        val name = info.loadLabel(pm).toString()
        if (name.isBlank()) null else AppEntry(name, info.activityInfo.packageName, info.loadIcon(pm))
    }.distinctBy { it.packageName }.sortedBy { it.name.lowercase() }
}

/** Null while the list is being read. */
@Composable
fun rememberApps(): List<AppEntry>? {
    val context = LocalContext.current
    val apps by produceState<List<AppEntry>?>(null) { value = loadApps(context) }
    return apps
}

@Composable
fun AppSheet(onPick: (packageName: String, name: String) -> Unit, onClose: () -> Unit) {
    val apps = rememberApps()
    BudzySheet(onClose, stringResource(R.string.apps_title), scrolls = false) { sheet ->
        AppList(apps) { app -> sheet.close { onPick(app.packageName, app.name) } }
    }
}

@Composable
fun ColumnScope.AppList(apps: List<AppEntry>?, onPick: (AppEntry) -> Unit) {
    var query by remember { mutableStateOf("") }
    SearchField(query, { query = it }, stringResource(R.string.search_apps), Modifier.padding(bottom = 12.dp))
    if (apps == null) return Loading()
    val shown = remember(apps, query) { apps.filter { it.name.contains(query.trim(), true) || it.packageName.contains(query.trim(), true) } }
    if (shown.isEmpty()) return Nothing(R.string.no_apps_found)
    LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(3.dp)) {
        itemsIndexed(shown, key = { _, app -> app.packageName }) { i, app ->
            // Rows round their own ends, so each row is a group of one cut to its place in the list.
            com.benegedeniz.budsdynamiceq.ui.kit.PlacedRow(i, shown.lastIndex) {
                link(app.name, end = null, lead = { AppIcon(app.icon) }) { onPick(app) }
            }
        }
    }
}

@Composable
fun AppIcon(icon: Drawable?, modifier: Modifier = Modifier) {
    val image = remember(icon) { icon?.toBitmap(120, 120)?.asImageBitmap() }
    if (image != null) Image(image, null, modifier.size(40.dp).clip(CircleShape)) else Box(modifier.size(40.dp))
}

@Composable
fun Loading() {
    Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) { MorphShape(RadialShape.Cookie9, MaterialTheme.colorScheme.primary, Modifier.size(56.dp)) }
}

@Composable
internal fun Nothing(text: Int) = Text(
    stringResource(text), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp).padding(vertical = 36.dp),
)
