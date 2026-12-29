package com.benegedeniz.budsdynamiceq.ui.settings

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.di.ServiceLocator
import com.benegedeniz.budsdynamiceq.ui.buds.BudsViewModel
import com.benegedeniz.budsdynamiceq.ui.buds.HomeRequest
import com.benegedeniz.budsdynamiceq.ui.kit.BudzyDialog
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.Card
import com.benegedeniz.budsdynamiceq.ui.kit.CardText
import com.benegedeniz.budsdynamiceq.ui.kit.CardTitle
import com.benegedeniz.budsdynamiceq.ui.kit.LocalNotices
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.rules.RulesViewModel
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import com.benegedeniz.budsdynamiceq.util.LauncherIcon
import com.benegedeniz.budsdynamiceq.util.CrashLog
import com.benegedeniz.budsdynamiceq.util.UpdateChecker
import com.benegedeniz.budsdynamiceq.util.shareText
import com.benegedeniz.budsdynamiceq.util.UpdateChecker.UpdateStatus

/** What can be open on top of a settings page. The languages unfold inside theirs. */
enum class SettingsSheet { LANGUAGE, IGNORED, UPDATE }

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
    val tellsUpdates: Boolean = true,
)

private fun read(context: Context) = context.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE).run {
    SettingsView(
        getInt("theme_preference", 0), getString("AppLanguage", "system") ?: "system", getBoolean("enable_haptics", true), getBoolean("rule_toast_enabled", true),
        getStringSet("ignored_media_players", null).orEmpty().toSet(), getBoolean("enable_itunes_genre_fetching", true),
        getBoolean("start_on_boot", false), getBoolean("auto_connect", true), getInt("qs_tile_behavior", 0), LauncherIcon.saved(context),
        getBoolean("update_notices", true),
    )
}

private fun write(context: Context, view: SettingsView) = context.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE).edit()
    .putInt("theme_preference", view.theme).putString("AppLanguage", view.language).putBoolean("enable_haptics", view.vibrates).putBoolean("rule_toast_enabled", view.tellsRules)
    .putStringSet("ignored_media_players", view.ignored).putBoolean("enable_itunes_genre_fetching", view.looksUpGenres)
    .putBoolean("start_on_boot", view.startsOnBoot).putBoolean("auto_connect", view.startsOnConnect).putInt("qs_tile_behavior", view.tile).putString("launcher_icon", view.icon.name)
    .putBoolean("update_notices", view.tellsUpdates).apply()

/** Everything the settings draw. */
data class SettingsUi(
    val view: SettingsView = SettingsView(),
    val buds: BudsUiState = BudsUiState(),
    val pauseOnTransparent: Boolean = false,
    val playOnAnc: Boolean = false,
    val version: String = "",
    val hasUpdate: Boolean = false,
    val isChecking: Boolean = false,
    val canCheck: Boolean = true,
    /** Null for pairs without the switch. */
    val ldac: Boolean? = null,
    val hasCrashed: Boolean = false,
)

class SettingsActions(
    val onView: (SettingsView) -> Unit = {},
    val onLanguage: (String) -> Unit = {},
    val onIcon: (LauncherIcon) -> Unit = {},
    val onClearGenres: () -> Unit = {},
    val onCheck: () -> Unit = {},
    val onFinish: (BudsFinish) -> Unit = {},
    val onModel: () -> Unit = {},
    val onOther: () -> Unit = {},
    val onConnect: () -> Unit = {},
    val onDisconnect: () -> Unit = {},
    val onForget: () -> Unit = {},
    val onConversationDetection: (Boolean) -> Unit = {},
    val onPauseOnTransparent: (Boolean) -> Unit = {},
    val onPlayOnAnc: (Boolean) -> Unit = {},
    val onOneEarbud: (Boolean) -> Unit = {},
    val onAmbientDuringCalls: (Boolean) -> Unit = {},
    val onInEarForCalls: (Boolean) -> Unit = {},
    val onDoubleTapEdge: (Boolean) -> Unit = {},
    val onAmbientVolume: (Int) -> Unit = {},
    val onAncLevel: (Int) -> Unit = {},
    val onLdac: (Boolean) -> Unit = {},
    val onShareCrash: () -> Unit = {},
)

/** [onHome] asks Home to connect or to open one of its sheets, which it shows above this page. */
@Composable
fun SettingsScreen(
    budsViewModel: BudsViewModel, rulesViewModel: RulesViewModel, page: SettingsPage?, onPage: (SettingsPage?) -> Unit, sheet: SettingsSheet?, onSheet: (SettingsSheet?) -> Unit,
    onHome: (HomeRequest) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notices = LocalNotices.current
    var view by remember { mutableStateOf(read(context)) }
    val buds by budsViewModel.uiState.collectAsState()
    val pauseOnTransparent by rulesViewModel.pauseMediaOnConversationEnabled.collectAsState()
    val playOnAnc by rulesViewModel.playMediaOnAncEnabled.collectAsState()
    val status by UpdateChecker.updateStatus.collectAsState()
    var asked by remember { mutableStateOf(false) }
    val soundcore by budsViewModel.soundcoreStatus.collectAsState()
    val crash = remember { CrashLog.last(context) }
    var isForgetting by remember { mutableStateOf(false) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
    val cleared = stringResource(R.string.set_cleared)
    val newest = stringResource(R.string.set_newest)
    val iconLater = stringResource(R.string.icon_later)
    val failed = stringResource(R.string.set_no_check)
    val change = { new: SettingsView ->
        val isNewWatch = new.tellsUpdates != view.tellsUpdates
        view = new
        write(context, new)
        if (isNewWatch) UpdateChecker.keepWatch(context)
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
        SettingsUi(view, buds, pauseOnTransparent, playOnAnc, version, status is UpdateStatus.Available, status is UpdateStatus.Checking, UpdateChecker.CAN_CHECK, soundcore?.ldac, crash != null),
        SettingsActions(
            onView = change,
            onLanguage = {
                change(view.copy(language = it))
                (context as? Activity)?.recreate()
            },
            onIcon = {
                change(view.copy(icon = it))
                notices?.show(iconLater)
            },
            onClearGenres = {
                ServiceLocator.provideMediaObserver(context).clearCache()
                notices?.show(cleared)
            },
            onCheck = {
                UpdateChecker.checkForUpdates(version, scope)
                asked = true
            },
            onFinish = budsViewModel::setFinish,
            onModel = { onHome(HomeRequest.MODEL) },
            onOther = { onHome(HomeRequest.OTHER_EARBUDS) },
            onConnect = { onHome(HomeRequest.CONNECT) },
            onDisconnect = { budsViewModel.disconnect(forget = false) },
            onForget = { isForgetting = true },
            onConversationDetection = budsViewModel::setConversationDetection,
            onPauseOnTransparent = rulesViewModel::setPauseMediaOnConversation,
            onPlayOnAnc = rulesViewModel::setPlayMediaOnAnc,
            onOneEarbud = budsViewModel::setOneEarbudNoiseControl,
            onAmbientDuringCalls = budsViewModel::setUseAmbientSoundDuringCalls,
            onInEarForCalls = budsViewModel::setInEarDetectionForCalls,
            onDoubleTapEdge = budsViewModel::setDoubleTapEdgeEnabled,
            onAmbientVolume = budsViewModel::setAmbientSoundVolume,
            onAncLevel = budsViewModel::setAncLevel,
            onLdac = budsViewModel::setLdac,
            onShareCrash = { crash?.let { shareText(context, it) } },
        ),
        page, onPage, sheet, onSheet, onBack, modifier,
    )

    when (sheet) {
        SettingsSheet.IGNORED -> IgnoredSheet(view.ignored, { onSheet(null) }) { change(view.copy(ignored = it)) }
        SettingsSheet.UPDATE -> (status as? UpdateStatus.Available)?.let { UpdateSheet(version, it) { onSheet(null) } }
        else -> {}
    }
    if (isForgetting) BudzyDialog({ isForgetting = false }, stringResource(R.string.forget_these), stringResource(R.string.set_forget_text)) {
        WideBtn(stringResource(R.string.cancel), { isForgetting = false }, ButtonKind.NEUTRAL)
        WideBtn(stringResource(R.string.set_forget), {
            isForgetting = false
            budsViewModel.disconnect(forget = true)
        }, ButtonKind.DANGER)
    }
}

@Composable
fun SettingsContent(
    ui: SettingsUi, actions: SettingsActions, page: SettingsPage?, onPage: (SettingsPage?) -> Unit, sheet: SettingsSheet?, onSheet: (SettingsSheet?) -> Unit, onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val switches = switchesOf(ui, actions)
    SettingsTiles(
        ui, facesOf(ui, switches, page), page, onPage, onBack, { actions.onView(ui.view.copy(theme = it)) }, modifier,
        top = {
            if (ui.hasUpdate) Card(container = scheme.primaryContainer, content = scheme.onPrimaryContainer, onClick = { onSheet(SettingsSheet.UPDATE) }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        CardTitle(stringResource(R.string.upd_ready))
                        CardText(stringResource(R.string.upd_see))
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null)
                }
            }
        },
    ) { SettingsPageBody(it, ui, switches, actions, sheet, onSheet) }
}
