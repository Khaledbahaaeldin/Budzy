@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.ui.home.springClickable
import com.benegedeniz.budsdynamiceq.ui.kit.BarButton
import com.benegedeniz.budsdynamiceq.ui.kit.BudzySwitch
import com.benegedeniz.budsdynamiceq.ui.kit.IconBlob
import com.benegedeniz.budsdynamiceq.ui.kit.display
import com.benegedeniz.budsdynamiceq.ui.kit.drawPair
import com.benegedeniz.budsdynamiceq.ui.kit.drawShape
import com.benegedeniz.budsdynamiceq.ui.kit.rememberEarbudArt
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val CORNER = 30.dp
private val GAP = 8.dp

/** The four tones of one tile: its face, the shape on it, its ink and the quieter ink. */
internal class TileColors(val face: Color, val shape: Color, val ink: Color, val soft: Color)

private fun tone(lightness: Float, chroma: Float, hue: Float): Color {
    val a = hue / 180f * PI.toFloat()
    return Color(lightness, chroma * cos(a), chroma * sin(a), 1f, ColorSpaces.Oklab).convert(ColorSpaces.Srgb)
}

@Composable
internal fun tileColors(hue: Float): TileColors {
    val isDark = MaterialTheme.colorScheme.background.luminance() < .5f
    return remember(hue, isDark) {
        if (isDark) TileColors(tone(.32f, .05f, hue), tone(.395f, .065f, hue), tone(.92f, .05f, hue), tone(.83f, .06f, hue))
        else TileColors(tone(.91f, .05f, hue), tone(.85f, .072f, hue), tone(.37f, .12f, hue), tone(.45f, .1f, hue))
    }
}

/** Dresses switches, rows and buttons inside in the colours of the tile. */
@Composable
internal fun TileTheme(colors: TileColors, onFace: Boolean, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dressed = scheme.copy(primary = colors.ink, onPrimary = colors.face, primaryContainer = colors.face, onPrimaryContainer = colors.ink)
    MaterialTheme(if (onFace) dressed.copy(surfaceContainerHighest = colors.face, outline = colors.soft) else dressed) {
        CompositionLocalProvider(LocalContentColor provides if (onFace) colors.ink else scheme.onBackground, content = content)
    }
}

/** What one tile shows. */
internal class TileFace(
    val page: SettingsPage, val name: String, val state: String,
    /** The switch people reach for most on this page. */
    val main: EarbudSwitch? = null, val isDim: Boolean = false,
)

private enum class Form { SMALL, TALL, WIDE }

/** The tiles, and the page one of them opens into. The tile itself grows into the page, and shrinks back when it closes. */
@Composable
internal fun SettingsTiles(
    ui: SettingsUi, faces: List<TileFace>, page: SettingsPage?, onPage: (SettingsPage?) -> Unit, onBack: () -> Unit, onTheme: (Int) -> Unit, modifier: Modifier = Modifier,
    top: @Composable () -> Unit = {}, body: @Composable ColumnScope.(SettingsPage) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var shown by remember { mutableStateOf(page) }
    if (page != null) shown = page
    val open = remember { Animatable(if (page != null) 1f else 0f) }
    LaunchedEffect(page) {
        if (page != null) open.animateTo(1f, spring(.8f, 330f, .0005f))
        else {
            open.animateTo(0f, spring(.95f, 420f, .002f))
            shown = null
        }
    }
    val places = remember { mutableStateMapOf<SettingsPage, Rect>() }
    val frame = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val scroll = rememberScrollState()
    val current = shown
    BackHandler(page != null) { onPage(null) }

    Box(modifier.fillMaxSize().background(scheme.background)) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val s = 1f - .04f * open.value.coerceIn(0f, 1f)
                scaleX = s
                scaleY = s
            }.then(if (page != null) Modifier.clearAndSetSemantics {} else Modifier),
        ) {
            Box(Modifier.fillMaxSize().onGloballyPositioned { frame[0] = it }) {
                Grid(ui, faces, current, scroll, onBack, onTheme, { onPage(it) }, { tile, at -> frame[0]?.takeIf { it.isAttached }?.let { places[tile] = it.localBoundingBoxOf(at, false) } }, top)
            }
        }
        val face = faces.firstOrNull { it.page == current }
        if (current != null && face != null) {
            val colors = tileColors(current.hue)
            fun window(size: Size): Rect {
                val from = places[current] ?: Rect(0f, 0f, size.width, size.height)
                val v = open.value
                return Rect(from.left * (1 - v), from.top * (1 - v), from.right + (size.width - from.right) * v, from.bottom + (size.height - from.bottom) * v)
            }
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val c = open.value.coerceIn(0f, 1f)
                    shape = WindowShape(window(size), if (c < 1f) (30 - 16 * c).dp.toPx() else 0f)
                    clip = true
                }.background(colors.face),
            ) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        val at = window(size)
                        translationX = at.left + (at.width - size.width) / 2
                        translationY = at.top
                        alpha = (open.value * 3f).coerceIn(0f, 1f)
                    },
                ) { OpenPage(ui, face, colors, { onPage(null) }) { body(current) } }
                val showsTile by remember { derivedStateOf { open.value < .32f } }
                val from = places[current]
                if (showsTile && from != null) {
                    val size = with(LocalDensity.current) { from.size.toDpSize() }
                    Box(
                        Modifier.size(size).clearAndSetSemantics {}.graphicsLayer {
                            val at = window(from.size)
                            translationX = from.left * (1 - open.value)
                            translationY = at.top
                            alpha = (1f - open.value * 3.2f).coerceIn(0f, 1f)
                        },
                    ) { Tile(ui, face, form(face.page), scroll, 0, {}, {}, Modifier.fillMaxSize()) }
                }
            }
        }
    }
}

private class WindowShape(private val window: Rect, private val corner: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = Outline.Rounded(RoundRect(window, CornerRadius(corner)))
}

private fun form(page: SettingsPage) = when (page) {
    SettingsPage.BUDS, SettingsPage.ABOUT -> Form.WIDE
    SettingsPage.LOOK -> Form.TALL
    else -> Form.SMALL
}

@Composable
private fun Grid(
    ui: SettingsUi, faces: List<TileFace>, hidden: SettingsPage?, scroll: ScrollState, onBack: () -> Unit, onTheme: (Int) -> Unit, onOpen: (SettingsPage) -> Unit,
    onPlace: (SettingsPage, LayoutCoordinates) -> Unit, top: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Large text needs taller tiles, though not in step with it.
    val cell = 148.dp * (1f + (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f) * .95f)
    val small = faces.filter { form(it.page) == Form.SMALL }

    @Composable
    fun tile(face: TileFace, modifier: Modifier, form: Form = form(face.page)) = Tile(
        ui, face, form, scroll, faces.indexOf(face), onTheme, { onOpen(face.page) },
        modifier.onGloballyPositioned { onPlace(face.page, it) }.graphicsLayer { alpha = if (face.page == hidden) 0f else 1f },
    )

    @Composable
    fun wide(page: SettingsPage) = faces.firstOrNull { it.page == page }?.let { tile(it, Modifier.fillMaxWidth().height(cell)) }

    CompositionLocalProvider(LocalContentColor provides scheme.onBackground) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(top = statusBar + 8.dp, bottom = navBar + 32.dp).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(GAP)) {
                Row(Modifier.height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    BarButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack, Modifier.graphicsLayer { translationX = -8.dp.toPx() })
                    Text(stringResource(R.string.settings), style = display(30, 112f), modifier = Modifier.semantics { heading() })
                }
                top()
                wide(SettingsPage.BUDS)
                Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
                    tile(faces.first { it.page == SettingsPage.LOOK }, Modifier.weight(1f).height(cell * 2 + GAP))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GAP)) { small.take(2).forEach { tile(it, Modifier.fillMaxWidth().height(cell)) } }
                }
                small.drop(2).chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(GAP)) { pair.forEach { tile(it, Modifier.weight(1f).height(cell)) } }
                }
                wide(SettingsPage.ABOUT)
            }
        }
        Box(Modifier.fillMaxWidth().height(statusBar).background(scheme.background.copy(alpha = .92f)))
    }
}

@Composable
private fun Tile(ui: SettingsUi, face: TileFace, form: Form, scroll: ScrollState, index: Int, onTheme: (Int) -> Unit, onOpen: () -> Unit, modifier: Modifier) {
    val page = face.page
    val colors = tileColors(page.hue)
    val path = remember { Path() }
    TileTheme(colors, onFace = true) {
        Box(
            modifier.testTag("tile_${page.name}").springClickable(CORNER, 24.dp, .965f, onClick = onOpen).drawBehind {
                drawRect(colors.face)
                // The big shape turns while the page scrolls, neighbours in opposite directions.
                val (side, right, bottom) = when (form) {
                    Form.SMALL -> Triple(150f, 34f, 44f)
                    Form.TALL -> Triple(220f, 62f, 56f)
                    Form.WIDE -> Triple(210f, 26f, 62f)
                }
                val turn = (if (index % 2 == 0) 1 else -1) * scroll.value / density * .0021f
                drawShape(path, page.shape.radii, colors.shape, side.dp.toPx() * .433f, turn, Offset(size.width - (side / 2 - right).dp.toPx(), size.height - (side / 2 - bottom).dp.toPx()))
            },
        ) {
            if (page == SettingsPage.BUDS) BudsPicture(ui, Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 8.dp).size(166.dp, 112.dp))
            Column(Modifier.fillMaxSize().padding(16.dp).graphicsLayer { alpha = if (face.isDim) .6f else 1f }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    IconBlob(page.shape, 44.dp, colors.shape, page.icon, colors.ink, iconSize = 24.dp)
                    face.main?.let { BudzySwitch(it.checked, it.onChange, it.enabled, Modifier.requiredHeight(44.dp).semantics { contentDescription = it.title }) }
                }
                Spacer(Modifier.weight(1f))
                if (page == SettingsPage.LOOK) ThemeButtons(ui.view.theme, colors, onTheme, Modifier.padding(bottom = 14.dp))
                Text(
                    face.name, style = display(21, 106f).copy(lineHeight = 24.sp), color = colors.ink, maxLines = if (' ' in face.name) 2 else 1, softWrap = ' ' in face.name,
                    autoSize = TextAutoSize.StepBased(11.sp, 21.sp, 1.sp), modifier = Modifier.fillMaxWidth(if (page == SettingsPage.BUDS) .55f else 1f),
                )
                Text(
                    face.state, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 17.5.sp, letterSpacing = 0.sp), color = colors.soft, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp).fillMaxWidth(if (page == SettingsPage.BUDS) .55f else 1f),
                )
            }
        }
    }
}

@Composable
private fun ThemeButtons(selected: Int, colors: TileColors, onPick: (Int) -> Unit, modifier: Modifier) = Row(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    themes.forEachIndexed { i, (label, icon) ->
        val isOn = i == selected
        val corner by animateDpAsState(if (isOn) 24.dp else 14.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "theme")
        Box(
            Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(corner.coerceAtLeast(4.dp))).background(if (isOn) colors.ink else colors.ink.copy(alpha = .1f))
                .selectable(isOn, role = Role.RadioButton) { onPick(i) },
            Alignment.Center,
        ) { Icon(icon, stringResource(label), tint = if (isOn) colors.face else colors.ink) }
    }
}

@Composable
private fun BudsPicture(ui: SettingsUi, modifier: Modifier) {
    val art by rememberEarbudArt(ui.buds.finish)
    Canvas(modifier) { art?.let { drawPair(it, size.height / 196f, 0f, alpha = if (ui.buds.isConnected) 1f else .55f) } }
}

/** A page behind a tile: a tall header in the tile's colours, then its settings. */
@Composable
private fun OpenPage(ui: SettingsUi, face: TileFace, colors: TileColors, onBack: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    val path = remember { Path() }
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(Modifier.fillMaxSize().background(scheme.background).testTag("page_${face.page.name}")) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = navBar + 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            TileTheme(colors, onFace = true) {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp)).drawBehind {
                        drawRect(colors.face)
                        drawShape(path, face.page.shape.radii, colors.shape, 143.dp.toPx(), scroll.value / density * .0026f, Offset(size.width - 105.dp.toPx(), size.height - 75.dp.toPx()))
                    },
                ) {
                    if (face.page == SettingsPage.BUDS) BudsPicture(ui, Modifier.align(Alignment.TopEnd).padding(top = statusBar + 14.dp, end = 14.dp).size(180.dp, 122.dp))
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = statusBar + 14.dp, bottom = 20.dp)) {
                        Box(Modifier.size(48.dp).springClickable(24.dp, 16.dp, .9f, onClick = onBack).background(colors.shape), Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), tint = colors.ink)
                        }
                        Spacer(Modifier.height(64.dp))
                        Text(face.name, style = display(38, 104f), color = colors.ink, modifier = Modifier.padding(start = 4.dp).semantics { heading() })
                        Text(face.state, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, letterSpacing = 0.sp), color = colors.soft, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
                    }
                }
            }
            TileTheme(colors, onFace = false) { Column(Modifier.widthIn(max = 592.dp).fillMaxWidth().padding(horizontal = 16.dp).padding(top = 14.dp), content = body) }
        }
        Box(Modifier.fillMaxWidth().height(statusBar).graphicsLayer { alpha = (scroll.value / 160.dp.toPx() - 1f).coerceIn(0f, .92f) }.background(scheme.background))
    }
}
