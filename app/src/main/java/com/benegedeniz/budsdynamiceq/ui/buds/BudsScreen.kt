package com.benegedeniz.budsdynamiceq.ui.buds

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.CustomEqualizer
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.ui.components.verticalScrollbar
import com.benegedeniz.budsdynamiceq.ui.home.FinishSheet
import com.benegedeniz.budsdynamiceq.ui.home.HomeActions
import com.benegedeniz.budsdynamiceq.ui.home.HomeContent
import com.benegedeniz.budsdynamiceq.ui.home.HomeUi
import com.benegedeniz.budsdynamiceq.ui.home.shownPreset
import com.benegedeniz.budsdynamiceq.ui.rules.RulesViewModel
import com.benegedeniz.budsdynamiceq.util.PermissionManager
import com.benegedeniz.budsdynamiceq.util.UpdateChecker
import kotlinx.coroutines.delay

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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE) }

    val uiState by viewModel.uiState.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val pauseMediaOnConversation by rulesViewModel.pauseMediaOnConversationEnabled.collectAsState()
    val playMediaOnAnc by rulesViewModel.playMediaOnAncEnabled.collectAsState()
    val customBands1 by rulesViewModel.customEqBands1.collectAsState()
    val customBands2 by rulesViewModel.customEqBands2.collectAsState()
    val customBands3 by rulesViewModel.customEqBands3.collectAsState()
    val isUpdateAvailable by UpdateChecker.isUpdateAvailable.collectAsState()

    val isConnected = uiState.isConnected
    val isConnecting = uiState.isConnecting
    val pairedDevices = uiState.pairedDevices
    val savedDeviceMac = uiState.savedDeviceMac
    val modelOverride = uiState.modelOverride
    val connectedModel = uiState.connectedModel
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

    var showDeviceDialog by remember { mutableStateOf(false) }
    var showConnectingDialog by remember { mutableStateOf(false) }
    var showModelDialog by remember { mutableStateOf(false) }

    val isModelUnknown = isConnected && uiState.effectiveModel == BudsModel.UNKNOWN
    LaunchedEffect(isModelUnknown) {
        if (isModelUnknown) {
            delay(3000)
            showModelDialog = true
        } else {
            showModelDialog = false
        }
    }

    // Asks once per pair. The short wait lets the earbuds report their own colour first, so it is already chosen.
    var showFinishSheet by remember { mutableStateOf(false) }
    val shouldAskFinish = uiState.needsFinish && isActive && !showDeviceDialog && !showConnectingDialog && !showModelDialog
    LaunchedEffect(shouldAskFinish) {
        if (shouldAskFinish) {
            delay(1200)
            showFinishSheet = true
        }
    }

    HomeContent(
        ui = HomeUi(
            buds = uiState,
            deviceName = savedDeviceName,
            isPlaying = isPlaying,
            pauseOnTransparent = pauseMediaOnConversation,
            playOnAnc = playMediaOnAnc,
            customBands = when (uiState.shownPreset) {
                EqPreset.CUSTOM_1 -> customBands1
                EqPreset.CUSTOM_2 -> customBands2
                EqPreset.CUSTOM_3 -> customBands3
                else -> CustomEqualizer.FLAT
            },
            needsNotificationAccess = !isNotificationGranted,
            isUpdateAvailable = isUpdateAvailable,
            isActive = isActive,
        ),
        actions = HomeActions(
            onConnect = {
                if (savedDeviceMac == null) {
                    viewModel.refreshPairedDevices()
                    showDeviceDialog = true
                } else {
                    val savedDevice = pairedDevices.find { it.address == savedDeviceMac }
                    if (savedDevice != null) viewModel.connectToDevice(savedDevice) else viewModel.startAutoConnect()
                    showConnectingDialog = true
                }
            },
            onCancelConnect = {
                viewModel.disconnect(forget = false)
                showConnectingDialog = false
            },
            onDisconnect = { viewModel.disconnect(forget = false) },
            onSelectDevice = {
                viewModel.refreshPairedDevices()
                showDeviceDialog = true
            },
            onChangeModel = { showModelDialog = true },
            onChangeFinish = { showFinishSheet = true },
            onForgetDevice = { viewModel.disconnect(forget = true) },
            onGrantNotificationAccess = { PermissionManager.openNotificationAccess(context) },
            onMode = viewModel::applyImmediateNoiseControl,
            onAmbientVolume = viewModel::setAmbientSoundVolume,
            onAncLevel = viewModel::setAncLevel,
            onPlayPause = viewModel::togglePlayback,
            onNext = viewModel::skipToNext,
            onEqualizer = onEqualizerClick,
            onFindEarbuds = onFindMyBudsClick,
            onFitTest = onFitTestClick,
            onBalance = onSoundBalanceTestClick,
            onWearActions = onWearStateClick,
            onConversationDetection = viewModel::setConversationDetection,
            onPauseOnTransparent = { rulesViewModel.setPauseMediaOnConversation(it, prefs) },
            onPlayOnAnc = { rulesViewModel.setPlayMediaOnAnc(it, prefs) },
            onOneEarbud = viewModel::setOneEarbudNoiseControl,
            onAmbientDuringCalls = viewModel::setUseAmbientSoundDuringCalls,
            onInEarForCalls = viewModel::setInEarDetectionForCalls,
            onDoubleTapEdge = viewModel::setDoubleTapEdgeEnabled,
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

    if (showDeviceDialog) {
        com.benegedeniz.budsdynamiceq.ui.components.DeviceSelectionDialog(
            pairedDevices = pairedDevices,
            savedDeviceMac = savedDeviceMac,
            isConnected = isConnected,
            isConnecting = isConnecting,
            isBluetoothEnabled = viewModel.isBluetoothEnabled(),
            onSelectDevice = { device ->
                viewModel.connectToDevice(device)
                showDeviceDialog = false
                showConnectingDialog = true
            },
            onRefresh = { viewModel.refreshPairedDevices() },
            onForgetDevice = { viewModel.disconnect(forget = true) },
            onDismissRequest = { showDeviceDialog = false }
        )
    }

    if (showConnectingDialog) {
        com.benegedeniz.budsdynamiceq.ui.components.ConnectingDialog(
            deviceName = savedDeviceName ?: stringResource(R.string.buds_galaxy_buds_default),
            macAddress = savedDeviceMac,
            isConnected = isConnected,
            onCancel = {
                viewModel.disconnect(forget = false)
                showConnectingDialog = false
            },
            onForgetAndSelectOther = {
                viewModel.disconnect(forget = true)
                showConnectingDialog = false
                viewModel.refreshPairedDevices()
                showDeviceDialog = true
            },
            onDismissRequest = { showConnectingDialog = false }
        )
    }

    if (showModelDialog) {
        AlertDialog(
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = { 
                if (!isModelUnknown) {
                    showModelDialog = false 
                }
            },
            title = {
                Text(stringResource(R.string.device_model), style = MaterialTheme.typography.titleLarge)
            },
            text = {
                val scrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .verticalScroll(scrollState)
                        .verticalScrollbar(scrollState),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (connectedModel != BudsModel.UNKNOWN) {
                        Text(
                            text = stringResource(R.string.buds_auto_detected, stringResource(connectedModel.displayNameRes)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    } else if (isModelUnknown) {
                        Text(
                            text = stringResource(R.string.buds_auto_detect_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    
                    // Auto-detect option
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                viewModel.setModelOverride(null)
                                if (connectedModel != BudsModel.UNKNOWN) {
                                    showModelDialog = false
                                }
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = modelOverride == null,
                            onClick = {
                                viewModel.setModelOverride(null)
                                if (connectedModel != BudsModel.UNKNOWN) {
                                    showModelDialog = false
                                }
                            }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.auto_detect),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.detect_model_from_firmware_version),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 8.dp))
                    
                    // Manual model options
                    val models = BudsModel.entries - BudsModel.UNKNOWN
                    models.forEach { model ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    viewModel.setModelOverride(model)
                                    showModelDialog = false
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = modelOverride == model,
                                onClick = {
                                    viewModel.setModelOverride(model)
                                    showModelDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(model.displayNameRes),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (!isModelUnknown) {
                    TextButton(onClick = { showModelDialog = false }) {
                        Text(stringResource(R.string.close))
                    }
                }
            }
        )
    }
}
