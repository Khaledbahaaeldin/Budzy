package com.benegedeniz.budsdynamiceq.ui.widget

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.GlanceId
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.runComposition
import androidx.test.core.app.ApplicationProvider
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.EqRule
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import com.benegedeniz.budsdynamiceq.service.NotificationManagerHelper
import com.benegedeniz.budsdynamiceq.service.ruleText
import com.benegedeniz.budsdynamiceq.ui.home.loadEarbuds
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Applies the real RemoteViews, so what is drawn here is what a launcher gets. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class, ExperimentalGlanceApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutsideRenderTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val buds = BudsUiState(
        isConnected = true, effectiveModel = BudsModel.BUDS_2_PRO, savedFinish = BudsFinish.BUDS_2_PRO_VIOLET, batteryL = 84, batteryR = 79, batteryCase = 62,
        placementL = PlacementState.WEARING, placementR = PlacementState.WEARING, activeNoiseControl = NoiseControlMode.NOISE_CANCELLATION,
    )

    private fun draw(name: String, views: RemoteViews, width: Int, height: Int?, back: Int = 0xFF7A8C8E.toInt()): View {
        val d = context.resources.displayMetrics.density
        val frame = FrameLayout(context)
        val view = views.apply(context, frame)
        frame.addView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, if (height == null) ViewGroup.LayoutParams.WRAP_CONTENT else ViewGroup.LayoutParams.MATCH_PARENT))
        frame.measure(
            View.MeasureSpec.makeMeasureSpec((width * d).toInt(), View.MeasureSpec.EXACTLY),
            if (height == null) View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED) else View.MeasureSpec.makeMeasureSpec((height * d).toInt(), View.MeasureSpec.EXACTLY),
        )
        frame.layout(0, 0, frame.measuredWidth, frame.measuredHeight)
        val out = Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888)
        Canvas(out).apply { drawColor(back) }.let(frame::draw)
        File("build/screens").mkdirs()
        File("build/screens/$name.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return frame
    }

    private fun widget(name: String, width: Int, height: Int, back: Int = 0xFF7A8C8E.toInt(), content: @Composable () -> Unit) {
        val widget = object : GlanceAppWidget() {
            override val sizeMode = SizeMode.Exact
            override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { WidgetTheme(content) }
        }
        draw(name, runBlocking { widget.compose(context, size = DpSize(width.dp, height.dp)) }, width, height, back)
    }

    private val open get() = buds.copy(effectiveModel = BudsModel.BUDS_ON, savedFinish = null)
    private fun openArt() = runBlocking { loadEarbuds(context.resources, BudsFinish.BUDS_ON_BLACK) }

    @Test fun openWide() = widget("widget-open-wide", 380, 170) { NoiseControlContent(open, openArt()) }
    @Test fun openStrip() = widget("widget-open-strip", 380, 72) { NoiseControlContent(open, openArt()) }
    @Test fun openSmall() = widget("widget-open-small", 170, 170) { NoiseControlContent(open, openArt()) }
    @Test fun openTall() = widget("widget-open-tall", 380, 384) { NoiseControlContent(open, openArt()) }
    @Test fun openNotification() {
        val helper = NotificationManagerHelper(context)
        val texts = texts(draw("note-open", helper.expanded(context, open, null, openArt()), 340, null, LIGHT))
        assertTrue("$texts", "Open ear" in texts && "ANC" !in texts)
        draw("note-slim-open", helper.collapsed(context, open, openArt()), 340, null, LIGHT)
    }

    private fun art() = runBlocking { loadEarbuds(context.resources, BudsFinish.BUDS_2_PRO_VIOLET) }

    private fun texts(view: View): List<String> = when (view) {
        is TextView -> listOf(view.text.toString())
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    private val clear get() = buds.copy(activeNoiseControl = NoiseControlMode.TRANSPARENT)
    private val four get() = buds.copy(effectiveModel = BudsModel.BUDS_3_PRO, activeNoiseControl = NoiseControlMode.ADAPTIVE)
    private val charging get() = buds.copy(placementL = PlacementState.CASE, placementR = PlacementState.CASE, chargingL = true, chargingR = true, batteryR = 11)

    // What the launcher's list of widgets shows, saved by hand as widget_preview and widget_preview_battery.
    @Test @Config(sdk = [30])
    fun previews() {
        widget("widget-preview", 380, 256, back = 0) { NoiseControlContent(clear, art()) }
        widget("widget-preview-battery", 170, 170, back = 0) { BatteryContent(buds) }
    }

    @Test fun large() = widget("widget-large", 380, 256) { NoiseControlContent(clear, art()) }
    @Test fun larger() = widget("widget-larger", 380, 384) { NoiseControlContent(buds, art()) }
    @Test fun wide() = widget("widget-wide", 380, 180) { NoiseControlContent(clear.copy(batteryR = 11), art()) }
    @Test fun adaptive() = widget("widget-adaptive", 330, 210) { NoiseControlContent(four, art()) }
    @Test fun row() = widget("widget-row", 380, 122) { NoiseControlContent(clear, art()) }
    @Test fun strip() = widget("widget-strip", 380, 72) { NoiseControlContent(buds, art()) }
    @Test fun thinStrip() = widget("widget-thin", 300, 50) { NoiseControlContent(buds, art()) }
    @Test fun threeWide() = widget("widget-three", 240, 256) { NoiseControlContent(clear, art()) }
    @Test fun threeRow() = widget("widget-three-row", 240, 122) { NoiseControlContent(clear, art()) }
    @Test fun gone() = widget("widget-off", 380, 122) { NoiseControlContent(buds.copy(isConnected = false), art()) }
    @Test fun goneLarge() = widget("widget-off-large", 380, 256) { NoiseControlContent(buds.copy(isConnected = false), art()) }
    @Test fun chargingLarge() = widget("widget-charging", 380, 256) { NoiseControlContent(charging, art()) }
    @Test fun small() = widget("widget-small", 170, 170) { NoiseControlContent(buds, art()) }
    @Test fun smallTall() = widget("widget-small-tall", 150, 256) { NoiseControlContent(clear, art()) }
    @Test fun smallOff() = widget("widget-small-off", 150, 256) { NoiseControlContent(BudsUiState(), null) }
    @Test fun tiny() = widget("widget-tiny", 110, 40) { NoiseControlContent(buds, art()) }
    @Test fun battery() = widget("widget-battery", 170, 170) { BatteryContent(buds.copy(batteryCase = 12)) }
    @Test fun batteryTwo() = widget("widget-battery-two", 150, 256) { BatteryContent(charging.copy(batteryCase = 0)) }
    @Test fun batterySmall() = widget("widget-battery-small", 110, 100) { BatteryContent(buds) }
    @Test fun noBattery() = widget("widget-battery-off", 170, 170) { BatteryContent(BudsUiState()) }

    @Test @Config(sdk = [30], qualifiers = "w412dp-h915dp-night-xhdpi")
    fun oldAndDark() = widget("widget-wide-old-dark", 330, 220) { NoiseControlContent(buds.copy(placementR = PlacementState.CASE), art()) }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-night-xhdpi", fontScale = 1.3f)
    fun russian() = widget("widget-ru-dark", 330, 230) { NoiseControlContent(clear, art()) }

    private fun note(name: String, back: Int, state: BudsUiState = buds): View {
        val helper = NotificationManagerHelper(context)
        val rule = EqRule(keyword = "jazz", preset = EqPreset.SOFT, noiseControl = NoiseControlMode.NOISE_CANCELLATION, priority = 0)
        val d = context.resources.displayMetrics.density
        // Android cuts a collapsed view off after 48dp.
        draw("note-slim${name.removePrefix("note")}", helper.collapsed(context, state, art()), 340, null, back).also { assertTrue("${it.height / d}", it.height <= 48 * d + 1) }
        return draw(name, helper.expanded(context, state, ruleText(context, rule), art()), 340, null, back).also { assertTrue("${it.height / d}", it.height <= 200 * d) }
    }

    @Test fun notification() {
        val texts = texts(note("note", LIGHT))
        assertTrue("$texts", texts.contains("Rule \"jazz\": Smooth, ANC") && texts.contains("84%") && texts.contains("Buds2 Pro"))
    }

    @Test fun notificationTransparent() {
        val texts = texts(note("note-clear", LIGHT, clear.copy(batteryR = 9)))
        assertEquals("$texts", 2, texts.count { it == "Transparent" })
    }

    @Test fun notificationCharging() { assertTrue("Charging" in texts(note("note-charging", LIGHT, charging))) }

    @Test @Config(qualifiers = "w412dp-h915dp-night-xhdpi")
    fun notificationDark() {
        val texts = texts(note("note-dark", 0xFF1B2526.toInt(), buds.copy(batteryCase = -1)))
        assertTrue("$texts", "Case" !in texts && "--" !in texts)
    }

    @Test @Config(sdk = [30])
    fun notificationOld() { note("note-old", LIGHT, clear) }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun notificationRussian() { note("note-ru", LIGHT, four) }

    @Test fun notificationWithoutEarbuds() {
        val texts = texts(draw("note-slim-off", NotificationManagerHelper(context).collapsed(context, buds.copy(isConnected = false), art()), 340, null, LIGHT))
        assertTrue("$texts", "Disconnected" in texts && "84%" !in texts)
    }

    @Test @Config(qualifiers = "w412dp-h915dp-560dpi")
    fun notificationIsLightEnoughForAndroid() {
        val note = NotificationManagerHelper(context).status(clear, null, art())
        // What Android itself adds up before it drops a view that carries too much. It warns at 2 MB.
        val measure = RemoteViews::class.java.getMethod("estimateMemoryUsage")
        @Suppress("DEPRECATION") val bytes = listOf(note.contentView, note.bigContentView).map { measure.invoke(it) as Int }
        assertTrue("$bytes", bytes.all { it in 1..1_500_000 })
    }

    /** One widget that stays alive while [states] pass through it, as on the home screen. Glance shows an error when a change fails. */
    private fun passes(width: Int, height: Int, states: List<BudsUiState>, content: @Composable (BudsUiState) -> Unit) = runBlocking {
        val current = MutableStateFlow(states.first())
        val widget = object : GlanceAppWidget() {
            override val sizeMode = SizeMode.Exact
            override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent {
                val state by current.collectAsState()
                WidgetTheme { content(state) }
            }
        }
        val drawn = Channel<RemoteViews>(Channel.UNLIMITED)
        val job = launch(Dispatchers.Default) { widget.runComposition(context, sizes = listOf(DpSize(width.dp, height.dp))).collect { drawn.send(it) } }
        states.forEachIndexed { i, state ->
            current.value = state
            withTimeout(20_000) { drawn.receive() }.apply(context, FrameLayout(context)).also { assertTrue("$i", it is ViewGroup) }
            // Glance saves its layout when that has changed. Windows, unlike Android, cannot write over that file, so it goes first.
            withTimeoutOrNull(400) {
                val saved = File(context.filesDir, "datastore")
                while (saved.listFiles { file -> file.extension != "tmp" }.orEmpty().count { it.delete() } == 0) delay(5)
            }
        }
        job.cancelAndJoin()
    }

    private val passing get() = listOf(buds, clear, buds.copy(activeNoiseControl = NoiseControlMode.OFF), buds, charging, buds.copy(isConnected = false), four, four.copy(activeNoiseControl = NoiseControlMode.OFF), open, clear)

    @Test fun changesInALargeWidget() { val art = art(); passes(380, 256, passing) { NoiseControlContent(it, art) } }
    @Test fun changesInATallWidget() { val art = art(); passes(380, 384, passing) { NoiseControlContent(it, art) } }
    @Test fun changesInARow() { val art = art(); passes(380, 122, passing) { NoiseControlContent(it, art) } }
    @Test fun changesInAThinRow() { val art = art(); passes(300, 50, passing) { NoiseControlContent(it, art) } }
    @Test fun changesInASmallWidget() { val art = art(); passes(150, 256, passing) { NoiseControlContent(it, art) } }
    @Test fun changesInTheBatteryWidget() = passes(170, 170, passing.distinctBy { listOf(it.isConnected, it.batteryR, it.chargingL) }) { BatteryContent(it) }

    @Test fun oneTapGoesToTheNextModeThatWorks() {
        assertEquals(NoiseControlMode.TRANSPARENT, nextMode(buds))
        assertEquals(NoiseControlMode.OFF, nextMode(clear))
        assertEquals(null, nextMode(buds.copy(isConnected = false)))
        assertEquals(null, nextMode(open))
    }

    @Test fun eventsLeaveTheLastingNoteAlone() {
        val manager = context.getSystemService(NotificationManager::class.java)
        NotificationManagerHelper(context).apply {
            createNotificationChannel()
            showStatus(buds, null, null)
            showEvent("Shake no", "It ran: ANC")
        }
        val notes = shadowOf(manager).allNotifications
        assertEquals(2, notes.size)
        assertEquals("Left 84%, right 79%, case 62%", notes[0].extras.getCharSequence("android.text").toString())
        assertTrue(notes[1].timeoutAfter > 0)
    }
}

private val LIGHT = 0xFFF6FBFC.toInt()
