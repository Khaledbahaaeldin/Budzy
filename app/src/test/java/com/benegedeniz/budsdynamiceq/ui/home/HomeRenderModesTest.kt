package com.benegedeniz.budsdynamiceq.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.EqRule
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws Home into build/home-renders, to look at. Fails only if a state cannot be drawn. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class HomeRenderModesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val stage by lazy { HomeStage(rule) }

    @Test @Config(qualifiers = "w412dp-h1900dp-xhdpi")
    fun wholePageLight() { stage.show(); stage.shoot("page-light") }

    @Test @Config(qualifiers = "w412dp-h1900dp-xhdpi")
    fun wholePageDark() {
        val rule = EqRule(keyword = "Masego", preset = EqPreset.BASS_BOOST, priority = 0)
        stage.ui = stage.ui.copy(buds = wornBuds.copy(activeNoiseControl = NoiseControlMode.TRANSPARENT, lastMatchedRule = rule))
        stage.show(dark = true); stage.shoot("page-dark")
    }

    /** Frames of one mode change, to check the springs halfway. */
    @Test
    fun changingMode() {
        stage.show()
        stage.ui = stage.ui.copy(buds = wornBuds.copy(activeNoiseControl = NoiseControlMode.TRANSPARENT))
        stage.tab = 1
        listOf(48L, 64L, 96L, 700L).forEachIndexed { i, ms ->
            rule.mainClock.advanceTimeBy(ms)
            stage.shoot("change-$i")
        }
    }
}
