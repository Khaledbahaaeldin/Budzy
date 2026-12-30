package com.benegedeniz.budsdynamiceq.ui.home

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.di.ServiceLocator
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import com.benegedeniz.budsdynamiceq.ui.buds.BudsViewModel
import com.benegedeniz.budsdynamiceq.ui.headshake.HeadShakeViewModel
import com.benegedeniz.budsdynamiceq.ui.rules.RulesViewModel
import com.benegedeniz.budsdynamiceq.ui.search.SearchItem
import com.benegedeniz.budsdynamiceq.ui.search.SearchPlaces
import com.benegedeniz.budsdynamiceq.ui.search.matching
import com.benegedeniz.budsdynamiceq.ui.search.searchItems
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

/** Soundcore pairs have less that Budzy can use, so Home shows less, and nothing that cannot work. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi", application = Application::class)
class SoundcoreHomeTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val stage by lazy { HomeStage(rule) }

    private val p20i = wornBuds.copy(
        connectedModel = BudsModel.SOUNDCORE_P20I, effectiveModel = BudsModel.SOUNDCORE_P20I, activeNoiseControl = null,
        placementL = PlacementState.UNKNOWN, placementR = PlacementState.UNKNOWN, temperatureL = null, temperatureR = null,
        batteryCase = -1, manualPreset = EqPreset.ROCK,
    )
    private val p30i = p20i.copy(connectedModel = BudsModel.SOUNDCORE_P30I, effectiveModel = BudsModel.SOUNDCORE_P30I, activeNoiseControl = NoiseControlMode.NOISE_CANCELLATION)

    private fun has(text: String, times: Int) = rule.onAllNodesWithText(text).assertCountEquals(times)

    private fun toTheEnd() {
        rule.onNodeWithTag("home_list").performScrollToIndex(3)
        rule.mainClock.advanceTimeBy(1500)
    }

    private fun drawP20i(dark: Boolean, name: String) {
        stage.ui = HomeUi(p20i, deviceName = "soundcore P25i", isPlaying = true)
        stage.show(dark = dark)
        stage.shoot(name)
    }

    @Test fun p20iShowsOnlyWhatItHas() {
        drawP20i(false, "soundcore-p20i-light")
        has("P25i", 1)
        has("Open ear", 0)
        has("ANC", 0)
        toTheEnd()
        stage.shoot("soundcore-p20i-lower")
        has("Equalizer", 1)
        has("Rock", 1)
        for (missing in listOf("Find earbuds", "Wear actions", "Sound balance", "Fit test")) has(missing, 0)
    }

    @Test fun p20iDark() = drawP20i(true, "soundcore-p20i-dark")

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun p20iSmallRussian() {
        drawP20i(true, "soundcore-p20i-ru")
        toTheEnd()
        stage.shoot("soundcore-p20i-ru-lower")
    }

    @Test fun p30iModesCanBeUsed() {
        for (mode in availableModes(BudsModel.SOUNDCORE_P30I)) assertTrue(mode.name, p30i.canUse(mode))
        assertFalse(p30i.copy(isConnected = false).canUse(NoiseControlMode.TRANSPARENT))
        stage.ui = HomeUi(p30i, deviceName = "My earbuds", isPlaying = true)
        stage.show()
        stage.shoot("soundcore-p30i-light")
        has("P30i", 1)
        has("Put your earbuds in to change modes", 0)
        has("Outside noise is cancelled", 1)
    }

    @Test fun samsungHomeIsUnchanged() {
        stage.show()
        has("Buds2 Pro", 1)
        rule.onNodeWithTag("home_list").performScrollToIndex(4)
        rule.mainClock.advanceTimeBy(1500)
        for (kept in listOf("Equalizer", "Find earbuds", "Wear actions", "Sound balance", "Fit test")) has(kept, 1)
        assertFalse(wornBuds.copy(placementL = PlacementState.UNKNOWN, placementR = PlacementState.UNKNOWN).canUse(NoiseControlMode.TRANSPARENT))
    }

    @Test fun searchFindsNoMissingFeature() {
        val app = RuntimeEnvironment.getApplication()
        val connected = ServiceLocator.provideDeviceStateRepository(app).connectedModel
        val buds = BudsViewModel(app)
        val rules = RulesViewModel(app)
        val gestures = HeadShakeViewModel(app)
        var items = emptyList<SearchItem>()
        rule.setContent { items = searchItems(buds, rules, gestures, false, SearchPlaces({}, {}, {}, {}, {}, {}, {}, { _, _ -> })) }
        fun titles(query: String, model: BudsModel): List<String> {
            connected.value = model
            rule.waitUntil(5000) { rule.waitForIdle(); buds.uiState.value.effectiveModel == model }
            rule.waitForIdle()
            return items.matching(query).map { it.title }
        }
        assertTrue("Find earbuds" in titles("find", BudsModel.BUDS_2_PRO))
        assertTrue("Wear actions" in titles("wear", BudsModel.BUDS_2_PRO))
        assertEquals(emptyList<String>(), titles("find", BudsModel.SOUNDCORE_P20I))
        assertFalse("Wear actions" in titles("wear", BudsModel.SOUNDCORE_P20I))
        assertTrue("Equalizer" in titles("equalizer", BudsModel.SOUNDCORE_P20I))
        assertFalse("Equalizer" in titles("equalizer", BudsModel.SOUNDCORE_OTHER))
        connected.value = BudsModel.UNKNOWN
    }

    @Test fun unknownModelOffersAReport() {
        var shared = 0
        val other = p20i.copy(connectedModel = BudsModel.SOUNDCORE_OTHER, effectiveModel = BudsModel.SOUNDCORE_OTHER, batteryL = -1, batteryR = -1, currentMetadata = null)
        stage.ui = HomeUi(other, deviceName = "soundcore Liberty 5 Pro", needsSoundcoreReport = true)
        stage.show(actions = HomeActions(onShareReport = { shared++ }))
        stage.shoot("soundcore-unknown")
        has("Liberty 5 Pro", 1)
        has("Budzy does not know this Soundcore model yet", 1)
        has("Equalizer", 0)
        has("ANC", 0)
        has("This model has no noise modes", 0)
        rule.onNodeWithText("Share a report").performClick()
        assertEquals(1, shared)
        stage.ui = stage.ui.copy(needsSoundcoreReport = false)
        rule.mainClock.advanceTimeBy(1500)
        has("Share a report", 0)
    }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun unknownModelSmallRussian() {
        stage.ui = HomeUi(p20i.copy(effectiveModel = BudsModel.SOUNDCORE_OTHER, batteryL = -1, batteryR = -1), deviceName = "soundcore Liberty 5 Pro", needsSoundcoreReport = true)
        stage.show(dark = true)
        stage.shoot("soundcore-unknown-ru")
    }
}
