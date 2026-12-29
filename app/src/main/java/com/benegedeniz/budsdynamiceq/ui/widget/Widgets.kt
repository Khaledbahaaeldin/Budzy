package com.benegedeniz.budsdynamiceq.ui.widget

import android.content.Context
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.benegedeniz.budsdynamiceq.MainActivity
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.di.ServiceLocator
import com.benegedeniz.budsdynamiceq.ui.home.EarbudArt
import com.benegedeniz.budsdynamiceq.ui.home.availableModes
import com.benegedeniz.budsdynamiceq.ui.home.canUse
import com.benegedeniz.budsdynamiceq.ui.home.currentMode
import com.benegedeniz.budsdynamiceq.ui.home.loadEarbuds
import com.benegedeniz.budsdynamiceq.ui.home.shapeFor
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import com.benegedeniz.budsdynamiceq.ui.theme.LagoonDark
import com.benegedeniz.budsdynamiceq.ui.theme.LagoonLight
import com.benegedeniz.budsdynamiceq.util.LanguageUtils

private val Lagoon = ColorProviders(LagoonLight, LagoonDark)

@Composable
internal fun WidgetTheme(content: @Composable () -> Unit) = GlanceTheme(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) GlanceTheme.colors else Lagoon, content)

abstract class BudsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    @Composable
    abstract fun Content(buds: BudsUiState, art: EarbudArt?)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val controller = ServiceLocator.provideBudsController(context)
        val first = controller.now()
        val firstArt = first.finish?.let { loadEarbuds(context.resources, it) }
        provideContent {
            val buds by remember { controller.outside() }.collectAsState(first)
            val art by produceState(firstArt, buds.finish) { value = buds.finish?.let { loadEarbuds(context.resources, it) } }
            WidgetTheme { Content(buds, art) }
        }
    }
}

/** Noise control in three forms: a card, a bare strip of buttons, or one shape that steps through the modes. */
class NoiseControlWidget : BudsWidget() {
    @Composable
    override fun Content(buds: BudsUiState, art: EarbudArt?) = NoiseControlContent(buds, art)
}

class BatteryWidget : BudsWidget() {
    @Composable
    override fun Content(buds: BudsUiState, art: EarbudArt?) = BatteryContent(buds)
}

class NoiseControlWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NoiseControlWidget()
}

class BatteryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BatteryWidget()
}

private val ModeKey = ActionParameters.Key<String>("NOISE_CONTROL_MODE")

class SetModeAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val mode = NoiseControlMode.entries.find { it.name == parameters[ModeKey] } ?: return
        val controller = ServiceLocator.provideBudsController(context)
        if (controller.isConnected.value) controller.sendNoiseControl(mode)
    }
}

private fun setMode(mode: NoiseControlMode): Action = actionRunCallback<SetModeAction>(actionParametersOf(ModeKey to mode.name))

@Composable
private fun words(id: Int, vararg args: Any): String = LanguageUtils.setLocale(LocalContext.current).getString(id, *args)

@Composable
private fun px(size: Dp) = (size.value * LocalContext.current.resources.displayMetrics.density).toInt()

private fun percent(value: Int) = if (value > 0) "$value%" else "--"

fun batteryText(context: Context, buds: BudsUiState): String =
    if (buds.batteryCase > 0) context.getString(R.string.out_battery_case, percent(buds.batteryL), percent(buds.batteryR), percent(buds.batteryCase))
    else context.getString(R.string.out_battery, percent(buds.batteryL), percent(buds.batteryR))

private fun GlanceModifier.tinted(@DrawableRes shape: Int, color: ColorProvider) = background(ImageProvider(shape), ContentScale.FillBounds, ColorFilter.tint(color))

@Composable
private fun Surface(padding: Dp, action: Action?, content: @Composable () -> Unit) {
    val shape = GlanceModifier.fillMaxSize().appWidgetBackground().tinted(R.drawable.widget_round_card, GlanceTheme.colors.widgetBackground).padding(padding)
    Box(if (action != null) shape.clickable(action) else shape, Alignment.Center) { content() }
}

@Composable
fun NoiseControlContent(buds: BudsUiState, art: EarbudArt?) {
    val size = LocalSize.current
    val open = actionStartActivity<MainActivity>()
    // Without noise modes the batteries are the most useful thing to show.
    val hasModes = buds.effectiveModel.hasNoiseControl
    when {
        !hasModes && size.width < 200.dp -> BatteryContent(buds)
        size.width < 200.dp -> CycleContent(buds)
        hasModes && size.height < 104.dp && buds.isConnected -> Surface(8.dp, null) { Modes(buds, size.width - 16.dp, (size.height - 16.dp).coerceIn(40.dp, 64.dp)) }
        else -> Surface(if (size.height < 104.dp) 8.dp else 14.dp, open) {
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Header(buds, art, open)
                if (hasModes && buds.isConnected) {
                    Spacer(GlanceModifier.height(12.dp))
                    Modes(buds, size.width - 28.dp, 60.dp)
                }
            }
        }
    }
}

@Composable
private fun Header(buds: BudsUiState, art: EarbudArt?, open: Action) {
    val colors = GlanceTheme.colors
    val context = LanguageUtils.setLocale(LocalContext.current)
    Row(GlanceModifier.fillMaxWidth().clickable(open), verticalAlignment = Alignment.CenterVertically) {
        if (art != null) {
            val height = px(46.dp)
            Image(ImageProvider(remember(art, height, buds.isConnected) { pairPicture(art, height).faded(!buds.isConnected) }), null, GlanceModifier.size(69.dp, 46.dp))
            Spacer(GlanceModifier.width(12.dp))
        }
        Column(GlanceModifier.defaultWeight()) {
            Text(
                context.getString(if (buds.isConnected) buds.effectiveModel.displayNameRes else R.string.out_disconnected), maxLines = 1,
                style = TextStyle(colors.onSurface, 17.sp, FontWeight.Bold),
            )
            Text(if (buds.isConnected) batteryText(context, buds) else context.getString(R.string.out_tap), maxLines = 2, style = TextStyle(colors.onSurfaceVariant, 13.sp))
        }
    }
}

private fun android.graphics.Bitmap.faded(isOn: Boolean): android.graphics.Bitmap {
    if (!isOn) return this
    val out = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(out).drawBitmap(this, 0f, 0f, android.graphics.Paint().apply { alpha = 128 })
    return out
}

/** The connected buttons of the home page. Glance has no weights, so the widths are worked out here. */
@Composable
private fun Modes(buds: BudsUiState, width: Dp, height: Dp) {
    val colors = GlanceTheme.colors
    val modes = availableModes(buds.effectiveModel)
    val names = modes.map { words(it.displayNameRes) }
    val weights = modes.mapIndexed { i, mode -> .55f + names[i].length.coerceIn(3, 13) * .05f + if (mode == buds.currentMode) .3f else 0f }
    val room = width - 4.dp * (modes.size - 1)
    Row(GlanceModifier.width(width).height(height)) {
        modes.forEachIndexed { i, mode ->
            if (i > 0) Spacer(GlanceModifier.width(4.dp))
            val isOn = mode == buds.currentMode
            val canUse = buds.canUse(mode)
            val color = if (isOn) colors.onPrimary else if (canUse) colors.onSurface else colors.outline
            val cell = GlanceModifier.width(room * (weights[i] / weights.sum())).height(height)
                .tinted(if (isOn) R.drawable.widget_round_on else R.drawable.widget_round_off, if (isOn) colors.primary else colors.surfaceVariant)
                .semantics { contentDescription = names[i] }
            Column(
                if (canUse) cell.clickable(setMode(mode)) else cell.clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(ImageProvider(modeDrawable(mode)), null, GlanceModifier.size(22.dp), colorFilter = ColorFilter.tint(color))
                if (height >= 52.dp) Text(names[i], maxLines = 1, style = TextStyle(color, 12.sp, FontWeight.Bold, textAlign = TextAlign.Center))
            }
        }
    }
}

/** One big shape. A tap goes to the next mode that can be used right now, and the shape changes with it. */
@Composable
private fun CycleContent(buds: BudsUiState) {
    val colors = GlanceTheme.colors
    val size = LocalSize.current
    val usable = availableModes(buds.effectiveModel).filter { buds.canUse(it) }
    val next = usable.getOrNull((usable.indexOf(buds.currentMode) + 1) % usable.size.coerceAtLeast(1))
    val isOn = buds.isConnected
    Surface(10.dp, if (next != null) setMode(next) else actionStartActivity<MainActivity>()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
            val side = minOf(size.width - 24.dp, size.height - 48.dp).coerceIn(40.dp, 120.dp)
            val shape = shapeFor(if (isOn) buds.currentMode else NoiseControlMode.OFF)
            val pixels = px(side)
            Box(GlanceModifier.size(side), Alignment.Center) {
                Image(ImageProvider(remember(shape, pixels) { shapePicture(shape, pixels) }), null, GlanceModifier.fillMaxSize(), colorFilter = ColorFilter.tint(if (isOn) colors.primary else colors.surfaceVariant))
                Image(ImageProvider(modeDrawable(buds.currentMode)), null, GlanceModifier.size(side * .42f), colorFilter = ColorFilter.tint(if (isOn) colors.onPrimary else colors.onSurfaceVariant))
            }
            Spacer(GlanceModifier.height(4.dp))
            Text(words(if (isOn) buds.currentMode.displayNameRes else R.string.out_disconnected), maxLines = 1, style = TextStyle(colors.onSurface, 14.sp, FontWeight.Bold))
        }
    }
}

@Composable
fun BatteryContent(buds: BudsUiState) {
    val colors = GlanceTheme.colors
    val room = LocalSize.current.width - 32.dp
    Surface(16.dp, actionStartActivity<MainActivity>()) {
        if (!buds.isConnected) return@Surface Text(words(R.string.out_no_battery), style = TextStyle(colors.onSurfaceVariant, 14.sp, FontWeight.Bold, textAlign = TextAlign.Center))
        Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            listOf(R.string.home_left to buds.batteryL, R.string.home_right to buds.batteryR, R.string.buds_case to buds.batteryCase).forEachIndexed { i, (name, value) ->
                if (i > 0) Spacer(GlanceModifier.height(8.dp))
                Row(GlanceModifier.fillMaxWidth()) {
                    Text(words(name), GlanceModifier.defaultWeight(), TextStyle(colors.onSurface, 13.sp, FontWeight.Bold), 1)
                    Text(percent(value), style = TextStyle(colors.onSurface, 13.sp, FontWeight.Bold), maxLines = 1)
                }
                Wave(value, room)
            }
        }
    }
}

@Composable
private fun Wave(value: Int, width: Dp) {
    val colors = GlanceTheme.colors
    val w = px(width)
    val h = px(10.dp)
    val level = value.coerceAtLeast(0) / 100f
    Box(GlanceModifier.fillMaxWidth().height(10.dp)) {
        Image(ImageProvider(remember(value, w) { wavePicture(level, true, w, h) }), null, GlanceModifier.fillMaxSize(), ContentScale.FillBounds, ColorFilter.tint(colors.outline))
        if (value > 0) Image(ImageProvider(remember(value, w) { wavePicture(level, false, w, h) }), null, GlanceModifier.fillMaxSize(), ContentScale.FillBounds, ColorFilter.tint(if (value <= 15) colors.error else colors.primary))
    }
}
