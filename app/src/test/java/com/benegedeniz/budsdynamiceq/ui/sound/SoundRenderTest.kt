package com.benegedeniz.budsdynamiceq.ui.sound

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.HearIdState
import com.benegedeniz.budsdynamiceq.data.model.CustomEqualizer
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.FitTestResult
import com.benegedeniz.budsdynamiceq.ui.kit.pass
import com.benegedeniz.budsdynamiceq.ui.kit.shoot
import com.benegedeniz.budsdynamiceq.ui.kit.show
import com.benegedeniz.budsdynamiceq.ui.search.SearchItem
import com.benegedeniz.budsdynamiceq.ui.search.SearchPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SoundRenderTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val flat = listOf(CustomEqualizer.FLAT, CustomEqualizer.FLAT, CustomEqualizer.FLAT)
    private var preset by mutableStateOf(EqPreset.BASS_BOOST)
    private var custom by mutableStateOf(flat)

    @Test fun presetsMoveTheCurve() {
        rule.show { EqualizerContent(preset, custom, false, true, false, { preset = it }, { _, _ -> }, {}) }
        rule.shoot("eq")
        rule.onNodeWithText("Treble boost").performClick()
        rule.pass(200)
        rule.shoot("eq-moving")
        assertEquals(EqPreset.TREBLE_BOOST, preset)
    }

    @Test fun draggingSavesACustomCurve() {
        preset = EqPreset.CUSTOM_1
        var saves = 0
        rule.show(dark = true) { EqualizerContent(preset, custom, true, true, false, { preset = it }, { _, bands -> saves++; custom = listOf(bands) + custom.drop(1) }, {}) }
        rule.onNodeWithContentDescription("${CustomEqualizer.BAND_LABELS[1]} Hz band").performTouchInput {
            down(center)
            moveBy(androidx.compose.ui.geometry.Offset(0f, -60f))
            moveBy(androidx.compose.ui.geometry.Offset(0f, -60f))
            up()
        }
        rule.pass(900)
        assertTrue("band ${custom[0]}", custom[0][1] > 0)
        assertEquals("one save for one drag", 1, saves)
        rule.onNodeWithContentDescription("${CustomEqualizer.BAND_LABELS[7]} Hz band").performSemanticsAction(SemanticsActions.SetProgress) { it(-5f) }
        rule.pass(900)
        assertEquals(-5, custom[0][7])
        rule.shoot("eq-custom-dark")
    }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun equalizerSmallRussian() {
        rule.show { EqualizerContent(EqPreset.TREBLE_BOOST, flat, true, true, true, {}, { _, _ -> }, {}) }
        rule.shoot("eq-ru-small")
    }

    @Test fun balance() {
        var value by mutableIntStateOf(18)
        rule.show { BalanceContent(value, true, true, { value = it }, {}, {}) }
        rule.shoot("balance")
        rule.onNodeWithText("Center").performClick()
        rule.pass(900)
        assertEquals(CENTER, value)
        rule.onNodeWithText("Centered").assertExists()
    }

    @Test @Config(qualifiers = "tr-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun balanceSmallTurkish() {
        rule.show(dark = true) { BalanceContent(6, true, false, {}, {}, {}) }
        rule.shoot("balance-tr-small")
    }

    @Test fun hearingTest() {
        var step by mutableStateOf(HearingStep.INTRO)
        var gain = .5f
        var heard by mutableStateOf(1f)
        rule.show {
            HearingTestContent(step, 18, heard, false, true, { step = HearingStep.LEFT }, { heard = gain }, {
                if (gain > .88f) false else { step = if (step == HearingStep.LEFT) HearingStep.RIGHT else HearingStep.RESULT; true }
            }, {}, {})
        }
        rule.shoot("hearing-1")
        rule.onNodeWithText("Start test").performClick()
        rule.pass(900)
        rule.shoot("hearing-2")
        rule.onNodeWithText("Hold").performTouchInput { down(center) }
        rule.pass(900)
        rule.shoot("hearing-3")
        rule.onNodeWithText("Listening").performTouchInput { up() }
        rule.pass(900)
        assertEquals(HearingStep.RIGHT, step)
        gain = .95f
        rule.onNodeWithText("Hold").performTouchInput { down(center); up() }
        rule.pass(500)
        assertEquals("too short to count", HearingStep.RIGHT, step)
        rule.shoot("hearing-4")
        step = HearingStep.RESULT
        rule.pass(900)
        rule.shoot("hearing-5")
        step = HearingStep.STOPPED
        rule.pass(900)
        rule.shoot("hearing-6")
    }

    @Test fun balanceFavoursTheWeakerEar() {
        assertEquals(CENTER, balanceFor(.4f, .4f))
        assertTrue(balanceFor(.6f, .3f) < CENTER)
        assertTrue(balanceFor(.3f, .6f) > CENTER)
    }

    @Test fun fitTest() {
        var testing by mutableStateOf(false)
        var left by mutableStateOf(FitTestResult.UNKNOWN)
        var right by mutableStateOf(FitTestResult.UNKNOWN)
        rule.show { FitTestContent(true, true, left, right, testing, { testing = true }, { testing = false }, {}) }
        rule.shoot("fit-1")
        rule.onNodeWithText("Start test").performClick()
        rule.pass(1500)
        rule.shoot("fit-2")
        testing = false
        left = FitTestResult.GOOD
        right = FitTestResult.BAD
        rule.pass(1200)
        rule.shoot("fit-3")
    }

    @Test fun fitTestNeedsBoth() {
        rule.show(dark = true) { FitTestContent(true, false, FitTestResult.UNKNOWN, FitTestResult.UNKNOWN, false, {}, {}, {}) }
        rule.shoot("fit-out-dark")
        rule.onNodeWithText("Start test").assertIsNotEnabled()
    }

    @Test fun findEarbuds() {
        var beeping by mutableStateOf(false)
        var muted by mutableStateOf(false)
        rule.show { FindContent(beeping, false, false, false, muted, { beeping = !beeping }, {}, { muted = it }, {}) }
        rule.shoot("find-1")
        rule.onNodeWithText("Start").performClick()
        rule.onNodeWithText("Right").performClick()
        rule.pass(1500)
        assertTrue(muted)
        rule.shoot("find-2")
    }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun findWornSmallRussian() {
        rule.show(dark = true) { FindContent(false, true, false, false, true, {}, {}, {}, {}) }
        rule.shoot("find-ru-small")
    }

    @Test fun search() {
        var opened = 0
        val items = listOf(
            SearchItem("Equalizer", "Sound") { opened++ }, SearchItem("Sound balance", "Sound"), SearchItem("Fit test", "Sound"), SearchItem("Find earbuds", "Sound"),
            SearchItem("Conversation detection", "Home", isOn = true, onSwitch = {}), SearchItem("Language", "Settings"),
        )
        rule.show { SearchPage(items, {}, autoFocus = false) }
        rule.shoot("search-1")
        rule.onNodeWithContentDescription("Search settings").performTextInput("so")
        rule.pass(400)
        rule.shoot("search-2")
        rule.onNodeWithText("Equalizer").performClick()
        assertEquals(1, opened)
        rule.onNodeWithContentDescription("Search settings").performTextInput("xq")
        rule.pass(400)
        rule.shoot("search-3")
    }

    private fun soundcore(hearId: Boolean, dark: Boolean = false) = rule.show(dark = dark) {
        EqualizerContent(preset, flat, false, true, false, { preset = it }, { _, _ -> }, {}, model = BudsModel.SOUNDCORE_LIBERTY_4_NC, isHearIdOn = hearId)
    }

    @Test fun hearIdNoteOnlyWhenOn() {
        preset = EqPreset.ROCK
        soundcore(hearId = true)
        rule.shoot("eq-soundcore")
        rule.onNodeWithText("HearID is on.", substring = true).assertExists()
    }

    @Test fun soundcoreHasItsOwnPresets() {
        preset = EqPreset.ROCK
        soundcore(hearId = false, dark = true)
        rule.shoot("eq-soundcore-dark")
        rule.onNodeWithText("HearID", substring = true).assertDoesNotExist()
        rule.onNodeWithText("Buds3 or newer", substring = true).assertDoesNotExist()
        rule.onNodeWithText("Dynamic").assertDoesNotExist()
        rule.onNodeWithText("Your default").assertDoesNotExist()
        rule.onNodeWithText("Jazz").performClick()
        assertEquals(EqPreset.JAZZ, preset)
        assertEquals(8, CustomEqualizer.previewBands(EqPreset.ROCK, CustomEqualizer.FLAT, BudsModel.SOUNDCORE_P20I).size)
        assertTrue(CustomEqualizer.previewBands(EqPreset.ROCK, CustomEqualizer.FLAT, BudsModel.SOUNDCORE_P20I).any { it != 0 })
        assertEquals(9, CustomEqualizer.previewBands(EqPreset.BASS_BOOST, CustomEqualizer.FLAT, BudsModel.BUDS_2_PRO).size)
    }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun soundcoreSmallRussian() {
        preset = EqPreset.SMALL_SPEAKERS
        soundcore(hearId = true)
        rule.shoot("eq-soundcore-ru")
    }

    private fun liberty5(state: HearIdState?, isOn: Boolean, dark: Boolean = false, onHearId: (Boolean) -> Unit = {}, onPage: () -> Unit = {}) = rule.show(dark = dark) {
        EqualizerContent(
            preset, flat, false, true, false, { preset = it }, { _, _ -> }, {}, model = BudsModel.SOUNDCORE_LIBERTY_5,
            isHearIdOn = isOn, hearId = state, onHearId = onHearId, onHearIdPage = onPage,
        )
    }

    private val hearIdSwitch get() = rule.onNode(androidx.compose.ui.test.hasContentDescription("HearID") and androidx.compose.ui.test.isToggleable())

    @Test fun hearIdHasASwitchAndAPage() {
        preset = EqPreset.ROCK
        var asked: Boolean? = null
        var opened = 0
        liberty5(HearIdState.READY, isOn = false, onHearId = { asked = it }) { opened++ }
        rule.shoot("eq-hearid-off")
        hearIdSwitch.performClick()
        assertEquals(true to 0, asked to opened)
        rule.onNodeWithText("See and change your profile").performClick()
        assertEquals(1, opened)
    }

    @Test fun hearIdOnSaysWhatAPresetDoes() {
        preset = EqPreset.ROCK
        liberty5(HearIdState.READY, isOn = true, dark = true)
        rule.shoot("eq-hearid-on")
        rule.onNodeWithText("Choosing a preset turns HearID off.").assertExists()
    }

    @Test fun hearIdWithoutAProfileCannotGoOn() {
        preset = EqPreset.ROCK
        var opened = 0
        liberty5(HearIdState.NONE, isOn = false) { opened++ }
        rule.shoot("eq-hearid-none")
        hearIdSwitch.assertIsNotEnabled()
        rule.onNodeWithText("No profile yet").performClick()
        assertEquals(1, opened)
    }

    @Test fun hearIdForAGenreCanOnlyGoOff() {
        preset = EqPreset.ROCK
        val asked = mutableListOf<Boolean>()
        liberty5(HearIdState.GENRE, isOn = true, onHearId = { asked += it })
        hearIdSwitch.performClick()
        assertEquals(listOf(false), asked)
        rule.onNodeWithText("Music style").assertExists()
    }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun hearIdSmallRussian() {
        preset = EqPreset.SMALL_SPEAKERS
        liberty5(HearIdState.GENRE, isOn = true)
        rule.shoot("eq-hearid-ru")
    }
}
