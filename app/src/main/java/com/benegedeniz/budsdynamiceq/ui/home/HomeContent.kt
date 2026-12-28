@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.CustomEqualizer
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import com.benegedeniz.budsdynamiceq.ui.theme.robotoFlexDisplay

/** Everything Home draws. No view models here, so any state can be rendered in a test. */
data class HomeUi(
    val buds: BudsUiState = BudsUiState(),
    val deviceName: String? = null,
    val isPlaying: Boolean = false,
    val pauseOnTransparent: Boolean = false,
    val playOnAnc: Boolean = false,
    val customBands: List<Int> = CustomEqualizer.FLAT,
    val needsNotificationAccess: Boolean = false,
    val isUpdateAvailable: Boolean = false,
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
    val onConversationDetection: (Boolean) -> Unit = {},
    val onPauseOnTransparent: (Boolean) -> Unit = {},
    val onPlayOnAnc: (Boolean) -> Unit = {},
    val onOneEarbud: (Boolean) -> Unit = {},
    val onAmbientDuringCalls: (Boolean) -> Unit = {},
    val onInEarForCalls: (Boolean) -> Unit = {},
    val onDoubleTapEdge: (Boolean) -> Unit = {},
    val onSearch: () -> Unit = {},
    val onSettings: () -> Unit = {},
)

private val SEARCH_PULL = 88.dp

@Composable
fun HomeContent(ui: HomeUi, actions: HomeActions, modifier: Modifier = Modifier) {
    val buds = ui.buds
    val model = buds.effectiveModel
    val modes = remember(model) { availableModes(model) }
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
                    Button(
                        onClick = actions.onGrantNotificationAccess,
                        modifier = Modifier.homeWidth().padding(top = 8.dp).heightIn(min = 56.dp),
                        colors = ButtonDefaults.buttonColors(scheme.errorContainer, scheme.onErrorContainer),
                    ) { Text(stringResource(R.string.allow_notifications_required), textAlign = TextAlign.Center) }
                }
            }

            item("hero") {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NoiseHero(buds, modes, ui.isActive, actions.onMode)
                    HeroText(ui)
                }
            }

            if (buds.isConnected) {
                item("modes") {
                    Column(Modifier.homeWidth().padding(top = 18.dp)) {
                        ModeGroup(modes, buds.currentMode, buds::canUse, actions.onMode)
                        SpringVisibility(buds.currentMode == NoiseControlMode.TRANSPARENT && model.supportsTransparentVolume) {
                            AmbientVolume(buds, actions.onAmbientVolume, Modifier.padding(top = 18.dp))
                        }
                        SpringVisibility(buds.currentMode == NoiseControlMode.NOISE_CANCELLATION && model.supportsAncLevel) {
                            AncStrength(buds, actions.onAncLevel, Modifier.padding(top = 18.dp))
                        }
                    }
                }
                if (maxOf(buds.batteryL, buds.batteryR, buds.batteryCase) >= 0) {
                    item("battery") { Batteries(buds, Modifier.homeWidth().padding(top = 26.dp)) }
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
            item("automatic") { AutomaticSettings(ui, actions, Modifier.homeWidth().padding(top = 28.dp)) }
            item("more") { MoreSettings(buds, actions, Modifier.homeWidth().padding(top = 28.dp)) }
        }

        // Keeps the clock readable once content scrolls under it.
        Box(Modifier.fillMaxWidth().height(statusBar).background(scheme.background.copy(alpha = .92f)))
    }
    }
}

/** One readable column, also on tablets and unfolded screens. */
private fun Modifier.homeWidth() = padding(horizontal = 16.dp).widthIn(max = 560.dp).fillMaxWidth()

@Composable
private fun HomeHeader(ui: HomeUi, actions: HomeActions) {
    val buds = ui.buds
    var menuOpen by remember { mutableStateOf(false) }
    val title = if (buds.effectiveModel == BudsModel.UNKNOWN) {
        stringResource(R.string.bud_buddy)
    } else {
        stringResource(buds.effectiveModel.displayNameRes).removePrefix("Galaxy ")
    }
    Row(Modifier.homeWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = robotoFlexDisplay(120f), fontSize = 28.sp, lineHeight = 36.sp),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        IconButton(actions.onSearch) { Icon(Icons.Rounded.Search, stringResource(R.string.search)) }
        IconButton(actions.onSettings) {
            BadgedBox(badge = { if (ui.isUpdateAvailable) Badge() }) {
                Icon(Icons.Rounded.Settings, stringResource(R.string.settings))
            }
        }
        if (buds.isConnected) {
            Box {
                IconButton({ menuOpen = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.device_options)) }
                DeviceMenu(buds, menuOpen, { menuOpen = false }, actions)
            }
        }
    }
}

@Composable
private fun DeviceMenu(buds: BudsUiState, isOpen: Boolean, onClose: () -> Unit, actions: HomeActions) {
    val error = MaterialTheme.colorScheme.error
    fun pick(action: () -> Unit): () -> Unit = { onClose(); action() }
    DropdownMenu(isOpen, onClose, shape = MaterialTheme.shapes.large) {
        DropdownMenuItem(
            { Text(stringResource(R.string.disconnect)) }, pick(actions.onDisconnect),
            leadingIcon = { Icon(Icons.Rounded.PowerSettingsNew, null) },
        )
        DropdownMenuItem(
            { Text(stringResource(R.string.select_another_device)) }, pick(actions.onSelectDevice),
            leadingIcon = { Icon(Icons.Rounded.Bluetooth, null) },
        )
        DropdownMenuItem(
            {
                Column {
                    Text(stringResource(R.string.change_model))
                    val name = stringResource(buds.effectiveModel.displayNameRes)
                    Text(
                        stringResource(if (buds.modelOverride != null) R.string.buds_override else R.string.buds_auto, name),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            pick(actions.onChangeModel),
            leadingIcon = { Icon(Icons.Rounded.Tune, null) },
        )
        buds.finish?.let { finish ->
            DropdownMenuItem(
                {
                    Column {
                        Text(stringResource(R.string.change_finish))
                        Text(
                            stringResource(finish.nameRes),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                pick(actions.onChangeFinish),
                leadingIcon = { Icon(Icons.Rounded.Palette, null) },
            )
        }
        DropdownMenuItem(
            { Text(stringResource(R.string.forget_device), color = error) }, pick(actions.onForgetDevice),
            leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = error) },
        )
    }
}

/** The mode in words. Its width axis follows the mode: squeezed when noise is cut, wide open when it is let in. */
@Composable
private fun HeroText(ui: HomeUi) {
    val buds = ui.buds
    val mode = buds.currentMode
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
        buds.isConnected -> stringResource(mode.displayNameRes)
        buds.isConnecting -> stringResource(R.string.connecting)
        else -> stringResource(R.string.buds_disconnected)
    }
    val detail = when {
        !buds.isConnected -> ui.deviceName ?: stringResource(R.string.choose_your_galaxy_buds)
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

private class PullToSearch(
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
private fun rememberPullToSearch(isAtTop: () -> Boolean, onSearch: () -> Unit): PullToSearch {
    val threshold = with(LocalDensity.current) { SEARCH_PULL.toPx() }
    val search by rememberUpdatedState(onSearch)
    return remember(threshold) { PullToSearch(threshold, isAtTop) { search() } }
}

@Composable
private fun SearchHint(pull: PullToSearch, modifier: Modifier) {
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
