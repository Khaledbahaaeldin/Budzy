package com.benegedeniz.budsdynamiceq.ui.connect

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.ui.home.wornBuds
import com.benegedeniz.budsdynamiceq.ui.kit.Btn
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.DialogBody
import com.benegedeniz.budsdynamiceq.ui.kit.FlatSheet
import com.benegedeniz.budsdynamiceq.ui.kit.shoot
import com.benegedeniz.budsdynamiceq.ui.kit.show
import com.benegedeniz.budsdynamiceq.ui.kit.pass
import com.benegedeniz.budsdynamiceq.ui.setup.IntroScreen
import com.benegedeniz.budsdynamiceq.ui.setup.SetupContent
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
class ConnectRenderTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val pairs = listOf(
        PairedBuds("A4:C1:38:0B:77:12", "Galaxy Buds2 Pro", BudsModel.BUDS_2_PRO),
        PairedBuds("A4:C1:38:4E:09:D3", "Galaxy Buds Live", BudsModel.BUDS_LIVE),
        PairedBuds("10:4F:A8:22:31:9C", "WH-1000XM4", BudsModel.UNKNOWN),
    )
    private val searching = wornBuds.copy(isConnected = false, isConnecting = true, savedDeviceMac = pairs[0].address)

    @Test fun searchingThenFound() {
        var buds by mutableStateOf(searching)
        var done = 0
        rule.show { ConnectingPage(buds, "Galaxy Buds2 Pro", {}, {}, {}, { done++ }) }
        rule.shoot("connecting-1")
        rule.pass(900)
        rule.shoot("connecting-2")
        buds = wornBuds
        rule.pass(200)
        rule.shoot("connecting-3")
        rule.pass(1800)
        rule.shoot("connecting-4")
        rule.onNodeWithText("Done").performClick()
        assertEquals(1, done)
    }

    @Test fun noAnswerOffersAnotherTry() {
        var retried = false
        rule.show(dark = true, millis = 4000) { ConnectingPage(searching.copy(isConnecting = false), "Galaxy Buds2 Pro", {}, {}, { retried = true }, {}) }
        rule.shoot("connecting-failed-dark")
        rule.onNodeWithText("Try again").performClick()
        assertTrue(retried)
    }

    @Test fun aDroppingConnectionNamesTheAppBehindIt() {
        var opened = false
        rule.show(millis = 4000) {
            ConnectingPage(searching.copy(isConnecting = false, isDropping = true, effectiveModel = BudsModel.BUDS_LIVE), "Galaxy Buds Live", {}, {}, {}, {}, "Galaxy Buds Live Manager") { opened = true }
        }
        rule.shoot("connecting-dropped")
        rule.onNodeWithText("Connection dropped").assertExists()
        rule.onNodeWithText("Open app settings").performClick()
        assertTrue(opened)
    }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun droppingSmallRussian() {
        rule.show(dark = true, millis = 4000) {
            ConnectingPage(searching.copy(isConnecting = false, isDropping = true), "Galaxy Buds Live", {}, {}, {}, {}, "Galaxy Buds Live Manager")
        }
        rule.shoot("connecting-dropped-ru-small-dark")
    }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun connectedSmallRussian() {
        rule.show { ConnectingPage(wornBuds, "Galaxy Buds2 Pro", {}, {}, {}, {}) }
        rule.shoot("connected-ru-small")
    }

    @Test fun devices() {
        rule.show { FlatSheet(stringResource(R.string.choose_earbuds), stringResource(R.string.devices_sub), end = { RefreshButton {} }, buttons = { DevicesFooter(pairs[0], {}, {}) }) { DevicesList(pairs, pairs[0].address, true, {}, {}, {}) } }
        rule.shoot("devices")
    }

    @Test fun devicesBluetoothOff() {
        rule.show(dark = true) { FlatSheet(stringResource(R.string.choose_earbuds), null) { DevicesList(pairs, null, false, {}, {}, {}) } }
        rule.shoot("devices-off-dark")
    }

    @Test @Config(qualifiers = "tr-w360dp-h740dp-xhdpi", fontScale = 1.3f)
    fun devicesNone() {
        rule.show { FlatSheet(stringResource(R.string.choose_earbuds), null) { DevicesList(emptyList(), null, true, {}, {}, {}) } }
        rule.shoot("devices-none-tr-small")
    }

    @Test @Config(qualifiers = "ru-w360dp-h740dp-xhdpi", fontScale = 1.3f)
    fun devicesRussian() {
        rule.show { FlatSheet(stringResource(R.string.choose_earbuds), stringResource(R.string.devices_sub), end = { RefreshButton {} }, buttons = { DevicesFooter(pairs[0], {}, {}) }) { DevicesList(pairs, pairs[0].address, true, {}, {}, {}) } }
        rule.shoot("devices-ru-small")
    }

    @Test fun model() {
        rule.show { FlatSheet(stringResource(R.string.model_title), null, buttons = { ModelFooter(false, true) {} }) { ModelGrid(BudsModel.BUDS_2_PRO, BudsModel.BUDS_LIVE, false) {} } }
        rule.shoot("model")
    }

    @Test fun modelUnknown() {
        rule.show(dark = true) { FlatSheet(stringResource(R.string.model_unknown_title), stringResource(R.string.model_unknown_text), buttons = { ModelFooter(true, false) {} }) { ModelGrid(BudsModel.UNKNOWN, null, true) {} } }
        rule.shoot("model-unknown-dark")
    }

    @Test fun menuAndDialogs() {
        rule.show {
            androidx.compose.foundation.layout.Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)) {
                EarbudMenuItems(wornBuds, {}, {}, {}, {}, {})
                Box { DialogBody(stringResource(R.string.need_title), stringResource(R.string.need_fit), { ConnectFirstArt(BudsModel.BUDS_2_PRO) }) { ConnectFirstButtons({}, {}) } }
            }
        }
        rule.shoot("menu-need")
    }

    @Test fun experimental() {
        rule.show(dark = true) { Box(Modifier.padding(16.dp)) { DialogBody(stringResource(R.string.experimental_title, "Buds FE"), stringResource(R.string.experimental_text), { ExperimentalArt() }) { Btn("Not now", {}, kind = ButtonKind.TEXT); WideBtn("Turn on", {}) } } }
        rule.shoot("experimental-dark")
    }

    @Test fun intro() {
        var finished = false
        rule.show { IntroScreen { finished = true } }
        rule.shoot("intro-1")
        for (page in 2..5) {
            rule.onNodeWithText("Next").performClick()
            rule.pass(1900)
            rule.shoot("intro-$page")
        }
        rule.onNodeWithText("Get started").performClick()
        assertTrue(finished)
    }

    @Test fun introDark() {
        rule.show(dark = true) { IntroScreen(startPage = 2) {} }
        rule.shoot("intro-3-dark")
    }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun introSmallRussian() {
        rule.show { IntroScreen(startPage = 3) {} }
        rule.shoot("intro-4-ru-small")
    }

    @Test fun setup() {
        rule.show { SetupContent(bluetooth = true, access = false, {}, {}, {}) }
        rule.shoot("setup")
    }

    @Test @Config(qualifiers = "tr-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun setupSmallTurkishDark() {
        rule.show(dark = true) { SetupContent(bluetooth = true, access = true, {}, {}, {}) }
        rule.shoot("setup-tr-small-dark")
    }

    @Test fun droppedCardNamesTheSoundcoreApp() {
        var app by mutableStateOf<String?>(null)
        val leaving = searching.copy(isConnecting = false, isDropping = true, effectiveModel = BudsModel.SOUNDCORE_P30I)
        rule.show(millis = 4000) { ConnectingPage(leaving, "soundcore P30i", {}, {}, {}, {}, app, brand = BudsBrand.SOUNDCORE) }
        rule.shoot("connecting-dropped-soundcore")
        rule.onNodeWithText("If you have the Soundcore app, close it", substring = true).assertExists()
        rule.onNodeWithText("Galaxy Wearable", substring = true).assertDoesNotExist()
        app = "soundcore"
        rule.pass(600)
        rule.onNodeWithText("soundcore seems to take your earbuds back", substring = true).assertExists()
    }

    @Test fun soundcoreMenuHasNoModelPicker() {
        rule.show { EarbudMenuItems(wornBuds.copy(connectedModel = BudsModel.SOUNDCORE_P30I, effectiveModel = BudsModel.SOUNDCORE_P30I), {}, {}, {}, {}, {}) }
        rule.onNodeWithText("Change model").assertDoesNotExist()
        rule.onNodeWithText("Disconnect").assertExists()
    }
}
