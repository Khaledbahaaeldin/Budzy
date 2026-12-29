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
import com.benegedeniz.budsdynamiceq.ui.home.Battery
import com.benegedeniz.budsdynamiceq.ui.home.availableModes
import com.benegedeniz.budsdynamiceq.ui.home.canUse
import com.benegedeniz.budsdynamiceq.ui.home.caseBattery
import com.benegedeniz.budsdynamiceq.ui.home.currentMode
import com.benegedeniz.budsdynamiceq.ui.home.leftBattery
import com.benegedeniz.budsdynamiceq.ui.home.loadEarbuds
import com.benegedeniz.budsdynamiceq.ui.home.rightBattery
import com.benegedeniz.budsdynamiceq.ui.home.shapeFor
import com.benegedeniz.budsdynamiceq.ui.home.soundLetIn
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

/** Loose pieces on the wallpaper: the earbuds on the shape of their mode, a pill for each battery, and the modes below. */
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

fun batteryText(context: Context, buds: BudsUiState): String =
    if (buds.caseBattery.isKnown) context.getString(R.string.out_battery_case, buds.leftBattery.text, buds.rightBattery.text, buds.caseBattery.text)
    else context.getString(R.string.out_battery, buds.leftBattery.text, buds.rightBattery.text)

/** Where one tap leads: the next mode that can be used right now, or nothing when there is no other. */
internal fun nextMode(buds: BudsUiState): NoiseControlMode? {
    if (!buds.isConnected || !buds.effectiveModel.hasNoiseControl) return null
    val usable = availableModes(buds.effectiveModel).filter { buds.canUse(it) }
    return usable.getOrNull((usable.indexOf(buds.currentMode) + 1) % usable.size.coerceAtLeast(1))?.takeIf { it != buds.currentMode }
}

private val GAP = 8.dp

private fun GlanceModifier.tinted(@DrawableRes shape: Int, color: ColorProvider) = background(ImageProvider(shape), ContentScale.FillBounds, ColorFilter.tint(color))

private fun openApp(): Action = actionStartActivity<MainActivity>()

/** Text in a space that cannot grow follows the system's text size only a little. */
@Composable
private fun fitted(size: Float) = LocalContext.current.resources.configuration.fontScale.let { (size * minOf(it, 1.15f) / it).sp }

@Composable
fun NoiseControlContent(buds: BudsUiState, art: EarbudArt?) {
    val w = LocalSize.current.width
    val h = LocalSize.current.height
    val hasModes = buds.effectiveModel.hasNoiseControl
    val modes = if (buds.isConnected && hasModes) (if (h > 300.dp) 72.dp else 62.dp) else 0.dp
    // Without noise modes the batteries are the most useful thing a small widget can show.
    if (!hasModes && buds.isConnected && w < 200.dp && h <= 200.dp) return BatteryContent(buds)
    Box(GlanceModifier.fillMaxSize(), Alignment.Center) {
        when {
            w < 200.dp -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val pill = if (h > 200.dp) 46.dp else 0.dp
                ModeShape(buds, art, minOf(w, h - pill - if (h > 200.dp) GAP else 0.dp), isButton = true)
                if (h > 200.dp) {
                    Spacer(GlanceModifier.height(GAP))
                    Pill(null, w, pill) {
                        if (buds.isConnected) Row { listOf(buds.leftBattery, buds.rightBattery).forEach { Percent(it, if (w < 140.dp) 14f else 16f, GlanceModifier.padding(horizontal = 5.dp)) } }
                        else Label(words(R.string.connect), 15f)
                    }
                }
            }
            h < 170.dp -> Row(verticalAlignment = Alignment.CenterVertically) {
                val step = if (nextMode(buds) == null || w <= 280.dp) 0.dp else minOf(h, if (w > 330.dp) 86.dp else 74.dp)
                val shape = minOf(h, w * if (w <= 280.dp || w > 330.dp) .42f else .32f)
                ModeShape(buds, art, shape, isButton = step == 0.dp)
                Spacer(GlanceModifier.width(GAP))
                Batteries(buds, w - shape - GAP - if (step > 0.dp) step + GAP else 0.dp, h, isRow = h < 64.dp, withCase = false)
                if (step > 0.dp) {
                    Spacer(GlanceModifier.width(GAP))
                    StepButton(buds, step)
                }
            }
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val room = h - if (modes > 0.dp) modes + GAP else 0.dp
                if (h > 300.dp) {
                    val shape = minOf(w, room - GAP - 72.dp)
                    ModeShape(buds, art, shape, isButton = false)
                    Spacer(GlanceModifier.height(GAP))
                    StandingBatteries(buds, w, room - shape - GAP, 21f)
                } else Row {
                    val shape = minOf(room, w * .5f)
                    Box(GlanceModifier.size(shape, room), Alignment.Center) { ModeShape(buds, art, shape, isButton = false) }
                    Spacer(GlanceModifier.width(GAP))
                    Batteries(buds, w - shape - GAP, room, isRow = false, withCase = room >= 124.dp)
                }
                if (modes > 0.dp) {
                    Spacer(GlanceModifier.height(GAP))
                    Waves(buds, w, modes)
                }
            }
        }
    }
}

/** The earbuds on the shape of the mode. As a button it goes to the next mode, otherwise it opens the app. */
@Composable
private fun ModeShape(buds: BudsUiState, art: EarbudArt?, size: Dp, isButton: Boolean) {
    val colors = GlanceTheme.colors
    val mode = if (buds.isConnected) buds.currentMode else NoiseControlMode.OFF
    val shape = shapeFor(mode)
    val side = px(size)
    val next = if (isButton) nextMode(buds) else null
    val label = if (next != null) words(R.string.out_next, words(next.displayNameRes)) else words(if (buds.isConnected) R.string.app_name else R.string.out_tap)
    Box(GlanceModifier.size(size).clickable(if (next != null) setMode(next) else openApp()).semantics { contentDescription = label }, Alignment.Center) {
        val color = when (mode) {
            NoiseControlMode.NOISE_CANCELLATION -> colors.primary
            NoiseControlMode.ADAPTIVE -> colors.tertiaryContainer
            NoiseControlMode.TRANSPARENT -> colors.primaryContainer
            else -> colors.widgetBackground
        }
        Image(ImageProvider(remember(shape, side) { shapePicture(shape, side, side, side * 48f / 108f) }), null, GlanceModifier.fillMaxSize(), colorFilter = ColorFilter.tint(color))
        if (art != null) {
            Image(ImageProvider(remember(art, side, buds.isConnected, buds.placementL, buds.placementR) { pairPicture(art, buds, side * .6f, side, side) }), null, GlanceModifier.fillMaxSize())
        } else Image(ImageProvider(R.drawable.ic_earbuds), null, GlanceModifier.size(size * .4f), colorFilter = ColorFilter.tint(colors.onSurfaceVariant))
    }
}

/** The mode's shape as a button for one row: a tap goes to the next mode and the shape changes with it. */
@Composable
private fun StepButton(buds: BudsUiState, size: Dp) {
    val next = nextMode(buds) ?: return
    val shape = shapeFor(buds.currentMode)
    val side = px(size)
    val label = words(R.string.out_next, words(next.displayNameRes))
    Box(GlanceModifier.size(size).clickable(setMode(next)).semantics { contentDescription = label }, Alignment.Center) {
        Image(ImageProvider(remember(shape, side) { shapePicture(shape, side) }), null, GlanceModifier.fillMaxSize(), colorFilter = ColorFilter.tint(GlanceTheme.colors.primary))
        Image(ImageProvider(modeDrawable(buds.currentMode)), null, GlanceModifier.size(size * .4f), colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary))
    }
}

@Composable
private fun Label(text: String, size: Float, color: ColorProvider = GlanceTheme.colors.onSurface, weight: FontWeight = FontWeight.Bold) =
    Text(text, maxLines = 1, style = TextStyle(color, fitted(size), weight, textAlign = TextAlign.Center))

@Composable
private fun Percent(battery: Battery, size: Float, modifier: GlanceModifier = GlanceModifier) = Row(modifier, verticalAlignment = Alignment.CenterVertically) {
    Label(battery.text, size, if (battery.isLow) GlanceTheme.colors.error else GlanceTheme.colors.onSurface)
    if (battery.isCharging) Image(ImageProvider(R.drawable.ic_bolt), words(R.string.charging), GlanceModifier.size((size * .9f).dp), colorFilter = ColorFilter.tint(GlanceTheme.colors.primary))
}

/** A rounded piece that opens the app. [battery] fills it, from the left or from the bottom when it [stands]. */
@Composable
private fun Pill(battery: Battery?, width: Dp, height: Dp, stands: Boolean = false, content: @Composable () -> Unit) {
    val colors = GlanceTheme.colors
    val w = px(width)
    val h = px(height)
    val dp = px(1.dp).toFloat()
    val corner = minOf(30f * dp, w / 2f, h / 2f)
    Box(GlanceModifier.size(width, height).tinted(R.drawable.widget_round_card, colors.widgetBackground).clickable(openApp()), Alignment.Center) {
        if (battery != null && battery.isKnown) Image(
            ImageProvider(remember(battery.level, w, h, stands) { fillPicture(battery.level, stands, w, h, corner, minOf(18f * dp, corner)) }), null, GlanceModifier.fillMaxSize(), ContentScale.FillBounds,
            ColorFilter.tint(if (battery.isLow) colors.errorContainer else colors.primaryContainer),
        )
        content()
    }
}

@Composable
private fun named(buds: BudsUiState, withCase: Boolean) = listOfNotNull(
    words(R.string.home_left) to buds.leftBattery, words(R.string.home_right) to buds.rightBattery,
    (words(R.string.buds_case) to buds.caseBattery).takeIf { withCase && buds.caseBattery.isKnown },
)

@Composable
private fun Gone(width: Dp, height: Dp) = Pill(null, width, height) {
    Column(GlanceModifier.padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label(words(R.string.out_disconnected), minOf(18f, width.value / 8f))
        if (height >= 64.dp) Label(words(R.string.out_tap), minOf(14f, width.value / 11f), GlanceTheme.colors.onSurfaceVariant, FontWeight.Normal)
    }
}

/** Lying pills, below each other or in one thin row. */
@Composable
private fun Batteries(buds: BudsUiState, width: Dp, height: Dp, isRow: Boolean, withCase: Boolean) {
    if (!buds.isConnected) return Gone(width, height)
    val all = named(buds, withCase)
    val pillWidth = if (isRow) (width - GAP * (all.size - 1)) / all.size else width
    val pillHeight = if (isRow) height else (height - GAP * (all.size - 1)) / all.size
    val number = minOf(21f, pillHeight.value * .5f, pillWidth.value / 5f)

    @Composable
    fun pill(name: String, battery: Battery) = Pill(battery, pillWidth, pillHeight) {
        Row(GlanceModifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (pillWidth >= 96.dp) Box(GlanceModifier.defaultWeight(), Alignment.CenterStart) { Label(name, minOf(14f, number), GlanceTheme.colors.onSurfaceVariant, FontWeight.Medium) }
            Percent(battery, number)
        }
    }
    if (isRow) Row { all.forEachIndexed { i, (name, battery) -> if (i > 0) Spacer(GlanceModifier.width(GAP)); pill(name, battery) } }
    else Column { all.forEachIndexed { i, (name, battery) -> if (i > 0) Spacer(GlanceModifier.height(GAP)); pill(name, battery) } }
}

/** Upright pills that fill from the bottom. */
@Composable
private fun StandingBatteries(buds: BudsUiState, width: Dp, height: Dp, largest: Float) {
    if (!buds.isConnected) return Gone(width, height)
    val all = named(buds, true)
    val gap = 6.dp
    val each = (width - gap * (all.size - 1)) / all.size
    Row {
        all.forEachIndexed { i, (name, battery) ->
            if (i > 0) Spacer(GlanceModifier.width(gap))
            Pill(battery, each, height, stands = true) {
                Column(GlanceModifier.fillMaxSize().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Percent(battery, minOf(largest, each.value / if (battery.isCharging) 3.8f else 2.9f))
                    if (height > 100.dp) Spacer(GlanceModifier.defaultWeight())
                    Label(name, minOf(14f, each.value / 4f), GlanceTheme.colors.onSurfaceVariant, FontWeight.Medium)
                }
            }
        }
    }
}

/** The buttons of the home page: the chosen mode wide with its name and the sound it lets in, the others as icons. */
@Composable
private fun Waves(buds: BudsUiState, width: Dp, height: Dp) {
    val colors = GlanceTheme.colors
    val modes = availableModes(buds.effectiveModel)
    val closed = width * if (modes.size > 3) .14f else if (width < 330.dp) .16f else .19f
    val open = width - (closed + GAP) * (modes.size - 1)
    Row(GlanceModifier.width(width).height(height)) {
        modes.forEachIndexed { i, mode ->
            if (i > 0) Spacer(GlanceModifier.width(GAP))
            val name = words(mode.displayNameRes)
            val isOn = mode == buds.currentMode
            val canUse = buds.canUse(mode)
            val button = GlanceModifier.width(if (isOn) open else closed).height(height).semantics { contentDescription = name }
                .tinted(if (isOn) R.drawable.widget_round_on else R.drawable.widget_round_off, if (isOn) colors.primary else colors.widgetBackground)
                .clickable(if (canUse && !isOn) setMode(mode) else openApp())
            // Both forms are branches of one if. Leaving early instead breaks the update that turns one into the other.
            if (isOn) OpenWave(button, mode, name, open) else Box(button, Alignment.Center) {
                Image(ImageProvider(modeDrawable(mode)), null, GlanceModifier.size(26.dp), colorFilter = ColorFilter.tint(if (canUse) colors.onSurfaceVariant else colors.outline))
            }
        }
    }
}

@Composable
private fun OpenWave(modifier: GlanceModifier, mode: NoiseControlMode, name: String, open: Dp) {
    val colors = GlanceTheme.colors
    val hasIcon = open >= 130.dp
    val line = open - 34.dp - if (hasIcon) 34.dp else 0.dp
    Row(modifier.padding(start = 16.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        if (hasIcon) {
            Image(ImageProvider(modeDrawable(mode)), null, GlanceModifier.size(26.dp), colorFilter = ColorFilter.tint(colors.onPrimary))
            Spacer(GlanceModifier.width(8.dp))
        }
        Column {
            Label(name, minOf(17f, line.value / (name.length * .66f)), colors.onPrimary)
            val long = px(line)
            val tall = px(12.dp)
            Image(ImageProvider(remember(mode, long) { soundPicture(soundLetIn(mode), long, tall) }), null, GlanceModifier.size(line, 12.dp), ContentScale.FillBounds, ColorFilter.tint(colors.onPrimary))
        }
    }
}

@Composable
fun BatteryContent(buds: BudsUiState) {
    val size = LocalSize.current
    Box(GlanceModifier.fillMaxSize(), Alignment.Center) { StandingBatteries(buds, size.width, size.height, 24f) }
}
