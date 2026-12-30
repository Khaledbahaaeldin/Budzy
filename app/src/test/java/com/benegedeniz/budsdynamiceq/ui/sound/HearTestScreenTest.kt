package com.benegedeniz.budsdynamiceq.ui.sound

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import com.benegedeniz.budsdynamiceq.audio.HearingTest
import com.benegedeniz.budsdynamiceq.audio.HearingTones
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.EarCurves
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.Recordings
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.SoundcoreStatus
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.hearIdProfile
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.hearIdWith
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.ui.kit.pass
import com.benegedeniz.budsdynamiceq.ui.kit.shoot
import com.benegedeniz.budsdynamiceq.ui.kit.show
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class HearTestScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    /** Stands in for the phone's sound, with the time since a tone began set by the test. */
    private class Tones : HearingTones {
        override var seconds = -1f
        override var isUndisturbed = true
        var isOpen = false
        val played = mutableListOf<Pair<Int, Int>>()
        override fun open() = true.also { isOpen = true }
        override fun play(ear: Int, hz: Int, waitSeconds: Float) {
            assertTrue("$waitSeconds", waitSeconds in .9f..3.1f)
            played += ear to hz
            seconds = -waitSeconds
        }
        override fun quiet() { seconds = -1f }
        override fun close() { isOpen = false }
    }

    private val tones = Tones()
    private val recorded = SoundcoreStatus.read(Recordings.LIBERTY_5)!!
    private val before = recorded.copy(hearId = recorded.hearId!!.copyOf().also { it[0] = 0 })
    private var status by mutableStateOf<SoundcoreStatus?>(before)
    private var isWorn by mutableStateOf(true)
    private val tried = mutableListOf<EarCurves?>()
    private var kept: Boolean? = null
    private var isLeft = false
    private var accepts = true

    private fun use(curves: EarCurves?) {
        val profile = if (curves == null) before.hearId else before.hearIdWith(curves)!!.also { it[0] = 1 }
        status = before.copy(hearId = profile, isHearIdWaiting = true)
    }

    private fun confirm() {
        status = if (accepts) status!!.copy(isHearIdWaiting = false) else before.copy(isHearIdRefused = true)
        rule.pass(700)
    }

    private fun show(dark: Boolean = false) = rule.show(dark = dark) {
        HearTestFlow(
            status, isWorn, BudsFinish.SOUNDCORE_LIBERTY_5_BLUE, false, tones,
            onStart = { use(EarCurves.EVEN) }, onTry = { tried += it; use(it) }, onFinish = { if (kept != true) kept = it }, onPlayPause = {}, onBack = { isLeft = true },
        )
    }

    private fun click(text: String) {
        rule.onNodeWithText(text).performClick()
        rule.pass(700)
    }

    private fun start() {
        click("Start test")
        rule.onNodeWithText("Getting your earbuds ready").assertExists()
        assertFalse("no tone before the earbuds are even", tones.isOpen)
        confirm()
    }

    private fun hear(at: Float) {
        tones.seconds = at
        rule.onNodeWithContentDescription("Tap when you hear it").performClick()
        rule.pass(500)
    }

    /** Every tone at the level where it is usually heard, with [extra] dB for the last two of the left ear. */
    private fun answerAll(extra: Float = 0f) {
        val usual = listOf(4, 2, 2, -4, 6, 12)
        for (ear in 0..1) {
            usual.forEachIndexed { i, dB -> hear(4f + (dB + if (ear == 0 && i >= 4) extra else 0f) / 5) }
            if (ear == 0) {
                rule.pass(400)
                rule.shoot("hear-swap")
                click("Continue")
            }
        }
        rule.pass(700)
    }

    @Test fun fromTheFirstToneToAKeptProfile() {
        show()
        rule.shoot("hear-intro")
        start()
        rule.shoot("hear-tone")
        answerAll(extra = 8f)
        assertEquals((0..1).flatMap { ear -> HearingTest.TONES.map { ear to it } }, tones.played)
        assertFalse(tones.isOpen)
        rule.onNodeWithText("Your left ear gets more", substring = true).assertExists()
        rule.shoot("hear-result")
        assertEquals(emptyList<Any>(), tried)
        click("Listen")
        val mine = EarCurves(listOf(0, 0, 0, 0, 0, 0, 40, 40), List(8) { 0 })
        assertEquals(listOf<EarCurves?>(mine), tried)
        rule.onNodeWithText("Keep my profile").assertIsNotEnabled()
        confirm()
        rule.shoot("hear-listen")
        click("Before")
        confirm()
        assertEquals(null, tried.last())
        rule.onNodeWithText("Leave it as it was").assertExists()
        rule.onNodeWithText("It becomes Yours", substring = true).assertDoesNotExist()
        rule.shoot("hear-before")
        click("After")
        confirm()
        assertEquals(null, kept)
        click("Keep my profile")
        assertTrue(kept == true && isLeft)
    }

    @Test fun leavingBringsTheOldProfileBack() {
        show()
        start()
        hear(4f)
        click("Stop")
        assertTrue(kept == false && isLeft && !tones.isOpen)
    }

    @Test fun anEarlyTapRepeatsTheTone() {
        show()
        start()
        hear(4f)
        hear(-.5f)
        rule.onNodeWithText("A little early").assertExists()
        rule.shoot("hear-early")
        assertEquals(listOf(400, 800, 800), tones.played.map { it.second })
        rule.onNodeWithContentDescription("Tap when you hear it").performClick()
        rule.onNodeWithContentDescription("Tap when you hear it").performClick()
        rule.pass(500)
        assertEquals("a double tap is one tap", 4, tones.played.size)
    }

    @Test fun aToneNobodyHearsGoesOn() {
        show()
        start()
        tones.seconds = 14f
        rule.pass(500)
        assertEquals(listOf(400, 800), tones.played.map { it.second })
    }

    private fun assertStopped() {
        rule.pass(900)
        rule.onNodeWithText("Test stopped").assertExists()
        assertTrue(kept == false && !tones.isOpen && !isLeft)
    }

    @Test fun aCallStopsIt() {
        show()
        start()
        tones.isUndisturbed = false
        assertStopped()
        rule.shoot("hear-stopped")
        tones.isUndisturbed = true
        click("Start again")
        confirm()
        rule.onNodeWithContentDescription("Tap when you hear it").assertExists()
    }

    @Test fun anEarbudComingOutStopsIt() {
        show()
        start()
        isWorn = false
        assertStopped()
        rule.onNodeWithText("Start again").assertIsNotEnabled()
    }

    @Test fun aLostConnectionStopsIt() {
        show()
        start()
        answerAll()
        status = null
        assertStopped()
    }

    @Test fun leavingTheAppStopsTheTones() {
        show()
        start()
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        assertStopped()
    }

    @Test fun earbudsThatRefuseCannotBeTested() {
        accepts = false
        show()
        start()
        rule.onNodeWithText("The test cannot start").assertExists()
        assertTrue(kept == false && tones.played.isEmpty())
    }

    @Test fun aResultTheEarbudsRefuseCannotBeKept() {
        show()
        start()
        answerAll(extra = 8f)
        click("Listen")
        accepts = false
        confirm()
        rule.onNodeWithText("Your earbuds did not keep the last change.").assertExists()
        rule.onNodeWithText("Keep my profile").assertIsNotEnabled()
    }

    @Test fun dark() {
        show(dark = true)
        start()
        repeat(3) { hear(4f) }
        rule.shoot("hear-tone-dark")
    }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi") fun smallRussian() {
        show()
        rule.shoot("hear-ru-intro")
        rule.onNodeWithText("Начать проверку").performClick()
        rule.pass(300)
        confirm()
        rule.shoot("hear-ru-tone")
        val label = "Нажмите, когда услышите"
        repeat(12) {
            tones.seconds = if (it == 5) 9f else 4f
            rule.onNodeWithContentDescription(label).performClick()
            rule.pass(500)
            if (it == 5) {
                rule.pass(400)
                rule.onNodeWithText("Дальше").performClick()
                rule.pass(700)
            }
        }
        rule.pass(700)
        rule.shoot("hear-ru-result")
        rule.onNodeWithText("Послушать").performClick()
        confirm()
        rule.shoot("hear-ru-listen")
    }
}
