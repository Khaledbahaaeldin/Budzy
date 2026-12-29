package com.benegedeniz.budsdynamiceq.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class HomeInteractionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val stage by lazy { HomeStage(rule) }

    private fun dragHero(fraction: Float) {
        rule.onNodeWithTag("noise_hero").performTouchInput {
            swipe(center, center.copy(x = center.x + width * fraction), durationMillis = 250)
        }
        rule.mainClock.advanceTimeBy(600)
    }

    @Test
    fun tappingAModeAsksForIt() {
        stage.show()
        rule.onNodeWithTag("mode_NOISE_CANCELLATION").assertIsSelected()
        rule.onNodeWithTag("mode_TRANSPARENT").performClick()
        rule.mainClock.advanceTimeBy(100)
        assertEquals(listOf(NoiseControlMode.TRANSPARENT), stage.picked)
    }

    @Test
    fun draggingTheShapeMovesToTheNeighbour() {
        stage.show()
        dragHero(-.35f)
        assertEquals(listOf(NoiseControlMode.TRANSPARENT), stage.picked)
    }

    @Test
    fun draggingTheOtherWayTurnsNoiseControlOff() {
        stage.show()
        dragHero(.35f)
        assertEquals(listOf(NoiseControlMode.OFF), stage.picked)
    }

    /** Holds the shape where [pull] put it, so a test can look before letting go. */
    private fun pullHero(pull: Float) {
        rule.onNodeWithTag("noise_hero").performTouchInput {
            down(center)
            repeat(12) { moveBy(Offset(width * pull / 12, 0f), delayMillis = 25) }
        }
        rule.mainClock.advanceTimeBy(300)
        rule.waitForIdle()
    }

    private fun letGo() {
        rule.onNodeWithTag("noise_hero").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
    }

    private fun startsOff() {
        stage.ui = stage.ui.copy(buds = wornBuds.copy(activeNoiseControl = NoiseControlMode.OFF))
        stage.show()
    }

    @Test
    fun oneSwipeMovesOneModeHoweverLong() {
        startsOff()
        rule.onNodeWithTag("noise_hero").performTouchInput { swipe(Offset(width * .98f, centerY), Offset(width * .02f, centerY), durationMillis = 120) }
        rule.mainClock.advanceTimeBy(600)
        assertEquals(listOf(NoiseControlMode.NOISE_CANCELLATION), stage.picked)
    }

    @Test
    fun theModeShowsBeforeTheFingerLifts() {
        startsOff()
        rule.onNodeWithTag("mode_OFF").assertIsSelected()
        pullHero(-.45f)
        rule.onNodeWithTag("mode_NOISE_CANCELLATION").assertIsSelected()
        rule.onAllNodesWithText("Outside noise is cancelled").assertCountEquals(1)
        assertTrue("nothing is sent yet", stage.picked.isEmpty())
        stage.shoot("swipe-held")
        letGo()
        assertEquals(listOf(NoiseControlMode.NOISE_CANCELLATION), stage.picked)
    }

    @Test
    fun pullingBackKeepsTheMode() {
        startsOff()
        pullHero(-.45f)
        rule.onNodeWithTag("noise_hero").performTouchInput { repeat(12) { moveBy(Offset(width * .45f / 12, 0f), delayMillis = 25) } }
        rule.mainClock.advanceTimeBy(200)
        rule.onNodeWithTag("mode_OFF").assertIsSelected()
        letGo()
        assertTrue(stage.picked.isEmpty())
    }

    @Test
    fun theSwipeCanBeFelt() {
        startsOff()
        pullHero(-.45f)
        assertEquals(listOf(HapticFeedbackType.SegmentTick), stage.felt)
        letGo()
        assertEquals(listOf(HapticFeedbackType.SegmentTick, HapticFeedbackType.GestureThresholdActivate), stage.felt)
    }

    @Test
    fun aRefusedModeIsNotLeftShowing() {
        startsOff()
        pullHero(-.45f)
        letGo()
        rule.mainClock.advanceTimeBy(1500)
        // The earbuds in this test never change their mode.
        rule.onNodeWithTag("mode_OFF").assertIsSelected()
    }

    @Test
    fun nothingChangesWhileTheEarbudsAreOut() {
        stage.ui = stage.ui.copy(buds = wornBuds.copy(placementL = PlacementState.IDLE, placementR = PlacementState.CASE))
        stage.show()
        rule.onNodeWithTag("mode_TRANSPARENT").assertIsNotEnabled()
        dragHero(-.35f)
        assertTrue(stage.picked.isEmpty())
    }

    @Test
    fun pullingDownOpensSearch() {
        var searches = 0
        stage.show(actions = HomeActions(onSearch = { searches++ }))
        rule.onNodeWithTag("home_list").performTouchInput { swipeDown(startY = height * .5f, endY = height * .85f) }
        rule.mainClock.advanceTimeBy(600)
        assertEquals(1, searches)
    }

    @Test
    fun navigationBarSelectsTabs() {
        stage.show()
        rule.onNodeWithText("Rules", useUnmergedTree = true).performClick()
        rule.mainClock.advanceTimeBy(600)
        assertEquals(1, stage.tab)
    }

    @Test
    fun theBadgeOpensWhatCanBeDoneWithTheEarbuds() {
        var asked = 0
        stage.show(actions = HomeActions(onChangeFinish = { asked++ }))
        rule.onNodeWithTag("earbud_badge").performClick()
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("Change color").performClick()
        rule.mainClock.advanceTimeBy(600)
        assertEquals(1, asked)
    }

    @Test
    fun theBadgeLeadsToTheListWhileNothingIsConnected() {
        var asked = 0
        stage.ui = HomeUi()
        stage.show(actions = HomeActions(onSelectDevice = { asked++ }))
        rule.onNodeWithTag("earbud_badge").performClick()
        rule.mainClock.advanceTimeBy(100)
        assertEquals(1, asked)
    }

    @Test
    fun eachBatteryIsReadWithItsSide() {
        stage.show()
        rule.onNode(hasText("84%") and hasText("Left")).assertExists()
        rule.onNode(hasText("79%") and hasText("Right")).assertExists()
        rule.onNode(hasText("62%") and hasText("Case")).assertExists()
    }

    @Test
    fun anUnknownCaseIsLeftOut() {
        stage.ui = stage.ui.copy(buds = wornBuds.copy(batteryCase = 0))
        stage.show()
        rule.onAllNodesWithText("Case").assertCountEquals(0)
    }
}
