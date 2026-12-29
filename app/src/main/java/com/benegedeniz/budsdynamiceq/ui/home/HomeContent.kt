@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.CustomEqualizer
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.ui.connect.EarbudMenu
import com.benegedeniz.budsdynamiceq.ui.connect.shortName
import com.benegedeniz.budsdynamiceq.ui.kit.Blob
import com.benegedeniz.budsdynamiceq.ui.kit.rememberEarbudArt
import com.benegedeniz.budsdynamiceq.ui.kit.Btn
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.NoticeCard
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import com.benegedeniz.budsdynamiceq.ui.theme.robotoFlexDisplay

/** Everything Home draws. No view models here, so any state can be rendered in a test. */
data class HomeUi(
    val buds: BudsUiState = BudsUiState(),
    val deviceName: String? = null,
    val isPlaying: Boolean = false,
    val customBands: List<Int> = CustomEqualizer.FLAT,
    val needsNotificationAccess: Boolean = false,
    val isUpdateAvailable: Boolean = false,
    /** A Soundcore pair has answered, but nobody has described its model yet. */
    val needsSoundcoreReport: Boolean = false,
    /** False while another tab or page covers Home; stops free-running motion. */
    val isActive: Boolean = true,
)

class HomeActions(
    val onConnect: () -> Unit = {},
    val onCancelConnect: () -> Unit = {},
    val onDisconnect: () -> Unit = {},
    val onSelectDevice: () -> Unit = {},
    val onChangeModel: () -> Unit = {},
    val onChangeFinish: () -> Unit = {},
    val onForgetDevice: () -> Unit = {},
    val onGrantNotificationAccess: () -> Unit = {},
    val onDismissAccess: () -> Unit = {},
    val onMode: (NoiseControlMode) -> Unit = {},
    val onAmbientVolume: (Int) -> Unit = {},
    val onAncLevel: (Int) -> Unit = {},
    val onPlayPause: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onEqualizer: () -> Unit = {},
    val onFindEarbuds: () -> Unit = {},
    val onFitTest: () -> Unit = {},
    val onBalance: () -> Unit = {},
    val onWearActions: () -> Unit = {},
    val onShareReport: () -> Unit = {},
    val onSearch: () -> Unit = {},
    val onSettings: () -> Unit = {},
)

private val SEARCH_PULL = 88.dp

@Composable
fun HomeContent(ui: HomeUi, actions: HomeActions, modifier: Modifier = Modifier) {
    val buds = ui.buds
    val model = buds.effectiveModel
    val modes = remember(model) { availableModes(model) }
    // The mode a finger on the shape is about to choose. The page shows it before it is asked for.
    var aimed by remember(model) { mutableStateOf<NoiseControlMode?>(null) }
    val shownMode = aimed ?: buds.currentMode
    val scheme = MaterialTheme.colorScheme
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val listState = rememberLazyListState()
    val pull = rememberPullToSearch({ !listState.canScrollBackward }, actions.onSearch)
    val pulled by animateFloatAsState(pull.distance, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "pull")

    CompositionLocalProvider(LocalContentColor provides scheme.onBackground) {
    Box(modifier.fillMaxSize().background(scheme.background)) {
        SearchHint(pull, Modifier.align(Alignment.TopCenter).padding(top = statusBar + 8.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_list")
                .nestedScroll(pull)
                .graphicsLayer { translationY = pulled * .5f },
            contentPadding = PaddingValues(top = statusBar + 8.dp, bottom = 128.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item("header") { HomeHeader(ui, actions) }

            if (ui.needsNotificationAccess) {
                item("access") {
                    NoticeCard(
                        stringResource(R.string.access_title), stringResource(R.string.access_text), isError = false,
                        modifier = Modifier.homeWidth().padding(top = 8.dp).animateItem(),
                    ) {
                        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Btn(stringResource(R.string.turn_on), actions.onGrantNotificationAccess, small = true)
                            Btn(stringResource(R.string.not_now), actions.onDismissAccess, kind = ButtonKind.TEXT, small = true, contentColor = scheme.onTertiaryContainer)
                        }
                    }
                }
            }

            if (ui.needsSoundcoreReport) {
                item("report") {
                    NoticeCard(
                        stringResource(R.string.report_title), stringResource(R.string.report_text), isError = false,
                        modifier = Modifier.homeWidth().padding(top = 8.dp).animateItem(),
                    ) {
                        Btn(stringResource(R.string.report_share), actions.onShareReport, Modifier.padding(top = 14.dp), small = true)
                    }
                }
            }

            item("hero") {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.homeWidth(0.dp)) {
                        NoiseHero(buds, modes, ui.isActive, aimed, { aimed = it }, actions.onMode)
                        if (buds.hasBattery) RingLabels(buds, Modifier.matchParentSize())
                    }
                    HeroText(ui, shownMode)
                }
            }

            if (buds.isConnected) {
                if (model.hasNoiseControl) item("modes") {
                    Column(Modifier.homeWidth().padding(top = 18.dp)) {
                        ModeWaves(modes, shownMode, buds::canUse, actions.onMode, isActive = ui.isActive)
                        SpringVisibility(buds.currentMode == NoiseControlMode.TRANSPARENT && model.supportsTransparentVolume) {
                            AmbientVolume(buds, actions.onAmbientVolume, Modifier.padding(top = 18.dp))
                        }
                        SpringVisibility(buds.currentMode == NoiseControlMode.NOISE_CANCELLATION && model.supportsAncLevel) {
                            AncStrength(buds, actions.onAncLevel, Modifier.padding(top = 18.dp))
                        }
                    }
                }
                buds.currentMetadata?.takeIf { it.displayString.isNotBlank() }?.let { song ->
                    item("playing") {
                        NowPlaying(song, ui.isPlaying, buds.lastMatchedRule, actions.onPlayPause, actions.onNext, Modifier.homeWidth().padding(top = 26.dp))
                    }
                }
            } else {
                item("connect") {
                    if (buds.isConnecting) {
                        FilledTonalButton(actions.onCancelConnect, Modifier.padding(top = 20.dp).heightIn(min = 56.dp).widthIn(min = 180.dp)) {
                            Text(stringResource(R.string.cancel), style = MaterialTheme.typography.titleMedium)
                        }
                    } else {
                        Button(
                            actions.onConnect,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.padding(top = 20.dp).heightIn(min = 56.dp).widthIn(min = 180.dp),
                        ) { Text(stringResource(R.string.connect), style = MaterialTheme.typography.titleMedium) }
                    }
                }
            }

            item("tiles") { HomeTiles(ui, actions, Modifier.homeWidth().padding(top = 26.dp)) }
        }

        // Keeps the clock readable once content scrolls under it.
        Box(Modifier.fillMaxWidth().height(statusBar).background(scheme.background.copy(alpha = .92f)))
    }
    }
}

/** One readable column, also on tablets and unfolded screens. */
private fun Modifier.homeWidth(side: Dp = 16.dp) = padding(horizontal = side).widthIn(max = 560.dp).fillMaxWidth()

@Composable
private fun HomeHeader(ui: HomeUi, actions: HomeActions) {
    Row(Modifier.homeWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { EarbudBadge(ui.buds, ui.deviceName, actions) }
        IconButton(actions.onSearch) { Icon(Icons.Rounded.Search, stringResource(R.string.search)) }
        IconButton(actions.onSettings) {
            BadgedBox(badge = { if (ui.isUpdateAvailable) Badge() }) {
                Icon(Icons.Rounded.Settings, stringResource(R.string.settings))
            }
        }
    }
}

/** Which earbuds these are and whether they are here. Opens what can be done with them, or the list to pick from. */
@Composable
private fun EarbudBadge(buds: BudsUiState, deviceName: String?, actions: HomeActions) {
    val scheme = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }
    val art by rememberEarbudArt(buds.finish)
    val options = stringResource(R.string.device_options)
    val name = when {
        buds.effectiveModel == BudsModel.UNKNOWN -> stringResource(R.string.app_name)
        // Several Soundcore pairs share one model code, so their own name says it better.
        buds.effectiveModel.brand == BudsBrand.SOUNDCORE && deviceName.orEmpty().startsWith("soundcore", ignoreCase = true) -> BudsBrand.shorten(deviceName.orEmpty())
        else -> buds.effectiveModel.shortName()
    }
    val status = stringResource(if (buds.isConnected) R.string.connected else if (buds.isConnecting) R.string.connecting else R.string.buds_disconnected)
    Box {
        Row(
            Modifier.testTag("earbud_badge").semantics { onClick(options, null) }
                .springClickable(30.dp, 22.dp, .96f) { if (buds.isConnected) menuOpen = true else actions.onSelectDevice() }
                .background(scheme.surface).heightIn(min = 58.dp).padding(start = 6.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Blob(RadialShape.Cookie9, 48.dp, if (buds.isConnected) scheme.primaryContainer else scheme.surfaceContainerHighest) {
                val picture = art
                if (picture == null) Icon(Icons.Rounded.Headphones, null, tint = scheme.onSurfaceVariant)
                else Canvas(Modifier.fillMaxSize()) { drawBud(picture.left, center, 48.dp.toPx() / 180f, 0f, if (buds.isConnected) 1f else .5f) }
            }
            Column(Modifier.weight(1f, fill = false).padding(start = 10.dp, end = 6.dp)) {
                Text(
                    name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSurface, fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, lineHeight = 22.sp), modifier = Modifier.semantics { heading() },
                )
                Text(status, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp, letterSpacing = 0.sp), color = scheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ExpandMore, null, tint = scheme.onSurfaceVariant)
        }
        EarbudMenu(
            buds, menuOpen && buds.isConnected, { menuOpen = false }, onColor = actions.onChangeFinish, onModel = actions.onChangeModel,
            onOther = actions.onSelectDevice, onDisconnect = actions.onDisconnect, onForget = actions.onForgetDevice,
        )
    }
}

/** The mode in words. Its width axis follows the mode: squeezed when noise is cut, wide open when it is let in. */
@Composable
private fun HeroText(ui: HomeUi, mode: NoiseControlMode) {
    val buds = ui.buds
    val width by animateFloatAsState(
        when {
            !buds.isConnected -> 100f
            mode == NoiseControlMode.NOISE_CANCELLATION -> 78f
            mode == NoiseControlMode.ADAPTIVE -> 100f
            mode == NoiseControlMode.TRANSPARENT -> 138f
            else -> 118f
        },
        MaterialTheme.motionScheme.defaultSpatialSpec(), label = "nameWidth",
    )
    val name = when {
        buds.isConnected -> stringResource(if (buds.effectiveModel.hasNoiseControl) mode.displayNameRes else buds.effectiveModel.withoutModesRes)
        buds.isConnecting -> stringResource(R.string.connecting)
        else -> stringResource(R.string.buds_disconnected)
    }
    val detail = when {
        !buds.isConnected && buds.isDropping -> stringResource(if (buds.isConnecting) R.string.connecting_again else R.string.home_dropped)
        !buds.isConnected -> ui.deviceName ?: stringResource(R.string.choose_your_earbuds)
        buds.effectiveModel == BudsModel.SOUNDCORE_OTHER -> ui.deviceName ?: buds.effectiveModel.shortName()
        !buds.effectiveModel.hasNoiseControl -> stringResource(if (buds.effectiveModel.brand == BudsBrand.SOUNDCORE) R.string.home_no_modes_detail else R.string.home_open_ear_detail)
        !buds.anyWorn -> stringResource(R.string.home_wear_to_switch)
        !buds.bothWorn && !buds.oneEarbudNoiseControlEnabled -> stringResource(R.string.home_wear_both)
        else -> stringResource(
            when (mode) {
                NoiseControlMode.NOISE_CANCELLATION -> R.string.home_anc_detail
                NoiseControlMode.ADAPTIVE -> R.string.home_adaptive_detail
                NoiseControlMode.TRANSPARENT -> R.string.home_transparent_detail
                else -> R.string.home_off_detail
            }
        )
    }
    Column(
        Modifier.homeWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            name, maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = robotoFlexDisplay(width), fontWeight = FontWeight.ExtraBold, lineHeight = 50.sp),
            color = MaterialTheme.colorScheme.onBackground,
            autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = 42.sp, stepSize = 2.sp),
        )
        Text(
            detail, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun SpringVisibility(visible: Boolean, content: @Composable () -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible,
        enter = expandVertically(motion.defaultSpatialSpec(), expandFrom = Alignment.Top) + fadeIn(motion.defaultEffectsSpec()),
        exit = shrinkVertically(motion.defaultSpatialSpec(), shrinkTowards = Alignment.Top) + fadeOut(motion.fastEffectsSpec()),
    ) { content() }
}

// ---- Pull down to search ----

internal class PullToSearch(
    val threshold: Float,
    private val isAtTop: () -> Boolean,
    private val onSearch: () -> Unit,
) : NestedScrollConnection {
    var distance by mutableFloatStateOf(0f)
    val isReady get() = distance > threshold

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        if (available.y > 0 && isAtTop()) {
            distance += available.y
            return Offset(0f, available.y)
        }
        if (available.y < 0 && distance > 0f) {
            val used = minOf(distance, -available.y)
            distance -= used
            return Offset(0f, -used)
        }
        return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (distance == 0f) return Velocity.Zero
        if (isReady) onSearch()
        distance = 0f
        return available
    }
}

@Composable
internal fun rememberPullToSearch(isAtTop: () -> Boolean, onSearch: () -> Unit): PullToSearch {
    val threshold = with(LocalDensity.current) { SEARCH_PULL.toPx() }
    val search by rememberUpdatedState(onSearch)
    return remember(threshold) { PullToSearch(threshold, isAtTop) { search() } }
}

@Composable
internal fun SearchHint(pull: PullToSearch, modifier: Modifier) {
    val haptics = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val isReady = pull.isReady
    LaunchedEffect(isReady) {
        if (isReady) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
    }
    val ready by animateFloatAsState(if (isReady) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "ready")
    if (pull.distance <= 0f) return
    Row(
        modifier
            .graphicsLayer {
                alpha = (pull.distance / (pull.threshold * .6f)).coerceIn(0f, 1f)
                val s = .94f + .06f * ready
                scaleX = s
                scaleY = s
            }
            .background(scheme.secondaryContainer, MaterialTheme.shapes.extraLarge)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.Search, null, Modifier.size(18.dp), tint = scheme.onSecondaryContainer)
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(if (isReady) R.string.release_to_search_app_wide else R.string.pull_down_to_search),
            style = MaterialTheme.typography.labelLarge, color = scheme.onSecondaryContainer,
        )
    }
}
