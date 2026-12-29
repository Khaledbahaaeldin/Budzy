package com.benegedeniz.budsdynamiceq.ui.home

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.data.repository.SettingsRepository
import com.benegedeniz.budsdynamiceq.ui.theme.BudsDynamicEQTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h640dp-xhdpi", application = android.app.Application::class)
class FinishPickerTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val stage by lazy { HomeStage(rule) }
    private var finish by mutableStateOf(BudsFinish.BUDS_WHITE)

    private fun settle(rounds: Int = 14) = repeat(rounds) {
        Thread.sleep(20)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(120)
    }

    private fun showPicker(dark: Boolean) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            BudsDynamicEQTheme(darkTheme = dark, dynamicColor = false) {
                Surface(Modifier.fillMaxSize()) {
                    FinishPicker(BudsFinish.of(finish.model), finish, BudsFinish.BUDS_2_PRO_GRAPHITE, { finish = it }, {})
                }
            }
        }
    }

    private fun draw(dark: Boolean, finishes: List<BudsFinish>) {
        showPicker(dark)
        for (next in finishes) {
            rule.runOnUiThread { finish = next }
            settle()
            // Guards the picture: it must show the colour it is named after.
            rule.onNodeWithTag("finish_${next.name}").assertIsSelected()
            rule.onNodeWithText(rule.activity.getString(next.nameRes)).assertIsDisplayed()
            stage.shoot("finish-${next.name.lowercase()}-${if (dark) "dark" else "light"}")
        }
    }

    @Test fun firstHalf() = draw(dark = false, BudsFinish.entries.take(23))

    @Test fun secondHalf() = draw(dark = false, BudsFinish.entries.drop(23).filter { it.model.brand == BudsBrand.SAMSUNG })

    @Test fun soundcore() = draw(dark = false, BudsFinish.entries.filter { it.model.brand == BudsBrand.SOUNDCORE })

    @Test
    fun everySoundcorePairStartsBlackAndWhite() {
        val known = BudsModel.entries.filter { it.brand == BudsBrand.SOUNDCORE } - BudsModel.SOUNDCORE_OTHER
        assertEquals(4, known.size)
        for (model in known) {
            val more = if (model == BudsModel.SOUNDCORE_LIBERTY_5) listOf(R.string.finish_blue, R.string.finish_apricot) else emptyList()
            assertEquals("$model", listOf(R.string.finish_black, R.string.finish_white) + more, BudsFinish.of(model).map { it.nameRes })
            assertEquals("the earbuds do not say", emptySet<Int>(), BudsFinish.of(model).flatMap { it.ids }.toSet())
        }
        assertEquals("nothing to pick for a pair we do not know", emptyList<BudsFinish>(), BudsFinish.of(BudsModel.SOUNDCORE_OTHER))
    }

    @Test fun dark() = draw(dark = true, BudsFinish.entries.groupBy { it.model }.values.map { it.last() })

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun smallRussianLargeText() {
        finish = BudsFinish.BUDS_PLUS_THOM_BROWNE
        showPicker(dark = false)
        settle()
        stage.shoot("finish-small-ru-large")
    }

    @Test
    fun startsOnTheReportedColourAndSavesThePick() {
        val picks = mutableListOf<BudsFinish>()
        var closed = false
        rule.mainClock.autoAdvance = false
        rule.setContent {
            BudsDynamicEQTheme(darkTheme = false, dynamicColor = false) {
                Box { if (!closed) FinishSheet(wornBuds.copy(detectedFinish = BudsFinish.BUDS_2_PRO_VIOLET), { picks += it }, { closed = true }) }
            }
        }
        settle()
        rule.onNodeWithTag("finish_BUDS_2_PRO_VIOLET").assertIsSelected()
        rule.onNodeWithText("Your earbuds reported this color").assertIsDisplayed()
        rule.onNodeWithContentDescription("White").performClick()
        settle()
        rule.onNodeWithTag("finish_BUDS_2_PRO_WHITE").assertIsSelected()
        assertEquals("nothing is saved before Done", emptyList<BudsFinish>(), picks)
        rule.onNodeWithTag("finish_done").performClick()
        settle()
        assertEquals(listOf(BudsFinish.BUDS_2_PRO_WHITE), picks)
        assertEquals(true, closed)
    }

    @Test
    fun eachPairKeepsItsOwnColour() {
        val settings = SettingsRepository(ApplicationProvider.getApplicationContext<Context>())
        settings.saveFinish("A", BudsFinish.BUDS_2_PRO_VIOLET)
        settings.saveFinish("B", BudsFinish.BUDS_LIVE_RED)
        assertEquals(BudsFinish.BUDS_2_PRO_VIOLET, settings.getFinish("A"))
        assertEquals(BudsFinish.BUDS_LIVE_RED, settings.getFinish("B"))
        settings.forgetDevice("A")
        assertNull(settings.getFinish("A"))
        assertEquals(BudsFinish.BUDS_LIVE_RED, settings.getFinish("B"))
    }

    @Test
    fun homeShowsThePickedColour() {
        stage.ui = stage.ui.copy(buds = wornBuds.copy(savedFinish = BudsFinish.BUDS_2_PRO_VIOLET))
        stage.show()
        stage.shoot("finish-home-violet")
    }
}
