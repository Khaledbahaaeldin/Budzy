package com.benegedeniz.budsdynamiceq.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.benegedeniz.budsdynamiceq.ui.main.MainScreen
import com.benegedeniz.budsdynamiceq.ui.theme.BudsDynamicEQTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The real screens and view models around Home, with no earbuds paired. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class HomeInAppTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val stage by lazy { HomeStage(rule) }

    private fun open(dark: Boolean) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            BudsDynamicEQTheme(darkTheme = dark, dynamicColor = false) {
                Surface(color = MaterialTheme.colorScheme.background) { MainScreen() }
            }
        }
        rule.mainClock.advanceTimeBy(1500)
    }

    @Test
    fun rulesTabOpensFromTheBar() {
        open(dark = false)
        rule.onNodeWithText("Connect").assertIsDisplayed()
        stage.shoot("app-home")
        rule.onNode(hasText("Rules") and hasAnyAncestor(hasTestTag("nav_bar")), useUnmergedTree = true).performClick()
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithContentDescription("Add").assertIsDisplayed()
        stage.shoot("app-rules")
    }

    @Test
    fun settingsOpenFromTheHeader() {
        open(dark = true)
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.mainClock.advanceTimeBy(1500)
        stage.shoot("app-settings-dark")
        rule.onNodeWithTag("tile_LOOK").performClick()
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithText("Vibrate", substring = true).assertExists()
        // Back closes the page first and the settings after that.
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithTag("page_LOOK").assertDoesNotExist()
        rule.onNodeWithTag("tile_LOOK").assertIsDisplayed()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithTag("tile_LOOK").assertDoesNotExist()
    }
}
