package com.benegedeniz.budsdynamiceq.ui.buds

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.CustomEqualizer
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.ui.connect.ConnectingPage
import com.benegedeniz.budsdynamiceq.ui.connect.DevicesSheet
import com.benegedeniz.budsdynamiceq.ui.connect.ModelSheet
import com.benegedeniz.budsdynamiceq.ui.home.FinishSheet
import com.benegedeniz.budsdynamiceq.ui.home.HomeActions
import com.benegedeniz.budsdynamiceq.ui.home.HomeContent
import com.benegedeniz.budsdynamiceq.ui.home.HomeUi
import com.benegedeniz.budsdynamiceq.ui.home.shownPreset
import com.benegedeniz.budsdynamiceq.ui.kit.FullScreen
import com.benegedeniz.budsdynamiceq.ui.rules.RulesViewModel
import com.benegedeniz.budsdynamiceq.util.PermissionManager
import com.benegedeniz.budsdynamiceq.util.OfficialApp
import com.benegedeniz.budsdynamiceq.util.UpdateChecker
import kotlinx.coroutines.delay
import android.content.Intent

private const val ACCESS_DISMISSED = "notification_access_dismissed"

/** What another page can ask Home for. The sheets open above whatever is in front. */
enum class HomeRequest { CONNECT, MODEL, OTHER_EARBUDS }

/** Connects Home to the view models and owns its dialogs. What Home looks like lives in [HomeContent]. */
@Composable
fun BudsScreen(
    viewModel: BudsViewModel,
    rulesViewModel: RulesViewModel,
    isActive: Boolean = true,
    onFitTestClick: () -> Unit = {},
    onWearStateClick: () -> Unit = {},
    onSoundBalanceTestClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onFindMyBudsClick: () -> Unit = {},
    onEqualizerClick: () -> Unit = {},
    onOpenSearch: () -> Unit,
    onNeedsConnection: (String) -> Unit = {},
    request: HomeRequest? = null,
    onRequestSeen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE) }

    val uiState by viewModel.uiState.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val customBands1 by rulesViewModel.customEqBands1.collectAsState()
    val customBands2 by rulesViewModel.customEqBands2.collectAsState()
    val customBands3 by rulesViewModel.customEqBands3.collectAsState()
    val soundcoreStatus by viewModel.soundcoreStatus.collectAsState()
    val isUpdateAvailable by UpdateChecker.isUpdateAvailable.collectAsState()

    val isConnected = uiState.isConnected
    val isConnecting = uiState.isConnecting
    val pairedDevices = uiState.pairedDevices
    val savedDeviceMac = uiState.savedDeviceMac
    val savedDeviceName = remember(savedDeviceMac, pairedDevices) {
        pairedDevices.find { it.address == savedDeviceMac }?.let {
            try { it.name } catch (e: SecurityException) { null }
        } ?: savedDeviceMac
    }

    DisposableEffect(Unit) {
        viewModel.setHomePageVisible(true)
        onDispose { viewModel.setHomePageVisible(false) }
    }

    // Checked again on every return, because the permission is granted in system settings.
    var isNotificationGranted by remember { mutableStateOf(true) }
    LifecycleResumeEffect(context) {
        isNotificationGranted = PermissionManager.hasNotificationAccess(context)
        onPauseOrDispose {}
    }

    // The system can record it a moment later, so keep looking while Home asks for it.
    LaunchedEffect(isNotificationGranted, isActive) {
        while (!isNotificationGranted && isActive) {
            delay(1000)
            isNotificationGranted = PermissionManager.hasNotificationAccess(context)
        }
    }

    var showDevices by remember { mutableStateOf(false) }
    var showConnecting by remember { mutableStateOf(false) }
    var showModel by remember { mutableStateOf(false) }

    val isModelUnknown = isConnected && uiState.effectiveModel == BudsModel.UNKNOWN
    LaunchedEffect(isModelUnknown) {
        if (isModelUnknown) {
            delay(3000)
            showModel = true
        } else {
            showModel = false
        }
    }

    // Asks once per pair. The short wait lets the earbuds report their own colour first, so it is already chosen.
    var showFinishSheet by remember { mutableStateOf(false) }
    val shouldAskFinish = uiState.needsFinish && isActive && !showDevices && !showConnecting && !showModel
    LaunchedEffect(shouldAskFinish) {
        if (shouldAskFinish) {
            delay(1200)
            showFinishSheet = true
        }
    }

    fun connectSaved() {
        val savedDevice = pairedDevices.find { it.address == savedDeviceMac }
        if (savedDevice != null) viewModel.connectToDevice(savedDevice) else viewModel.startAutoConnect()
    }

    fun connect() {
        if (savedDeviceMac == null) {
            viewModel.refreshPairedDevices()
            showDevices = true
        } else {
            connectSaved()
            showConnecting = true
        }
    }

    // Another page asked for something, or the first run has just ended.
    LaunchedEffect(request) {
        when (request) {
            HomeRequest.CONNECT -> if (!isConnected && !isConnecting) connect() else if (isConnecting) showConnecting = true
            HomeRequest.MODEL -> showModel = true
            HomeRequest.OTHER_EARBUDS -> {
                viewModel.refreshPairedDevices()
                showDevices = true
            }
            null -> return@LaunchedEffect
        }
        onRequestSeen()
    }

    val needSound = stringResource(R.string.need_sound)
    val needFind = stringResource(R.string.need_find)
    val needFit = stringResource(R.string.need_fit)
    val needWear = stringResource(R.string.need_wear)
    fun ifConnected(reason: String, open: () -> Unit): () -> Unit = { if (isConnected) open() else onNeedsConnection(reason) }

    var isAccessDismissed by remember { mutableStateOf(prefs.getBoolean(ACCESS_DISMISSED, false)) }

    HomeContent(
        ui = HomeUi(
            buds = uiState,
            deviceName = savedDeviceName,
            isPlaying = isPlaying,
            customBands = when (uiState.shownPreset) {
                EqPreset.CUSTOM_1 -> customBands1
                EqPreset.CUSTOM_2 -> customBands2
                EqPreset.CUSTOM_3 -> customBands3
                else -> CustomEqualizer.FLAT
            },
            needsNotificationAccess = !isNotificationGranted && !isAccessDismissed,
            isUpdateAvailable = isUpdateAvailable,
            // Before the first answer the model may only be unknown because the pair was renamed.
            needsSoundcoreReport = isConnected && soundcoreStatus?.model == BudsModel.SOUNDCORE_OTHER,
            isActive = isActive,
        ),
        actions = HomeActions(
            onConnect = ::connect,
            onCancelConnect = {
                viewModel.disconnect(forget = false)
                showConnecting = false
            },
            onDisconnect = { viewModel.disconnect(forget = false) },
            onSelectDevice = {
                viewModel.refreshPairedDevices()
                showDevices = true
            },
            onChangeModel = { showModel = true },
            onChangeFinish = { showFinishSheet = true },
            onForgetDevice = { viewModel.disconnect(forget = true) },
            onGrantNotificationAccess = { PermissionManager.openNotificationAccess(context) },
            onDismissAccess = {
                isAccessDismissed = true
                prefs.edit().putBoolean(ACCESS_DISMISSED, true).apply()
            },
            onMode = viewModel::applyImmediateNoiseControl,
            onAmbientVolume = viewModel::setAmbientSoundVolume,
            onAncLevel = viewModel::setAncLevel,
            onPlayPause = viewModel::togglePlayback,
            onNext = viewModel::skipToNext,
            onEqualizer = ifConnected(needSound, onEqualizerClick),
            onFindEarbuds = ifConnected(needFind, onFindMyBudsClick),
            onFitTest = ifConnected(needFit, onFitTestClick),
            onBalance = ifConnected(needSound, onSoundBalanceTestClick),
            onWearActions = ifConnected(needWear, onWearStateClick),
            onShareReport = { viewModel.soundcoreReport()?.let { shareText(context, it) } },
            onSearch = onOpenSearch,
            onSettings = onSettingsClick,
        ),
        modifier = modifier,
    )

    if (showFinishSheet && isConnected) {
        FinishSheet(uiState, onPick = viewModel::setFinish, onClose = { showFinishSheet = false })
    } else if (showFinishSheet) {
        LaunchedEffect(Unit) { showFinishSheet = false }
    }

    if (showDevices) {
        DevicesSheet(
            devices = pairedDevices,
            savedMac = savedDeviceMac,
            onSelect = { device ->
                viewModel.connectToDevice(device)
                showConnecting = true
            },
            onRefresh = viewModel::refreshPairedDevices,
            onForget = { viewModel.disconnect(forget = true) },
            onClose = { showDevices = false },
        )
    }

    if (showConnecting) {
        val cancel = {
            viewModel.disconnect(forget = false)
            showConnecting = false
        }
        // Looked up again when the state changes and on return from its settings.
        val brand = uiState.effectiveModel.brand
        val officialApp = remember(uiState.isConnecting, isActive, brand) { OfficialApp.find(context, brand) }
        FullScreen(onClose = { if (isConnected) showConnecting = false else cancel() }) {
            ConnectingPage(
                buds = uiState,
                name = savedDeviceName ?: stringResource(R.string.buds_galaxy_buds_default),
                onOther = {
                    cancel()
                    viewModel.refreshPairedDevices()
                    showDevices = true
                },
                onCancel = cancel,
                onRetry = ::connectSaved,
                onDone = { showConnecting = false },
                officialApp = officialApp?.label,
                onOfficialApp = { officialApp?.openSettings(context) },
                brand = brand,
            )
        }
    }

    if (showModel) {
        ModelSheet(uiState.connectedModel, uiState.modelOverride, isModelUnknown, onPick = viewModel::setModelOverride, onClose = { showModel = false })
    }
}

/** Hands [text] to an app the owner picks. Budzy sends nothing by itself. */
private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}
