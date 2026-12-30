package com.benegedeniz.budsdynamiceq.ui.sound

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.EarCurves
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.Recordings
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.SoundcoreStatus
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.hearIdWith
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.ui.kit.pass
import com.benegedeniz.budsdynamiceq.ui.kit.shoot
import com.benegedeniz.budsdynamiceq.ui.kit.show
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
@Config(sdk = [35], application = Application::class, qualifiers = "w412dp-h915dp-xhdpi")
class HearIdScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val recorded = SoundcoreStatus.read(Recordings.LIBERTY_5)!!
    private val tested = listOf(25, 10, -5, -1, 19, 27, 23, 30)
    private val same = EarCurves(tested, tested)
    private var status by mutableStateOf(with(same))
    private val asked = mutableListOf<EarCurves?>()
    private var copied = ""
    private var tests = 0
    private var isShown by mutableStateOf(true)

    private fun with(curves: EarCurves?, on: Boolean = true) = recorded.copy(hearId = recorded.hearIdWith(curves)!!.also { it[0] = if (on) 1 else 0 })

    private fun show(dark: Boolean = false, isConnected: Boolean = true) = rule.show(dark = dark) {
        if (isShown) HearIdContent(status, isConnected, "Soundcore Liberty 5", BudsFinish.SOUNDCORE_LIBERTY_5_BLUE, {}, {
            asked += it
            status = status.copy(hearId = status.hearIdWith(it))
        }, { copied = it }, { tests++ }, {})
    }

    private fun band(ear: String, hz: String) = rule.onNodeWithContentDescription("$ear ear, $hz Hz band")
    private fun gain(ear: String, hz: String) = band(ear, hz).fetchSemanticsNode().config[SemanticsProperties.StateDescription]
    private fun set(ear: String, hz: String, gain: Float) {
        band(ear, hz).performSemanticsAction(SemanticsActions.SetProgress) { it(gain) }
        rule.pass(700)
    }

    /** Where the handle of a band is, from the middle of its column. */
    private fun drag(ear: String, hz: String, gain: Int, by: Float) = band(ear, hz).performTouchInput {
        down(Offset(centerX, height * (.5f - gain / 60f * .42f)))
        repeat(4) { moveBy(Offset(0f, by / 4)) }
        up()
    }

    @Test fun eachEarMovesOnItsOwn() {
        show()
        rule.shoot("hearid-yours")
        drag("Left", "100", 25, by = -60f)
        rule.pass(900)
        val changed = asked.single()!!
        assertTrue("$changed", changed.left[0] > 30 && changed.left[0] % 5 == 0)
        assertEquals(tested.drop(1), changed.left.drop(1))
        assertEquals(tested, changed.right)
        rule.onNodeWithContentDescription("Undo").performClick()
        rule.pass(700)
        assertEquals("one drag is one step", same, asked.last())
        rule.onNodeWithContentDescription("Undo").assertIsNotEnabled()
    }

    @Test fun aFingerBesideTheCurveScrolls() {
        show()
        band("Left", "13k").performTouchInput {
            down(Offset(centerX, height * .95f))
            moveBy(Offset(0f, -40f))
            up()
        }
        rule.pass(700)
        assertEquals(emptyList<Any>(), asked)
    }

    @Test fun bothEarsMoveTogether() {
        show()
        set("Right", "100", 45f)
        assertEquals("+2.5 dB" to "+4.5 dB", gain("Left", "100") to gain("Right", "100"))
        rule.onNodeWithText("Move both ears together").performScrollTo().performClick()
        set("Left", "100", 40f)
        assertEquals("+4 dB" to "+6 dB", gain("Left", "100") to gain("Right", "100"))
        rule.shoot("hearid-both")
        rule.onNodeWithText("Start over").performScrollTo().performClick()
        rule.pass(700)
        assertEquals(same, asked.last())
        rule.onNodeWithText("Start over").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Undo").performClick()
        rule.pass(700)
        assertEquals("+4 dB" to "+6 dB", gain("Left", "100") to gain("Right", "100"))
    }

    @Test fun theOriginalIsOnlyForLooking() {
        status = with(null)
        show()
        rule.shoot("hearid-original")
        assertTrue(SemanticsActions.SetProgress !in band("Left", "100").fetchSemanticsNode().config)
        rule.onNodeWithText("Start over").assertDoesNotExist()
        rule.onNodeWithText("Budzy never changes it.", substring = true).assertExists()
        rule.onNodeWithText("Yours").performClick()
        rule.pass(700)
        assertEquals(listOf<EarCurves?>(same), asked)
        set("Left", "100", 0f)
        rule.onNodeWithText("Original").performClick()
        rule.pass(700)
        assertEquals("Original", null, asked.last())
        assertEquals("+2.5 dB", gain("Left", "100"))
        rule.onNodeWithText("Yours").performClick()
        rule.pass(700)
        assertEquals("yours was kept", "0 dB", gain("Left", "100"))
    }

    @Test fun leavingAtOnceKeepsTheLastChange() {
        show()
        band("Left", "100").performSemanticsAction(SemanticsActions.SetProgress) { it(-20f) }
        isShown = false
        rule.pass(300)
        assertEquals(-20, asked.single()!!.left[0])
    }

    @Test fun aRefusedChangeGoesBackAndSaysSo() {
        show()
        set("Left", "100", -30f)
        status = with(same).copy(isHearIdRefused = true)
        rule.pass(700)
        assertEquals("+2.5 dB", gain("Left", "100"))
        rule.shoot("hearid-refused")
        rule.onNodeWithText("Your earbuds did not keep the last change.").assertExists()
    }

    @Test fun offCanBeReadButNotChanged() {
        status = with(same, on = false)
        show(dark = true)
        rule.shoot("hearid-off-dark")
        assertTrue(SemanticsActions.SetProgress !in band("Left", "100").fetchSemanticsNode().config)
        rule.onNodeWithText("Original").assertIsNotEnabled()
        rule.onNodeWithText("Copy profile").performScrollTo().assertIsEnabled()
    }

    @Test fun darkYours() {
        status = with(EarCurves(tested, listOf(-10, 0, 20, 35, 50, 55, 40, 20)))
        show(dark = true)
        rule.shoot("hearid-dark")
    }

    @Test fun aMusicStyleIsOnlyForLooking() {
        status = recorded.copy(hearId = recorded.hearId!!.copyOf().also { it[25] = 2; it[0] = 1 })
        show()
        rule.shoot("hearid-genre")
        rule.onNodeWithText("Yours").assertIsNotEnabled()
        rule.onNodeWithText("music style", substring = true).assertExists()
    }

    @Test fun withoutAProfile() {
        status = recorded.copy(hearId = recorded.hearId!!.copyOf().also { it.fill(-1, 1, 21) })
        show()
        rule.shoot("hearid-none")
        rule.onNodeWithText("No profile yet").assertExists()
    }

    @Test fun theSheetShowsWhatIsCopied() {
        show()
        rule.onNodeWithText("Copy profile").performScrollTo().performClick()
        rule.pass(1200)
        rule.onNodeWithText("Original, Left ear:\n+2.5 +1 -0.5", substring = true).assertExists()
        rule.onNodeWithText("Copy").performClick()
        rule.pass(1200)
        assertEquals(
            "Budzy HearID profile\nSoundcore Liberty 5\nIn use: Yours\nIn dB, from 100 Hz to 12.8 kHz\n",
            copied.lines().take(4).joinToString("\n", postfix = "\n"),
        )
        assertEquals(4, copied.lines().count { it == "+2.5 +1 -0.5 -0.1 +1.9 +2.7 +2.3 +3" })
    }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun smallRussian() {
        show()
        rule.shoot("hearid-ru")
        // performScrollTo never ends when it really has to scroll while the clock is held.
        rule.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 5000f) }
        rule.pass(900)
        rule.onNodeWithText("Сбросить").assertIsDisplayed()
        rule.shoot("hearid-ru-end")
    }

    @Test fun aFreshChangeGoesOutBeforeTheHearingTest() {
        show()
        band("Left", "100").performSemanticsAction(SemanticsActions.SetProgress) { it(-20f) }
        rule.pass(96)
        assertEquals(emptyList<Any>(), asked)
        rule.onNodeWithText("Hearing test").performScrollTo().performClick()
        assertEquals(1, tests)
        assertEquals(-20, asked.single()!!.left[0])
    }
}
