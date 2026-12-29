@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.benegedeniz.budsdynamiceq.ui.kit

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.ui.home.SearchHint
import com.benegedeniz.budsdynamiceq.ui.home.rememberPullToSearch
import com.benegedeniz.budsdynamiceq.ui.theme.LocalReduceMotion
import com.benegedeniz.budsdynamiceq.ui.theme.robotoFlexDisplay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The wide, heavy cut used for titles and states. */
fun display(size: Int, width: Float = 124f) = TextStyle(
    fontFamily = robotoFlexDisplay(width), fontSize = size.sp, lineHeight = (size * 1.12f).sp, letterSpacing = (-.02).em,
)

private val LocalInSheet = staticCompositionLocalOf { false }

/** Colour of rows and cards: one step above whatever they lie on. */
val cardColor: Color
    @Composable get() {
        val scheme = MaterialTheme.colorScheme
        return if (LocalInSheet.current && scheme.background.luminance() < .5f) scheme.surfaceVariant else scheme.surface
    }

/** Short messages with an optional undo, shown above everything on the main screen. */
class Notices(val host: SnackbarHostState, private val scope: CoroutineScope) {
    fun show(text: String, undo: String? = null, onUndo: () -> Unit = {}) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            if (host.showSnackbar(text, undo) == SnackbarResult.ActionPerformed) onUndo()
        }
    }
}

val LocalNotices = compositionLocalOf<Notices?> { null }

/** Gives everything inside a place to show [Notices], [lift] above the bottom of the screen. */
@Composable
fun NoticeHost(lift: Dp, content: @Composable () -> Unit) {
    val host = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notices = remember { Notices(host, scope) }
    CompositionLocalProvider(LocalNotices provides notices) {
        Box(Modifier.fillMaxSize()) {
            content()
            SnackbarHost(host, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = lift)) { Snackbar(it, shape = RoundedCornerShape(20.dp)) }
        }
    }
}

@Composable
fun BarButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, tint: Color = LocalContentColor.current) {
    IconButton(onClick, shapes = IconButtonDefaults.shapes(), modifier = modifier.size(48.dp), enabled = enabled) {
        Icon(icon, label, tint = if (enabled) tint else tint.copy(alpha = .38f))
    }
}

/** A scrolling screen: title bar, one readable column, and an optional row of buttons that stays in reach. */
@Composable
fun Page(
    title: String?,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    foot: (@Composable RowScope.() -> Unit)? = null,
    hasNavBar: Boolean = false,
    onSearch: (() -> Unit)? = null,
    scroll: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val pull = rememberPullToSearch({ scroll.value == 0 }) { onSearch?.invoke() }
    val pulled by animateFloatAsState(pull.distance, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "pull")
    CompositionLocalProvider(LocalContentColor provides scheme.onBackground) {
        Box(modifier.fillMaxSize().background(scheme.background).imePadding()) {
            if (onSearch != null) SearchHint(pull, Modifier.align(Alignment.TopCenter).padding(top = statusBar + 8.dp))
            Column(
                Modifier
                    .fillMaxSize()
                    .then(if (onSearch != null) Modifier.nestedScroll(pull) else Modifier)
                    .graphicsLayer { translationY = pulled * .5f }
                    .verticalScroll(scroll)
                    .padding(top = statusBar + 8.dp, bottom = navBar + if (foot != null) 112.dp else if (hasNavBar) 128.dp else 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 592.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
                    if (title != null) TitleBar(title, onBack, onClose, actions)
                    content()
                }
            }
            Box(Modifier.fillMaxWidth().height(statusBar).background(scheme.background.copy(alpha = .92f)))
            if (foot != null) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(0f to scheme.background.copy(alpha = 0f), .3f to scheme.background))
                        .padding(bottom = navBar),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        Modifier.widthIn(max = 592.dp).fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        content = foot,
                    )
                }
            }
        }
    }
}

@Composable
private fun TitleBar(title: String, onBack: (() -> Unit)?, onClose: (() -> Unit)?, actions: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) BarButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack, Modifier.graphicsLayer { translationX = -8.dp.toPx() })
        if (onClose != null) BarButton(Icons.Rounded.Close, stringResource(R.string.close), onClose, Modifier.graphicsLayer { translationX = -8.dp.toPx() })
        Text(
            title, style = display(26), color = MaterialTheme.colorScheme.onBackground, maxLines = 2,
            modifier = Modifier.weight(1f).padding(start = if (onBack == null && onClose == null) 4.dp else 0.dp).semantics { heading() },
        )
        actions()
    }
}

/** Heading over a group of rows. */
@Composable
fun SubHead(text: String, modifier: Modifier = Modifier) = Text(
    text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp), color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier.padding(start = 6.dp, end = 6.dp, top = 26.dp, bottom = 10.dp).semantics { heading() },
)

@Composable
fun Lead(text: String, modifier: Modifier = Modifier) = Text(
    text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 21.sp, letterSpacing = 0.sp),
    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier.padding(start = 6.dp, end = 6.dp, bottom = 18.dp).widthIn(max = 420.dp),
)

/** Centred state: a big line and an explanation under it. */
@Composable
fun Statement(title: String, text: String?, modifier: Modifier = Modifier, size: Int = 36) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = display(size), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onBackground)
        if (!text.isNullOrEmpty()) {
            Text(
                text, style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp), textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(max = 340.dp),
            )
        }
    }
}

// ---- Sheets ----

/** Lets a button inside a sheet play the closing motion before its action runs. */
class SheetScope internal constructor(private val state: SheetState?, private val scope: CoroutineScope, private val onClose: () -> Unit) {
    fun close(then: () -> Unit = {}) {
        if (state == null) {
            onClose()
            then()
            return
        }
        scope.launch { state.hide() }.invokeOnCompletion {
            onClose()
            then()
        }
    }
}

@Composable
fun BudzySheet(
    onClose: () -> Unit,
    title: String?,
    text: String? = null,
    end: (@Composable SheetScope.() -> Unit)? = null,
    buttons: (@Composable RowScope.(SheetScope) -> Unit)? = null,
    scrolls: Boolean = true,
    content: @Composable ColumnScope.(SheetScope) -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val sheet = remember(state) { SheetScope(state, scope, onClose) }
    ModalBottomSheet(
        onDismissRequest = onClose, sheetState = state, containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
    ) { SheetBody(sheet, title, text, end, buttons, scrolls, Modifier, content) }
}

/** What a sheet shows, apart from the window it lives in, so tests can draw it. */
@Composable
fun SheetBody(
    sheet: SheetScope,
    title: String?,
    text: String?,
    end: (@Composable SheetScope.() -> Unit)?,
    buttons: (@Composable RowScope.(SheetScope) -> Unit)?,
    scrolls: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(SheetScope) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalInSheet provides true, LocalContentColor provides scheme.onSurface) {
        Column(modifier.fillMaxWidth().imePadding().padding(horizontal = 16.dp)) {
            if (title != null) {
                Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 16.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = display(26), color = scheme.onSurface, modifier = Modifier.semantics { heading() })
                        if (text != null) {
                            Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 21.sp, letterSpacing = 0.sp), color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                    end?.invoke(sheet)
                }
            }
            Column(Modifier.weight(1f, fill = false).fillMaxWidth().then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier)) { content(sheet) }
            if (buttons != null) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) { buttons(sheet) }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** For tests and previews: a sheet body without its window. */
@Composable
fun FlatSheet(
    title: String?, text: String? = null, end: (@Composable SheetScope.() -> Unit)? = null,
    buttons: (@Composable RowScope.(SheetScope) -> Unit)? = null, scrolls: Boolean = true, content: @Composable ColumnScope.(SheetScope) -> Unit,
) {
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(top = 32.dp)) {
        SheetBody(remember { SheetScope(null, scope) {} }, title, text, end, buttons, scrolls, content = content)
    }
}

// ---- Dialogs ----

/** A question in the middle of the screen. It grows in from just under full size, never from nothing. */
@Composable
fun BudzyDialog(
    onClose: () -> Unit,
    title: String,
    text: String?,
    art: (@Composable () -> Unit)? = null,
    buttons: @Composable RowScope.() -> Unit,
) {
    BasicAlertDialog(onClose) { DialogBody(title, text, art, buttons) }
}

@Composable
fun DialogBody(title: String, text: String?, art: (@Composable () -> Unit)?, buttons: @Composable RowScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val still = LocalReduceMotion.current
    val arrival = remember { Animatable(if (still) 1f else 0f) }
    val spring = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    LaunchedEffect(Unit) { arrival.animateTo(1f, spring) }
    CompositionLocalProvider(LocalInSheet provides true, LocalContentColor provides scheme.onSurface) {
        Column(
            Modifier
                .graphicsLayer {
                    val s = .92f + .08f * arrival.value
                    scaleX = s
                    scaleY = s
                }
                .background(scheme.surfaceContainerLow, RoundedCornerShape(36.dp))
                .padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 18.dp)
                .widthIn(max = 400.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            art?.invoke()
            Text(title, style = display(25), color = scheme.onSurface, modifier = Modifier.semantics { heading() })
            if (text != null) Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 21.sp, letterSpacing = 0.sp), color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()))
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp), content = buttons,
            )
        }
    }
}

private tailrec fun Context.activity(): Activity? = this as? Activity ?: (this as? ContextWrapper)?.baseContext?.activity()

/** Covers the whole screen, bars included, whatever page opened it. */
@Composable
fun FullScreen(onClose: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        val isLight = MaterialTheme.colorScheme.background.luminance() > .5f
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            window.setDimAmount(0f)
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = isLight
                isAppearanceLightNavigationBars = isLight
            }
        }
        val still = LocalReduceMotion.current
        val arrival = remember { Animatable(if (still) 1f else 0f) }
        val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
        LaunchedEffect(Unit) { arrival.animateTo(1f, spring) }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = (arrival.value * 1.6f).coerceIn(0f, 1f)
                translationY = (1f - arrival.value) * 48.dp.toPx()
            },
        ) { NoticeHost(96.dp, content) }
    }
}
