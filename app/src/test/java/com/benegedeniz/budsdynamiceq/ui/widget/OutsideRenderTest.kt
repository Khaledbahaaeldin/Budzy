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
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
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
import kotlinx.coroutines.runBlocking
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
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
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

    private fun widget(name: String, width: Int, height: Int, content: @Composable () -> Unit) {
        val widget = object : GlanceAppWidget() {
            override val sizeMode = SizeMode.Exact
            override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { WidgetTheme(content) }
        }
        draw(name, runBlocking { widget.compose(context, size = DpSize(width.dp, height.dp)) }, width, height)
    }

    private val open get() = buds.copy(effectiveModel = BudsModel.BUDS_ON, savedFinish = null)
    private fun openArt() = runBlocking { loadEarbuds(context.resources, BudsFinish.BUDS_ON_BLACK) }

    @Test fun openWide() = widget("widget-open-wide", 380, 170) { NoiseControlContent(open, openArt()) }
    @Test fun openStrip() = widget("widget-open-strip", 380, 72) { NoiseControlContent(open, openArt()) }
    @Test fun openSmall() = widget("widget-open-small", 170, 170) { NoiseControlContent(open, openArt()) }
    @Test fun openNotification() {
        val views = NotificationManagerHelper(context).expanded(context, open, "Buds On", null, pairPicture(openArt(), 96))
        val texts = texts(draw("note-open", views, 340, null, 0xFFF6FBFC.toInt()))
        assertTrue("$texts", "Open ear" in texts && "ANC" !in texts)
    }

    private fun art() = runBlocking { loadEarbuds(context.resources, BudsFinish.BUDS_2_PRO_VIOLET) }

    private fun texts(view: View): List<String> = when (view) {
        is TextView -> listOf(view.text.toString())
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    @Test fun wide() = widget("widget-wide", 380, 170) { NoiseControlContent(buds, art()) }
    @Test fun adaptive() = widget("widget-adaptive", 330, 160) { NoiseControlContent(buds.copy(effectiveModel = BudsModel.BUDS_3_PRO, activeNoiseControl = NoiseControlMode.ADAPTIVE), art()) }
    @Test fun strip() = widget("widget-strip", 380, 72) { NoiseControlContent(buds, art()) }
    @Test fun gone() = widget("widget-off", 380, 110) { NoiseControlContent(buds.copy(isConnected = false), art()) }
    @Test fun small() = widget("widget-small", 170, 170) { NoiseControlContent(buds, art()) }
    @Test fun smallOff() = widget("widget-small-off", 170, 170) { NoiseControlContent(BudsUiState(), null) }
    @Test fun battery() = widget("widget-battery", 170, 170) { BatteryContent(buds.copy(batteryCase = 12)) }
    @Test fun noBattery() = widget("widget-battery-off", 170, 170) { BatteryContent(BudsUiState()) }

    @Test @Config(sdk = [30], qualifiers = "w412dp-h915dp-night-xhdpi")
    fun oldAndDark() = widget("widget-wide-old-dark", 330, 170) { NoiseControlContent(buds.copy(placementR = PlacementState.CASE), art()) }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-night-xhdpi", fontScale = 1.3f)
    fun russian() = widget("widget-ru-dark", 330, 180) { NoiseControlContent(buds, art()) }

    private fun note(name: String, back: Int, state: BudsUiState = buds): View {
        val rule = EqRule(keyword = "jazz", preset = EqPreset.SOFT, noiseControl = NoiseControlMode.NOISE_CANCELLATION, priority = 0)
        val views = NotificationManagerHelper(context).expanded(context, state, "Buds2 Pro", ruleText(context, rule), pairPicture(art(), 96))
        return draw(name, views, 340, null, back).also { assertTrue("${it.height}", it.height <= 200 * context.resources.displayMetrics.density) }
    }

    @Test fun notification() {
        val texts = texts(note("note", 0xFFF6FBFC.toInt()))
        assertTrue("$texts", texts.contains("Rule \"jazz\": Smooth, ANC") && texts.contains("84%"))
    }

    @Test @Config(qualifiers = "w412dp-h915dp-night-xhdpi")
    fun notificationDark() { note("note-dark", 0xFF1B2526.toInt(), buds.copy(batteryCase = -1)) }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun notificationRussian() { note("note-ru", 0xFFF6FBFC.toInt(), buds.copy(effectiveModel = BudsModel.BUDS_3_PRO)) }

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
