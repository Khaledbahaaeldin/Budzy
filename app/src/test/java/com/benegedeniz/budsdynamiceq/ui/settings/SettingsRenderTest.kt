package com.benegedeniz.budsdynamiceq.ui.settings

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.ui.home.wornBuds
import com.benegedeniz.budsdynamiceq.ui.kit.FlatSheet
import com.benegedeniz.budsdynamiceq.ui.kit.pass
import com.benegedeniz.budsdynamiceq.ui.kit.shoot
import com.benegedeniz.budsdynamiceq.ui.kit.show
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsRenderTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private var ui by mutableStateOf(SettingsUi(SettingsView(ignored = setOf("a", "b")), wornBuds.copy(savedDeviceMac = "00:11:22:33:44:55"), version = "1.0.0"))
    private var page by mutableStateOf<SettingsPage?>(null)
    private var sheet by mutableStateOf<SettingsSheet?>(null)

    private fun settings(dark: Boolean = false, actions: SettingsActions = SettingsActions(onView = { ui = ui.copy(view = it) })) =
        rule.show(dark = dark) { SettingsContent(ui, actions, page, { page = it }, sheet, { sheet = it }, {}) }

    private fun open(to: SettingsPage?) {
        page = to
        rule.pass(1500)
    }

    @Test @Config(qualifiers = "w412dp-h1100dp-xhdpi")
    fun tiles() {
        settings()
        rule.shoot("settings")
        rule.onNodeWithContentDescription("Dark").performClick()
        rule.pass(300)
        assertEquals(2, ui.view.theme)
        // The switch on a tile changes the setting and leaves the tile closed.
        rule.onNodeWithContentDescription("Start when earbuds connect").performClick()
        rule.pass(300)
        assertEquals(!SettingsView().startsOnConnect, ui.view.startsOnConnect)
        assertNull(page)
        rule.onNodeWithTag("tile_RULES").performClick()
        rule.pass(1500)
        assertEquals(SettingsPage.RULES, page)
        rule.onNodeWithText("Clear saved genres").assertExists()
    }

    @Test fun opening() {
        settings()
        page = SettingsPage.CALLS
        rule.waitForIdle()
        repeat(4) {
            rule.mainClock.advanceTimeBy(48)
            rule.shoot("settings-opening-$it")
        }
        open(null)
        rule.shoot("settings-closed-again")
    }

    @Test @Config(qualifiers = "w412dp-h1300dp-xhdpi")
    fun pages() {
        settings()
        for (each in SettingsPage.entries) {
            open(each)
            rule.shoot("settings-page-${each.name.lowercase()}")
        }
    }

    @Test @Config(qualifiers = "w412dp-h1300dp-xhdpi")
    fun pagesDark() {
        settings(dark = true)
        rule.shoot("settings-dark")
        for (each in SettingsPage.entries) {
            open(each)
            rule.shoot("settings-page-${each.name.lowercase()}-dark")
        }
    }

    @Test @Config(qualifiers = "w412dp-h1900dp-xhdpi")
    fun choosingOnPages() {
        settings()
        open(SettingsPage.PHONE)
        rule.onNodeWithText("Every mode in turn").performClick()
        assertEquals(3, ui.view.tile)
        open(SettingsPage.LOOK)
        rule.onNodeWithText("Language").performClick()
        rule.pass(900)
        assertEquals(SettingsSheet.LANGUAGE, sheet)
        rule.shoot("settings-languages")
    }

    @Test @Config(qualifiers = "w412dp-h1300dp-xhdpi")
    fun ldacIsThereOnlyForPairsThatHaveIt() {
        var asked: Boolean? = null
        settings(actions = SettingsActions(onLdac = { asked = it }))
        open(SettingsPage.BUDS)
        rule.onNodeWithText("LDAC").assertDoesNotExist()
        ui = ui.copy(buds = wornBuds.copy(connectedModel = BudsModel.SOUNDCORE_LIBERTY_5, effectiveModel = BudsModel.SOUNDCORE_LIBERTY_5, savedDeviceMac = "00:11:22:33:44:55"), ldac = false)
        rule.pass(900)
        rule.shoot("settings-liberty-5")
        rule.onNodeWithText("LDAC").performClick()
        assertEquals(true, asked)
    }

    @Test @Config(qualifiers = "w412dp-h1300dp-xhdpi")
    fun aCrashCanBeShared() {
        var shared = 0
        settings(actions = SettingsActions(onShareCrash = { shared++ }))
        open(SettingsPage.ABOUT)
        rule.onNodeWithText("Share the last crash").assertDoesNotExist()
        ui = ui.copy(hasCrashed = true)
        rule.pass(600)
        rule.shoot("settings-crash")
        rule.onNodeWithText("Share the last crash").performClick()
        assertEquals(1, shared)
    }

    @Test @Config(qualifiers = "w412dp-h1300dp-xhdpi")
    fun updateNoticesCanBeTurnedOff() {
        settings()
        open(SettingsPage.ABOUT)
        rule.shoot("settings-about-updates")
        rule.onNodeWithText("Tell me about updates").performClick()
        assertEquals(false, ui.view.tellsUpdates)
        ui = ui.copy(canCheck = false)
        rule.pass(600)
        rule.onNodeWithText("Tell me about updates").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "w412dp-h1100dp-xhdpi")
    fun nothingConnected() {
        ui = SettingsUi(version = "1.0.0", hasUpdate = true)
        settings()
        rule.shoot("settings-disconnected")
        open(SettingsPage.BUDS)
        rule.onNodeWithText("Connect").assertExists()
        rule.shoot("settings-page-buds-disconnected")
    }

    @Test fun onlyWhatTheEarbudsHave() {
        fun pagesOf(model: BudsModel): Boolean {
            ui = ui.copy(buds = wornBuds.copy(connectedModel = model, effectiveModel = model))
            rule.pass(300)
            return rule.onAllNodesWithTag("tile_CALLS").fetchSemanticsNodes().isNotEmpty()
        }
        settings()
        for (model in BudsModel.entries) {
            val hasCalls = model.supportsInEarForCalls || model.supportsAmbientDuringCalls || model.supportsDoubleTapEdge
            assertEquals(model.name, hasCalls, pagesOf(model))
            rule.shoot("settings-model-${model.name.lowercase()}")
        }
    }

    @Test @Config(qualifiers = "ru-w360dp-h1300dp-xhdpi", fontScale = 1.3f)
    fun smallRussian() {
        settings()
        rule.shoot("settings-ru-small")
        open(SettingsPage.NOISE)
        rule.shoot("settings-ru-small-noise")
    }

    @Test @Config(qualifiers = "tr-w360dp-h900dp-xhdpi")
    fun smallTurkish() {
        settings()
        rule.shoot("settings-tr-small")
    }

    @Test fun language() {
        rule.show { FlatSheet("Language") { LanguageList("system") {} } }
        rule.shoot("language")
    }

    @Test fun ignoring() {
        var ignored by mutableStateOf(setOf("b"))
        val players = listOf("a" to "Music", "b" to "Podcasts", "c" to "Radio").map { Player(it.first, it.second, null) }
        rule.show { FlatSheet("Ignored players", "Rules do nothing while these apps are playing.", scrolls = false) { PlayerList(players, ignored) { ignored = it } } }
        rule.shoot("ignored")
        rule.onNodeWithText("Radio").performClick()
        assertEquals(setOf("b", "c"), ignored)
    }

    @Test fun update() {
        rule.show(dark = true) { FlatSheet("Budzy has an update", "You have 1.0.0, the new one is 1.1.0") { Changes("## New\n- **Every screen** redesigned\n* 46 earbud colors, see [the list](https://x.y)\n") } }
        rule.shoot("update-dark")
        rule.onNodeWithText("Every screen redesigned").assertExists()
    }

    @Test fun releaseNotesLoseTheirMarkup() = assertEquals(listOf("One", "Two here", "Plain"), changesIn("# 2.0\r\n\r\n- One\r\n1. Two [here](u)\r\nPlain"))
}
