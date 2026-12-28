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
class HomeRenderStatesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val stage by lazy { HomeStage(rule) }

    @Test
    fun disconnected() {
        stage.ui = HomeUi(deviceName = "Galaxy Buds2 Pro", needsNotificationAccess = true)
        stage.show(); stage.shoot("disconnected")
    }

    @Test
    fun connecting() {
        stage.ui = HomeUi(wornBuds.copy(isConnected = false, isConnecting = true), "Galaxy Buds2 Pro")
        stage.show(dark = true); stage.shoot("connecting-dark")
    }

    @Test
    fun oneEarbudOut() {
        stage.ui = stage.ui.copy(buds = wornBuds.copy(activeNoiseControl = NoiseControlMode.OFF, placementR = PlacementState.CASE, chargingR = true, chargingCase = true, batteryL = 12))
        stage.show(); stage.shoot("one-out")
    }

    @Test @Config(qualifiers = "tr-w360dp-h740dp-xhdpi", fontScale = 1.3f)
    fun smallTurkishLargeText() {
        stage.ui = stage.ui.copy(buds = wornBuds.copy(effectiveModel = BudsModel.BUDS_3_PRO, activeNoiseControl = NoiseControlMode.ADAPTIVE))
        stage.show(); stage.shoot("small-tr-large")
    }

    @Test @Config(qualifiers = "ru-w360dp-h1900dp-xhdpi")
    fun smallRussianPage() {
        stage.ui = stage.ui.copy(buds = wornBuds.copy(effectiveModel = BudsModel.BUDS_4_PRO, activeNoiseControl = NoiseControlMode.ADAPTIVE))
        stage.show(dynamic = true); stage.shoot("small-ru-page")
    }
}
