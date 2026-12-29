package com.benegedeniz.budsdynamiceq.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws Home for every pair, switching models on one screen the way a second pair connecting would. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class HomeRenderModelsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val stage by lazy { HomeStage(rule) }

    private fun use(model: BudsModel) {
        val open = availableModes(model).last()
        stage.ui = stage.ui.copy(buds = wornBuds.copy(connectedModel = model, effectiveModel = model, activeNoiseControl = open))
        repeat(25) {
            Thread.sleep(25)
            rule.mainClock.advanceTimeBy(96)
        }
    }

    private fun draw(dark: Boolean) {
        stage.show(dark = dark)
        for (model in BudsModel.entries) {
            use(model)
            stage.shoot("model-${model.name.lowercase()}-${if (dark) "dark" else "light"}")
        }
    }

    @Test fun light() = draw(dark = false)

    @Test fun dark() = draw(dark = true)

    @Test
    fun budsCore() {
        stage.show()
        use(BudsModel.BUDS_CORE)
        stage.shoot("model-buds_core")
        assertEquals(listOf(NoiseControlMode.OFF, NoiseControlMode.TRANSPARENT, NoiseControlMode.NOISE_CANCELLATION).toSet(), availableModes(BudsModel.BUDS_CORE).toSet())
    }

    @Test
    fun budsOnShowNoNoiseControl() {
        stage.show()
        use(BudsModel.BUDS_ON)
        stage.shoot("model-buds_on")
        rule.onAllNodesWithText("Open ear").assertCountEquals(1)
        rule.onAllNodesWithText("ANC").assertCountEquals(0)
        rule.onNodeWithTag("home_list").performScrollToIndex(4)
        rule.mainClock.advanceTimeBy(1000)
        stage.shoot("model-buds_on-settings")
    }

    @Test
    fun olderPairsOnlyShowWhatTheyHave() {
        stage.show()
        for (model in listOf(BudsModel.BUDS, BudsModel.BUDS_LIVE)) {
            use(model)
            rule.onNodeWithTag("home_list").performScrollToIndex(5)
            rule.mainClock.advanceTimeBy(1000)
            // The first Buds have nothing to list there while ambient sound is on, so its heading goes too.
            rule.onAllNodesWithText("More Settings").assertCountEquals(if (model == BudsModel.BUDS) 0 else 1)
            rule.onAllNodesWithText("Sound balance").assertCountEquals(if (model == BudsModel.BUDS) 0 else 1)
            stage.shoot("model-${model.name.lowercase()}-settings")
        }
    }

    @Test
    fun modesFollowTheOlderPairs() {
        assertEquals(listOf(NoiseControlMode.OFF, NoiseControlMode.TRANSPARENT), availableModes(BudsModel.BUDS))
        assertEquals(listOf(NoiseControlMode.OFF, NoiseControlMode.NOISE_CANCELLATION), availableModes(BudsModel.BUDS_LIVE))
    }
}
