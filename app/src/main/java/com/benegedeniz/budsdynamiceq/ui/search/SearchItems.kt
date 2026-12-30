package com.benegedeniz.budsdynamiceq.ui.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.ui.buds.BudsViewModel
import com.benegedeniz.budsdynamiceq.ui.headshake.HeadShakeViewModel
import com.benegedeniz.budsdynamiceq.ui.home.bothWorn
import com.benegedeniz.budsdynamiceq.ui.rules.RulesViewModel
import com.benegedeniz.budsdynamiceq.ui.settings.SettingsPage
import com.benegedeniz.budsdynamiceq.ui.settings.SettingsSheet
import com.benegedeniz.budsdynamiceq.util.UpdateChecker

/** Where search can take you. */
class SearchPlaces(
    val tab: (Int) -> Unit,
    val equalizer: () -> Unit,
    val hearId: () -> Unit,
    val balance: () -> Unit,
    val fitTest: () -> Unit,
    val find: () -> Unit,
    val wearActions: () -> Unit,
    val settings: (SettingsPage, SettingsSheet?) -> Unit,
)

/** Everything search knows: the settings this model has, then your own rules and gestures. */
@Composable
fun searchItems(budsViewModel: BudsViewModel, rulesViewModel: RulesViewModel, gesturesViewModel: HeadShakeViewModel, hasGestures: Boolean, go: SearchPlaces): List<SearchItem> {
    val buds by budsViewModel.uiState.collectAsState()
    val soundcore by budsViewModel.soundcoreStatus.collectAsState()
    val rules by rulesViewModel.uiState.collectAsState()
    val gestures by gesturesViewModel.uiState.collectAsState()
    val pauseMedia by rulesViewModel.pauseMediaOnConversationEnabled.collectAsState()
    val playMedia by rulesViewModel.playMediaOnAncEnabled.collectAsState()
    val model = buds.effectiveModel
    val on = buds.isConnected
    val home = stringResource(R.string.tab_home)
    val sound = stringResource(R.string.search_place_sound)
    val gesturesPlace = stringResource(R.string.tab_gestures)
    val rulesPlace = stringResource(R.string.tab_rules)
    val settings = stringResource(R.string.settings)
    val goHome = { go.tab(0) }

    @Composable
    fun words(vararg ids: Int): String {
        val all = StringBuilder()
        for (id in ids) all.append(stringResource(id)).append(' ')
        return all.toString()
    }

    val items = mutableListOf<SearchItem>()

    @Composable
    fun open(title: Int, place: String, words: String = "", to: () -> Unit) {
        items += SearchItem(stringResource(title), place, words, onOpen = to)
    }

    @Composable
    fun switch(title: Int, isOn: Boolean, enabled: Boolean = on, words: String = "", change: (Boolean) -> Unit) {
        items += SearchItem(stringResource(title), settings, words, isOn, enabled, change)
    }

    if (model.hasNoiseControl) open(R.string.noise_controls, home, words(R.string.nc_off, R.string.nc_anc, R.string.nc_transparent, R.string.nc_adaptive), goHome)
    if (model.supportsTransparentVolume) open(R.string.transparent_mode_volume, settings, words(R.string.transparent_mode_volume_desc)) { go.settings(SettingsPage.NOISE, null) }
    if (model.supportsAncLevel) open(R.string.anc_level, settings, "ANC " + words(R.string.anc_level_desc)) { go.settings(SettingsPage.NOISE, null) }
    if (model.supportsConversationDetection) switch(R.string.conversation_detection, buds.conversationDetectionEnabled, on && buds.bothWorn) { budsViewModel.setConversationDetection(it) }
    if (model.supportsOneEarbudNoiseControl) switch(R.string.noise_control_with_one_earbud, buds.oneEarbudNoiseControlEnabled) { budsViewModel.setOneEarbudNoiseControl(it) }
    if (model.supportsAmbientDuringCalls) switch(R.string.use_ambient_sound_during_calls, buds.useAmbientSoundDuringCalls) { budsViewModel.setUseAmbientSoundDuringCalls(it) }
    if (model.supportsInEarForCalls) switch(R.string.in_ear_detection_for_calls, buds.inEarDetectionForCalls) { budsViewModel.setInEarDetectionForCalls(it) }
    if (model.supportsDoubleTapEdge) switch(R.string.double_tap_earbud_edge, buds.doubleTapEdgeEnabled) { budsViewModel.setDoubleTapEdgeEnabled(it) }
    if (model.supportsTransparencyNC) switch(R.string.auto_pause_media, pauseMedia, true, words(R.string.pauses_media_when_ambient_mode_is_trigge)) { rulesViewModel.setPauseMediaOnConversation(it) }
    if (model.supportsAnc) switch(R.string.auto_play_on_anc, playMedia, true, words(R.string.plays_media_when_anc_is_triggered)) { rulesViewModel.setPlayMediaOnAnc(it) }

    if (model.hasEqualizer) open(R.string.equalizer, sound, words(R.string.eq_custom_1, R.string.eq_custom_2, R.string.eq_custom_3, R.string.eq_bass_boost, R.string.eq_treble_boost), go.equalizer)
    if (soundcore?.hearIdState != null) open(R.string.hear_id, sound, words(R.string.hear_id_left, R.string.hear_id_right), go.hearId)
    if (soundcore?.ldac != null) open(R.string.set_ldac, settings, words(R.string.set_ldac_head)) { go.settings(SettingsPage.BUDS, null) }
    if (model.supportsBalance) open(R.string.left_right_sound_balance, sound, words(R.string.sound_balance_test, R.string.sound_options), go.balance)
    if (model.supportsFitTest) open(R.string.earbud_fit_test, sound, to = go.fitTest)
    if (model.supportsFind) open(R.string.find_my_earbuds, sound, to = go.find)
    if (model.reportsWearing) open(R.string.wear_state_actions, home, to = go.wearActions)

    if (hasGestures) {
        open(R.string.head_gestures, gesturesPlace) { go.tab(2) }
        open(R.string.movement_cancelling, gesturesPlace) {
            go.tab(2)
            gesturesViewModel.isMovementCancellingScreenOpen = true
        }
    }
    open(R.string.search_music_rules, rulesPlace, words(R.string.global_defaults)) { go.tab(1) }
    open(R.string.ignored_media_players, settings) { go.settings(SettingsPage.RULES, SettingsSheet.IGNORED) }
    open(R.string.icon_title, settings) { go.settings(SettingsPage.LOOK, null) }
    open(R.string.set_theme, settings, words(R.string.theme_light, R.string.theme_dark)) { go.settings(SettingsPage.LOOK, null) }
    open(R.string.language, settings, "Language Dil Язык") { go.settings(SettingsPage.LOOK, SettingsSheet.LANGUAGE) }
    open(R.string.start_on_boot, settings) { go.settings(SettingsPage.PHONE, null) }
    if (UpdateChecker.CAN_CHECK) open(R.string.upd_tell, settings, words(R.string.check_for_updates)) { go.settings(SettingsPage.ABOUT, null) }
    open(R.string.search_tile, settings) { go.settings(SettingsPage.PHONE, null) }

    rules.rules.forEach { rule ->
        items += SearchItem(rule.keyword, rulesPlace, onOpen = {
            go.tab(1)
            rulesViewModel.editingRule = rule
            rulesViewModel.isEditScreenOpen = true
        })
    }
    if (hasGestures) gestures.gestures.forEach { gesture ->
        items += SearchItem(gesture.name, gesturesPlace, onOpen = {
            go.tab(2)
            if (gesture.isNoiseProfile) gesturesViewModel.isMovementCancellingScreenOpen = true
            else gesturesViewModel.editingFlowForGesture = gesture
        })
    }
    return items
}
