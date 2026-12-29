package com.benegedeniz.budsdynamiceq.ui.settings

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.ui.kit.FlatSheet
import com.benegedeniz.budsdynamiceq.ui.kit.shoot
import com.benegedeniz.budsdynamiceq.ui.kit.show
import org.junit.Assert.assertEquals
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
    private var view by mutableStateOf(SettingsView(ignored = setOf("a", "b")))

    private fun settings(dark: Boolean = false, update: Boolean = false) = rule.show(dark = dark) { SettingsContent(view, { view = it }, "1.9.0", update, false, true, {}, {}, {}, {}, {}) }

    // Tall enough for the whole page: scrolling to a row never ends while the test holds the clock.
    @Test @Config(qualifiers = "w412dp-h1500dp-xhdpi")
    fun choosing() {
        settings(update = true)
        rule.shoot("settings")
        rule.onNodeWithText("Dark").performClick()
        assertEquals(2, view.theme)
        rule.onNodeWithText("Every mode in turn").performClick()
        assertEquals(3, view.tile)
    }

    @Test fun dark() {
        settings(dark = true)
        rule.shoot("settings-dark")
    }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun smallRussian() {
        settings()
        rule.shoot("settings-ru-small")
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
        rule.show(dark = true) { FlatSheet("Budzy has an update", "You have 1.9.0, the new one is 2.0.0") { Changes("## New\n- **Every screen** redesigned\n* 46 earbud colors, see [the list](https://x.y)\n") } }
        rule.shoot("update-dark")
        rule.onNodeWithText("Every screen redesigned").assertExists()
    }

    @Test fun releaseNotesLoseTheirMarkup() = assertEquals(listOf("One", "Two here", "Plain"), changesIn("# 2.0\r\n\r\n- One\r\n1. Two [here](u)\r\nPlain"))

    @Test fun about() {
        rule.show { AboutScreen(BudsFinish.BUDS_2_PRO_VIOLET, {}) }
        rule.shoot("about")
    }
}
