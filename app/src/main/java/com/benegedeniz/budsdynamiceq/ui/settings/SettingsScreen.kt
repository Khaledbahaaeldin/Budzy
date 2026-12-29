package com.benegedeniz.budsdynamiceq.ui.settings

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.di.ServiceLocator
import com.benegedeniz.budsdynamiceq.ui.kit.Card
import com.benegedeniz.budsdynamiceq.ui.kit.CardText
import com.benegedeniz.budsdynamiceq.ui.kit.CardTitle
import com.benegedeniz.budsdynamiceq.ui.kit.Choice
import com.benegedeniz.budsdynamiceq.ui.kit.LocalNotices
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.Segments
import com.benegedeniz.budsdynamiceq.ui.kit.SubHead
import com.benegedeniz.budsdynamiceq.util.LauncherIcon
import com.benegedeniz.budsdynamiceq.util.UpdateChecker
import com.benegedeniz.budsdynamiceq.util.UpdateChecker.UpdateStatus

enum class SettingsSheet { LANGUAGE, ICON, IGNORED, UPDATE }

/** The choices on the settings page, as they are saved. */
data class SettingsView(
    val theme: Int = 0,
    val language: String = "system",
    val vibrates: Boolean = true,
    val tellsRules: Boolean = true,
    val ignored: Set<String> = emptySet(),
    val looksUpGenres: Boolean = true,
    val startsOnBoot: Boolean = false,
    val startsOnConnect: Boolean = true,
    val tile: Int = 0,
    val icon: LauncherIcon = LauncherIcon.EARBUDS,
)

private fun read(context: Context) = context.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE).run {
    SettingsView(
        getInt("theme_preference", 0), getString("AppLanguage", "system") ?: "system", getBoolean("enable_haptics", true), getBoolean("rule_toast_enabled", true),
        getStringSet("ignored_media_players", null).orEmpty().toSet(), getBoolean("enable_itunes_genre_fetching", true),
        getBoolean("start_on_boot", false), getBoolean("auto_connect", true), getInt("qs_tile_behavior", 0), LauncherIcon.saved(context),
    )
}

private fun write(context: Context, view: SettingsView) = context.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE).edit()
    .putInt("theme_preference", view.theme).putString("AppLanguage", view.language).putBoolean("enable_haptics", view.vibrates).putBoolean("rule_toast_enabled", view.tellsRules)
    .putStringSet("ignored_media_players", view.ignored).putBoolean("enable_itunes_genre_fetching", view.looksUpGenres)
    .putBoolean("start_on_boot", view.startsOnBoot).putBoolean("auto_connect", view.startsOnConnect).putInt("qs_tile_behavior", view.tile).putString("launcher_icon", view.icon.name).apply()

@Composable
fun SettingsScreen(sheet: SettingsSheet?, onSheet: (SettingsSheet?) -> Unit, onBack: () -> Unit, onAbout: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notices = LocalNotices.current
    var view by remember { mutableStateOf(read(context)) }
    val status by UpdateChecker.updateStatus.collectAsState()
    var asked by remember { mutableStateOf(false) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
    val cleared = stringResource(R.string.set_cleared)
    val newest = stringResource(R.string.set_newest)
    val iconLater = stringResource(R.string.icon_later)
    val failed = stringResource(R.string.set_no_check)
    val change = { new: SettingsView ->
        view = new
        write(context, new)
    }

    // Answers only a check the user asked for; the one at start stays silent.
    LaunchedEffect(status, asked) {
        if (!asked) return@LaunchedEffect
        when (status) {
            is UpdateStatus.UpToDate -> notices?.show(newest)
            is UpdateStatus.Error -> notices?.show(failed)
            is UpdateStatus.Available -> onSheet(SettingsSheet.UPDATE)
            else -> return@LaunchedEffect
        }
        asked = false
    }

    SettingsContent(
        view, change, version, hasUpdate = status is UpdateStatus.Available, isChecking = status is UpdateStatus.Checking, canCheck = UpdateChecker.CAN_CHECK,
        onSheet = onSheet, onBack = onBack, onAbout = onAbout, modifier = modifier,
        onClearGenres = {
            ServiceLocator.provideMediaObserver(context).clearCache()
            notices?.show(cleared)
        },
        onCheck = {
            UpdateChecker.checkForUpdates(version, scope)
            asked = true
        },
    )

    when (sheet) {
        SettingsSheet.LANGUAGE -> LanguageSheet(view.language, { onSheet(null) }) {
            change(view.copy(language = it))
            (context as? Activity)?.recreate()
        }
        SettingsSheet.ICON -> IconSheet(view.icon, { onSheet(null) }) {
            change(view.copy(icon = it))
            notices?.show(iconLater)
        }
        SettingsSheet.IGNORED -> IgnoredSheet(view.ignored, { onSheet(null) }) { change(view.copy(ignored = it)) }
        SettingsSheet.UPDATE -> (status as? UpdateStatus.Available)?.let { UpdateSheet(version, it) { onSheet(null) } }
        null -> {}
    }
}

@Composable
fun SettingsContent(
    view: SettingsView, onChange: (SettingsView) -> Unit, version: String, hasUpdate: Boolean, isChecking: Boolean, canCheck: Boolean,
    onSheet: (SettingsSheet) -> Unit, onBack: () -> Unit, onAbout: () -> Unit, onClearGenres: () -> Unit, onCheck: () -> Unit, modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Page(stringResource(R.string.settings), modifier, onBack = onBack) {
        if (hasUpdate) Card(container = scheme.primaryContainer, content = scheme.onPrimaryContainer, onClick = { onSheet(SettingsSheet.UPDATE) }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    CardTitle(stringResource(R.string.upd_ready))
                    CardText(stringResource(R.string.upd_see))
                }
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null)
            }
        }

        SubHead(stringResource(R.string.set_look))
        Segments(
            listOf(
                Choice(stringResource(R.string.theme_system), Icons.Rounded.BrightnessAuto), Choice(stringResource(R.string.theme_light), Icons.Rounded.LightMode),
                Choice(stringResource(R.string.theme_dark), Icons.Rounded.DarkMode),
            ),
            view.theme, { onChange(view.copy(theme = it)) }, Modifier.padding(bottom = 8.dp),
        )
        val language = stringResource(R.string.language)
        val languageName = languages.firstOrNull { it.first == view.language }?.second ?: stringResource(R.string.system_default)
        val iconTitle = stringResource(R.string.icon_title)
        val iconName = stringResource(view.icon.label)
        val vibrate = stringResource(R.string.set_vibrate)
        Rows {
            link(language, languageName, Icons.Rounded.Translate) { onSheet(SettingsSheet.LANGUAGE) }
            link(iconTitle, iconName, lead = { IconPicture(view.icon, 40.dp) }) { onSheet(SettingsSheet.ICON) }
            switch(vibrate, view.vibrates, icon = Icons.Rounded.Vibration) { onChange(view.copy(vibrates = it)) }
        }

        SubHead(stringResource(R.string.set_rules))
        val tell = stringResource(R.string.set_tell)
        val tellText = stringResource(R.string.set_tell_text)
        val ignored = stringResource(R.string.ignored_media_players)
        val ignoredText = if (view.ignored.isEmpty()) stringResource(R.string.set_ignored_none) else stringResource(R.string.set_ignored_some, view.ignored.size)
        val genres = stringResource(R.string.set_genres)
        val genresText = stringResource(R.string.set_genres_text)
        val clear = stringResource(R.string.set_clear)
        Rows {
            switch(tell, view.tellsRules, tellText, Icons.Rounded.ChatBubble) { onChange(view.copy(tellsRules = it)) }
            link(ignored, ignoredText, Icons.Rounded.MusicOff) { onSheet(SettingsSheet.IGNORED) }
            switch(genres, view.looksUpGenres, genresText, Icons.Rounded.CloudDownload) { onChange(view.copy(looksUpGenres = it)) }
            link(clear, icon = Icons.Rounded.CleaningServices, end = null, onClick = onClearGenres)
        }

        SubHead(stringResource(R.string.set_phone))
        val boot = stringResource(R.string.start_on_boot)
        val connect = stringResource(R.string.set_connect)
        Rows {
            switch(boot, view.startsOnBoot, icon = Icons.Rounded.RestartAlt) { onChange(view.copy(startsOnBoot = it)) }
            switch(connect, view.startsOnConnect, icon = Icons.Rounded.BluetoothConnected) { onChange(view.copy(startsOnConnect = it)) }
        }

        SubHead(stringResource(R.string.set_tile))
        val tiles = listOf(R.string.qs_tile_anc_trans, R.string.qs_tile_anc_off, R.string.qs_tile_trans_off, R.string.qs_tile_cycle_all).map { stringResource(it) }
        Rows(Modifier.selectableGroup()) { tiles.forEachIndexed { i, name -> radio(name, view.tile == i) { onChange(view.copy(tile = i)) } } }

        SubHead("Budzy")
        val check = stringResource(R.string.check_for_updates)
        val checkText = if (isChecking) stringResource(R.string.set_checking) else stringResource(R.string.set_version, version)
        val about = stringResource(R.string.set_about)
        Rows {
            if (canCheck) link(check, checkText, Icons.Rounded.Update, end = null, enabled = !isChecking, onClick = onCheck)
            link(about, if (canCheck) null else checkText, Icons.Rounded.Info, onClick = onAbout)
        }
    }
}
