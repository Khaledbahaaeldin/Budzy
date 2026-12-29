package com.benegedeniz.budsdynamiceq.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventInput
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.di.ServiceLocator
import com.benegedeniz.budsdynamiceq.ui.theme.BudsDynamicEQTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class BackTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val state by lazy { ServiceLocator.provideDeviceStateRepository(RuntimeEnvironment.getApplication()) }

    private var showUpdate by mutableStateOf(false)

    private fun start() {
        ServiceLocator.provideBudsController(RuntimeEnvironment.getApplication())
        state.connectedModel.value = BudsModel.SOUNDCORE_LIBERTY_5
        state.savedDeviceMac.value = "A4:C1:38:4E:09:D3"
        state.savedFinish.value = BudsFinish.SOUNDCORE_LIBERTY_5_BLACK
        state.isConnected.value = true
        rule.mainClock.autoAdvance = false
        rule.setContent { BudsDynamicEQTheme(darkTheme = true, dynamicColor = false) { Surface { MainScreen(false, showUpdate) { showUpdate = false } } } }
        repeat(20) {
            rule.waitForIdle()
            Thread.sleep(10)
            rule.mainClock.advanceTimeBy(96)
        }
    }

    @After fun end() {
        state.isConnected.value = false
        state.connectedModel.value = BudsModel.UNKNOWN
        state.savedDeviceMac.value = null
        state.savedFinish.value = null
    }

    private fun pass(ms: Long) {
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun back(ms: Long) {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        pass(ms)
    }

    private fun openEqualizer() {
        rule.onNodeWithTag("equalizer_tile").performClick()
        pass(1500)
    }

    @Test
    fun aPressBeforeAPageWasOpenedNoLongerCounts() {
        start()
        back(100)
        openEqualizer()
        back(1500)
        assertEquals(0, rule.onAllNodesWithText("Less treble").fetchSemanticsNodes().size)
        back(100)
        assertFalse("one press on Home must not close the app", rule.activity.isFinishing)
        back(100)
        assertTrue("two in a row still do", rule.activity.isFinishing)
    }

    @Test
    fun hurriedPressesOnlyCloseThePage() {
        start()
        rule.onNodeWithContentDescription("Settings").performClick()
        pass(1500)
        repeat(4) { back(48) }
        assertFalse(rule.activity.isFinishing)
    }

    @Test
    fun theUpdateNoticeOpensTheSettings() {
        start()
        openEqualizer()
        showUpdate = true
        pass(1500)
        rule.onNodeWithTag("tile_ABOUT").assertExists()
        assertFalse("it opens once, not each time the screen comes back", showUpdate)
        back(1500)
        assertEquals(0, rule.onAllNodesWithTag("tile_ABOUT").fetchSemanticsNodes().size)
    }

    /** Some phones keep reporting a back swipe after the window it began on has gone. Older versions of the library crash on it. */
    @Test
    fun aLateBackSwipeDoesNotCrash() {
        val swipe = object : NavigationEventInput() {
            fun late() {
                dispatchOnBackStarted(NavigationEvent())
                dispatchOnBackProgressed(NavigationEvent())
                dispatchOnBackCancelled()
                dispatchOnBackCompleted()
            }
        }
        NavigationEventDispatcher().apply {
            addInput(swipe)
            removeInput(swipe)
        }
        swipe.late()
    }
}
