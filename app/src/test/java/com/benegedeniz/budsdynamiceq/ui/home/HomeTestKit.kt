package com.benegedeniz.budsdynamiceq.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import com.benegedeniz.budsdynamiceq.media.SongMetadata
import com.benegedeniz.budsdynamiceq.ui.components.ExpressiveNavBar
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import com.benegedeniz.budsdynamiceq.ui.theme.BudsDynamicEQTheme
import java.io.File

typealias HomeRule = AndroidComposeTestRule<*, ComponentActivity>

val wornBuds = BudsUiState(
    isConnected = true, connectedModel = BudsModel.BUDS_2_PRO, effectiveModel = BudsModel.BUDS_2_PRO,
    activeNoiseControl = NoiseControlMode.NOISE_CANCELLATION,
    placementL = PlacementState.WEARING, placementR = PlacementState.WEARING,
    batteryL = 84, batteryR = 79, batteryCase = 62, temperatureL = 33.4, temperatureR = 33.9,
    conversationDetectionEnabled = true, ambientSoundVolume = 1, manualPreset = EqPreset.BASS_BOOST,
    currentMetadata = SongMetadata(title = "Tadow", artist = "Masego, FKJ"),
)

/** Home with its navigation bar, driven by state a test can change. */
class HomeStage(private val rule: HomeRule) {
    var ui by mutableStateOf(HomeUi(wornBuds, deviceName = "Galaxy Buds2 Pro", isPlaying = true))
    var tab by mutableStateOf(0)
    val picked = mutableListOf<NoiseControlMode>()
    val felt = mutableListOf<HapticFeedbackType>()
    private val haptics = object : HapticFeedback {
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            felt += hapticFeedbackType
        }
    }

    fun show(dark: Boolean = false, dynamic: Boolean = false, actions: HomeActions = HomeActions(onMode = { picked += it })) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            BudsDynamicEQTheme(darkTheme = dark, dynamicColor = dynamic) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) { Box {
                    HomeContent(ui, actions)
                    ExpressiveNavBar(tab, { tab = it }, showFab = tab == 1, onFabClick = {}, modifier = Modifier.align(Alignment.BottomCenter))
                } }
            }
        }
        // The earbud images load off the main thread, so give them real time as well as test time.
        repeat(25) {
            Thread.sleep(25)
            rule.mainClock.advanceTimeBy(96)
        }
    }

    fun shoot(name: String) {
        rule.waitForIdle()
        rule.runOnIdle {
            val view = rule.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val file = File("build/home-renders/$name.png").apply { parentFile!!.mkdirs() }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
