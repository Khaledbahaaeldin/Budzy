@file:OptIn(ExperimentalLayoutApi::class)

package com.benegedeniz.budsdynamiceq.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import com.benegedeniz.budsdynamiceq.ui.connect.shortName
import com.benegedeniz.budsdynamiceq.ui.home.AmbientVolume
import com.benegedeniz.budsdynamiceq.ui.home.AncStrength
import com.benegedeniz.budsdynamiceq.ui.home.Battery
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.home.SpringVisibility
import com.benegedeniz.budsdynamiceq.ui.home.Swatch
import com.benegedeniz.budsdynamiceq.ui.home.bothWorn
import com.benegedeniz.budsdynamiceq.ui.home.caseBattery
import com.benegedeniz.budsdynamiceq.ui.home.hasBattery
import com.benegedeniz.budsdynamiceq.ui.home.leftBattery
import com.benegedeniz.budsdynamiceq.ui.home.modeIcon
import com.benegedeniz.budsdynamiceq.ui.home.rightBattery
import com.benegedeniz.budsdynamiceq.ui.home.springClickable
import com.benegedeniz.budsdynamiceq.ui.kit.Card
import com.benegedeniz.budsdynamiceq.ui.kit.Choice
import com.benegedeniz.budsdynamiceq.ui.kit.Lead
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.Segments
import com.benegedeniz.budsdynamiceq.ui.kit.SubHead
import com.benegedeniz.budsdynamiceq.ui.kit.cardColor

private const val SOURCE = "https://github.com/Khaledbahaaeldin/Budzy"

/** The groups settings are sorted into. Each is a tile that opens into a page. */
enum class SettingsPage(internal val hue: Float, internal val shape: RadialShape, internal val icon: ImageVector) {
    BUDS(262f, RadialShape.Cookie9, Icons.Rounded.Headphones),
    LOOK(302f, RadialShape.petals(8, .16f), Icons.Rounded.Palette),
    NOISE(215f, RadialShape.petals(4, .13f), Icons.Rounded.NoiseAware),
    CALLS(155f, RadialShape.petals(5, .07f), Icons.Rounded.Call),
    RULES(350f, RadialShape.Burst, Icons.Rounded.AutoAwesomeMotion),
    PHONE(62f, RadialShape.Cookie6, Icons.Rounded.Smartphone),
    ABOUT(185f, RadialShape.petals(3, .09f), Icons.Rounded.Info),
}

internal val themes = listOf(R.string.theme_system to Icons.Rounded.BrightnessAuto, R.string.theme_light to Icons.Rounded.LightMode, R.string.theme_dark to Icons.Rounded.DarkMode)

/** A setting that is only on or off, ready to be a row on its page or the switch on its tile. */
internal class EarbudSwitch(
    val title: String, val detail: String?, val short: String, val icon: ImageVector, val checked: Boolean, val enabled: Boolean, val onChange: (Boolean) -> Unit,
)

/** The switches of the connected model, by the heading they stand under. */
internal class SettingsSwitches(
    val noise: List<EarbudSwitch>, val music: List<EarbudSwitch>, val calls: List<EarbudSwitch>, val taps: List<EarbudSwitch>, val tell: EarbudSwitch, val start: EarbudSwitch,
)

@Composable
internal fun switchesOf(ui: SettingsUi, actions: SettingsActions): SettingsSwitches {
    val buds = ui.buds
    val model = buds.effectiveModel
    val on = buds.isConnected

    @Composable
    fun one(isThere: Boolean, @StringRes title: Int, @StringRes detail: Int?, @StringRes short: Int, icon: ImageVector, checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = on) =
        if (isThere) EarbudSwitch(stringResource(title), detail?.let { stringResource(it) }, stringResource(short), icon, checked, enabled, onChange) else null

    return SettingsSwitches(
        noise = listOfNotNull(
            one(
                model.supportsConversationDetection, R.string.conversation_detection,
                if (on && !buds.bothWorn) R.string.requires_both_earbuds_to_be_worn else R.string.automatically_switches_to_ambient_mode_w,
                R.string.set_short_talk, Icons.Rounded.RecordVoiceOver, buds.conversationDetectionEnabled, actions.onConversationDetection, buds.bothWorn,
            ),
            one(model.supportsOneEarbudNoiseControl, R.string.noise_control_with_one_earbud, null, R.string.set_short_one, Icons.Rounded.Earbuds, buds.oneEarbudNoiseControlEnabled, actions.onOneEarbud),
        ),
        music = listOfNotNull(
            one(model.supportsTransparencyNC, R.string.auto_pause_media, R.string.pauses_media_when_ambient_mode_is_trigge, R.string.set_short_pause, Icons.Rounded.PauseCircle, ui.pauseOnTransparent, actions.onPauseOnTransparent),
            one(model.supportsAnc, R.string.auto_play_on_anc, R.string.plays_media_when_anc_is_triggered, R.string.set_short_play, Icons.Rounded.PlayCircle, ui.playOnAnc, actions.onPlayOnAnc),
        ),
        calls = listOfNotNull(
            one(model.supportsInEarForCalls, R.string.in_ear_detection_for_calls, R.string.play_calls_through_earbuds_when_in_ear_s, R.string.set_short_ear, Icons.Rounded.PhoneInTalk, buds.inEarDetectionForCalls, actions.onInEarForCalls),
            one(model.supportsAmbientDuringCalls, R.string.use_ambient_sound_during_calls, null, R.string.set_short_hear, Icons.Rounded.Hearing, buds.useAmbientSoundDuringCalls, actions.onAmbientDuringCalls),
        ),
        taps = listOfNotNull(
            one(model.supportsDoubleTapEdge, R.string.double_tap_earbud_edge, R.string.double_tap_earbud_edge_desc, R.string.set_short_taps, Icons.Rounded.TouchApp, buds.doubleTapEdgeEnabled, actions.onDoubleTapEdge),
        ),
        tell = one(true, R.string.set_tell, R.string.set_tell_text, R.string.set_short_tell, Icons.Rounded.ChatBubble, ui.view.tellsRules, { actions.onView(ui.view.copy(tellsRules = it)) }, true)!!,
        start = one(true, R.string.set_connect, null, R.string.set_short_start, Icons.Rounded.BluetoothConnected, ui.view.startsOnConnect, { actions.onView(ui.view.copy(startsOnConnect = it)) }, true)!!,
    )
}

@Composable
internal fun languageName(code: String) = languages.firstOrNull { it.first == code }?.second ?: stringResource(R.string.system_default)

/** The tiles this model has something to put behind. On its tile a page speaks for its main switch, inside it for all of them. */
@Composable
internal fun facesOf(ui: SettingsUi, all: SettingsSwitches, open: SettingsPage?): List<TileFace> {
    val buds = ui.buds
    val model = buds.effectiveModel

    @Composable
    fun group(page: SettingsPage, name: String, switches: List<EarbudSwitch>): TileFace {
        val main = switches.firstOrNull()
        val state = when {
            !buds.isConnected -> stringResource(R.string.set_connect_first)
            main == null -> ""
            open == page -> stringResource(R.string.set_count, switches.count { it.checked }, switches.size)
            else -> stringResource(if (main.checked) R.string.set_is_on else R.string.set_is_off, main.short)
        }
        return TileFace(page, name, state, main, isDim = !buds.isConnected)
    }

    @Composable
    fun shortState(switch: EarbudSwitch) = stringResource(if (switch.checked) R.string.set_is_on else R.string.set_is_off, switch.short)

    val finish = buds.finish.takeIf { buds.isConnected && buds.hasFinishChoice }?.let { ", " + stringResource(it.nameRes).lowercase() }.orEmpty()
    val status = stringResource(if (buds.isConnected) R.string.connected else if (buds.isConnecting) R.string.connecting else R.string.buds_disconnected)
    val noise = all.noise + all.music
    val calls = all.calls + all.taps
    val ignored = if (ui.view.ignored.isEmpty()) stringResource(R.string.set_ignored_none) else stringResource(R.string.set_ignored_some, ui.view.ignored.size)
    val starts = stringResource(if (ui.view.startsOnConnect) R.string.set_starts_itself else R.string.set_starts_open)
    return listOfNotNull(
        TileFace(SettingsPage.BUDS, if (model == BudsModel.UNKNOWN) stringResource(R.string.set_buds) else model.shortName(), status + finish),
        TileFace(SettingsPage.LOOK, stringResource(R.string.set_look), listOfNotNull(stringResource(themes[ui.view.theme.coerceIn(0, 2)].first), languageName(ui.view.language).takeIf { ui.view.language != "system" }).joinToString(", ")),
        if (noise.isEmpty() && !model.supportsTransparentVolume && !model.supportsAncLevel) null else group(SettingsPage.NOISE, stringResource(R.string.qs_tile_label), noise),
        if (calls.isEmpty()) null else group(SettingsPage.CALLS, stringResource(R.string.set_calls), calls),
        TileFace(SettingsPage.RULES, stringResource(R.string.set_rules), if (open == SettingsPage.RULES) ignored else shortState(all.tell), all.tell),
        TileFace(SettingsPage.PHONE, stringResource(R.string.set_phone), if (open == SettingsPage.PHONE) starts else shortState(all.start), all.start),
        TileFace(SettingsPage.ABOUT, stringResource(R.string.set_about), stringResource(R.string.set_version, ui.version)),
    )
}

@Composable
private fun SwitchRows(switches: List<EarbudSwitch>) {
    if (switches.isNotEmpty()) Rows { switches.forEach { switch(it.title, it.checked, it.detail, it.icon, enabled = it.enabled, onChange = it.onChange) } }
}

@Composable
internal fun ColumnScope.SettingsPageBody(page: SettingsPage, ui: SettingsUi, all: SettingsSwitches, actions: SettingsActions, sheet: SettingsSheet?, onSheet: (SettingsSheet?) -> Unit) = when (page) {
    SettingsPage.BUDS -> BudsPage(ui, actions)
    SettingsPage.LOOK -> LookPage(ui.view, actions, sheet == SettingsSheet.LANGUAGE) { onSheet(if (it) SettingsSheet.LANGUAGE else null) }
    SettingsPage.NOISE -> {
        SwitchRows(all.noise)
        if (all.music.isNotEmpty()) SubHead(stringResource(R.string.set_music_head))
        SwitchRows(all.music)
        if (ui.buds.effectiveModel.supportsTransparentVolume) AmbientVolume(ui.buds, actions.onAmbientVolume, Modifier.padding(top = 26.dp))
        if (ui.buds.effectiveModel.supportsAncLevel) AncStrength(ui.buds, actions.onAncLevel, Modifier.padding(top = 26.dp))
        Unit
    }
    SettingsPage.CALLS -> {
        if (all.calls.isNotEmpty()) SubHead(stringResource(R.string.set_calls_head), Modifier)
        SwitchRows(all.calls)
        if (all.taps.isNotEmpty()) SubHead(stringResource(R.string.set_taps_head))
        SwitchRows(all.taps)
    }
    SettingsPage.RULES -> RulesPage(ui.view, all.tell, actions) { onSheet(SettingsSheet.IGNORED) }
    SettingsPage.PHONE -> PhonePage(ui.view, all.start, actions)
    SettingsPage.ABOUT -> AboutPage(ui, actions)
}

@Composable
private fun BudsPage(ui: SettingsUi, actions: SettingsActions) {
    val buds = ui.buds
    if (buds.isConnected && buds.hasFinishChoice) {
        SubHead(stringResource(R.string.set_color))
        Card(padding = 12.dp) {
            FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), maxItemsInEachRow = 5) {
                BudsFinish.of(buds.effectiveModel).forEach { Swatch(it, it == buds.finish) { actions.onFinish(it) } }
            }
        }
    }
    if (buds.hasBattery) {
        SubHead(stringResource(R.string.set_battery))
        val left = stringResource(R.string.home_left) to batteryDetail(buds.leftBattery, buds.placementL, buds.temperatureL)
        val right = stringResource(R.string.home_right) to batteryDetail(buds.rightBattery, buds.placementR, buds.temperatureR)
        val case = (stringResource(R.string.buds_case) to batteryDetail(buds.caseBattery, null, null)).takeIf { buds.caseBattery.isKnown }
        Rows { listOfNotNull(left, right, case).forEach { (name, detail) -> info(name, detail) } }
    }
    ui.ldac?.let { isOn ->
        val ldac = stringResource(R.string.set_ldac)
        val ldacText = stringResource(R.string.set_ldac_text)
        SubHead(stringResource(R.string.set_ldac_head))
        Rows { switch(ldac, isOn, ldacText, Icons.Rounded.HighQuality, enabled = buds.isConnected, onChange = actions.onLdac) }
    }
    SubHead(stringResource(R.string.device_options))
    val model = stringResource(R.string.change_model)
    val modelName = if (buds.effectiveModel == BudsModel.UNKNOWN) null else stringResource(buds.effectiveModel.displayNameRes)
    val other = stringResource(R.string.other_earbuds)
    val link = stringResource(if (buds.isConnected) R.string.disconnect else R.string.connect)
    val forget = stringResource(R.string.forget_these)
    Rows {
        if (buds.isConnected && buds.effectiveModel.brand == BudsBrand.SAMSUNG) link(model, modelName, Icons.Rounded.DevicesOther, onClick = actions.onModel)
        if (!buds.isConnected) link(link, icon = Icons.Rounded.BluetoothConnected, end = null, onClick = actions.onConnect)
        link(other, icon = Icons.Rounded.Earbuds, onClick = actions.onOther)
        if (buds.isConnected) link(link, icon = Icons.Rounded.BluetoothDisabled, end = null, onClick = actions.onDisconnect)
        if (buds.savedDeviceMac != null) link(forget, icon = Icons.Rounded.Delete, end = null, onClick = actions.onForget)
    }
}

@Composable
private fun batteryDetail(battery: Battery, placement: PlacementState?, temperature: Double?) = listOfNotNull(
    battery.text,
    if (battery.isCharging) stringResource(R.string.charging) else placement?.takeIf { it != PlacementState.UNKNOWN }?.let { stringResource(it.displayNameRes) },
    temperature?.takeIf { battery.isKnown }?.let { "%.1f°C".format(it) },
).joinToString(", ")

@Composable
private fun ColumnScope.LookPage(view: SettingsView, actions: SettingsActions, isLanguageOpen: Boolean, onLanguage: (Boolean) -> Unit) {
    SubHead(stringResource(R.string.set_theme))
    Segments(themes.map { (label, icon) -> Choice(stringResource(label), icon) }, view.theme, { actions.onView(view.copy(theme = it)) })
    SubHead(stringResource(R.string.icon_title))
    IconChoice(view.icon) { if (it != view.icon) actions.onIcon(it) }
    Lead(stringResource(R.string.icon_text), Modifier.padding(top = 12.dp))
    val vibrate = stringResource(R.string.set_vibrate)
    val language = stringResource(R.string.language)
    val languageName = languageName(view.language)
    Rows {
        switch(vibrate, view.vibrates, icon = Icons.Rounded.Vibration) { actions.onView(view.copy(vibrates = it)) }
        link(language, languageName, Icons.Rounded.Translate, if (isLanguageOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore) { onLanguage(!isLanguageOpen) }
    }
    SpringVisibility(isLanguageOpen) { Column(Modifier.padding(top = 10.dp)) { LanguageList(view.language) { if (it != view.language) actions.onLanguage(it) } } }
}

@Composable
private fun RulesPage(view: SettingsView, tell: EarbudSwitch, actions: SettingsActions, onIgnored: () -> Unit) {
    val ignored = stringResource(R.string.ignored_media_players)
    val ignoredText = if (view.ignored.isEmpty()) stringResource(R.string.set_ignored_none) else stringResource(R.string.set_ignored_some, view.ignored.size)
    val genres = stringResource(R.string.set_genres)
    val genresText = stringResource(R.string.set_genres_text)
    val clear = stringResource(R.string.set_clear)
    Rows {
        switch(tell.title, tell.checked, tell.detail, tell.icon, onChange = tell.onChange)
        link(ignored, ignoredText, Icons.Rounded.MusicOff, onClick = onIgnored)
        switch(genres, view.looksUpGenres, genresText, Icons.Rounded.CloudDownload) { actions.onView(view.copy(looksUpGenres = it)) }
        link(clear, icon = Icons.Rounded.CleaningServices, end = null, onClick = actions.onClearGenres)
    }
}

/** What each choice for the quick settings tile steps through, in the order it is saved. */
private val TILE_STEPS = listOf(
    listOf(NoiseControlMode.NOISE_CANCELLATION, NoiseControlMode.TRANSPARENT),
    listOf(NoiseControlMode.NOISE_CANCELLATION, NoiseControlMode.OFF),
    listOf(NoiseControlMode.TRANSPARENT, NoiseControlMode.OFF),
    listOf(NoiseControlMode.OFF, NoiseControlMode.NOISE_CANCELLATION, NoiseControlMode.TRANSPARENT),
)

@Composable
private fun ColumnScope.PhonePage(view: SettingsView, start: EarbudSwitch, actions: SettingsActions) {
    SubHead(stringResource(R.string.set_start_head))
    val boot = stringResource(R.string.start_on_boot)
    Rows {
        switch(start.title, start.checked, icon = start.icon, onChange = start.onChange)
        switch(boot, view.startsOnBoot, icon = Icons.Rounded.RestartAlt) { actions.onView(view.copy(startsOnBoot = it)) }
    }
    SubHead(stringResource(R.string.search_tile))
    val steps = TILE_STEPS[view.tile.coerceIn(TILE_STEPS.indices)]
    var step by remember(view.tile) { mutableIntStateOf(0) }
    val mode = steps[step]
    val isOff = mode == NoiseControlMode.OFF
    val scheme = MaterialTheme.colorScheme
    val ink = if (isOff) scheme.onSurface else scheme.onPrimary
    Row(
        Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp).widthIn(min = 210.dp).testTag("tile_preview")
            .springClickable(if (isOff) 24.dp else 36.dp) { step = (step + 1) % steps.size }
            .background(if (isOff) cardColor else scheme.primary).heightIn(min = 72.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(modeIcon(mode), null, tint = ink)
        Column {
            Text(stringResource(R.string.qs_tile_label), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = ink)
            Text(stringResource(mode.displayNameRes), style = MaterialTheme.typography.bodyMedium, color = ink)
        }
    }
    Text(
        stringResource(R.string.set_tile_try), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
    )
    val tiles = listOf(R.string.qs_tile_anc_trans, R.string.qs_tile_anc_off, R.string.qs_tile_trans_off, R.string.qs_tile_cycle_all).map { stringResource(it) }
    Rows(Modifier.selectableGroup()) { tiles.forEachIndexed { i, name -> radio(name, view.tile == i) { actions.onView(view.copy(tile = i)) } } }
}

@Composable
private fun AboutPage(ui: SettingsUi, actions: SettingsActions) {
    val links = LocalUriHandler.current
    val open = { url: String -> { runCatching { links.openUri(url) }; Unit } }
    val out = Icons.AutoMirrored.Rounded.OpenInNew
    Lead(stringResource(R.string.about_text), Modifier.padding(top = 6.dp))
    val check = stringResource(R.string.check_for_updates)
    val checkText = if (ui.isChecking) stringResource(R.string.set_checking) else stringResource(R.string.set_version, ui.version)
    val tell = stringResource(R.string.upd_tell)
    val tellText = stringResource(R.string.upd_tell_text)
    val code = stringResource(R.string.about_code)
    val crash = stringResource(R.string.about_crash)
    val crashText = stringResource(R.string.about_crash_text)
    val license = stringResource(R.string.about_license)
    val licenseText = stringResource(R.string.about_license_text)
    Rows {
        if (ui.canCheck) link(check, checkText, Icons.Rounded.Update, end = null, enabled = !ui.isChecking, onClick = actions.onCheck)
        if (ui.canCheck) switch(tell, ui.view.tellsUpdates, tellText, Icons.Rounded.Notifications) { actions.onView(ui.view.copy(tellsUpdates = it)) }
        if (ui.hasCrashed) link(crash, crashText, Icons.Rounded.BugReport, end = null, onClick = actions.onShareCrash)
        link(code, "GitHub", Icons.Rounded.Code, out, onClick = open(SOURCE))
        link(license, licenseText, Icons.Rounded.Balance, out, onClick = open("https://www.gnu.org/licenses/gpl-3.0.html"))
    }
    SubHead(stringResource(R.string.about_built))
    val budBuddy = stringResource(R.string.about_budbuddy)
    val client = stringResource(R.string.about_client)
    val scq = stringResource(R.string.about_openscq30)
    Rows {
        link("BudBuddy", budBuddy, end = out, onClick = open("https://github.com/BenEgeDeniz/BudBuddy"))
        link("GalaxyBudsClient", client, end = out, onClick = open("https://github.com/timschneeb/GalaxyBudsClient"))
        link("OpenSCQ30", scq, end = out, onClick = open("https://github.com/Oppzippy/OpenSCQ30"))
    }
}
