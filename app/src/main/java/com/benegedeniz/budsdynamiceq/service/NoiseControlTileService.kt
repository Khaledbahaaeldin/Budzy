package com.benegedeniz.budsdynamiceq.service

import android.os.Build
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsController
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.repository.SettingsRepository
import com.benegedeniz.budsdynamiceq.di.ServiceLocator
import com.benegedeniz.budsdynamiceq.ui.home.withoutModesRes
import com.benegedeniz.budsdynamiceq.ui.widget.modeDrawable
import com.benegedeniz.budsdynamiceq.util.LanguageUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@RequiresApi(Build.VERSION_CODES.N)
class NoiseControlTileService : TileService() {

    private lateinit var budsController: BudsController
    private lateinit var settingsRepository: SettingsRepository
    
    private val scope = CoroutineScope(Dispatchers.Main)
    private var observeJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        budsController = ServiceLocator.provideBudsController(this)
        settingsRepository = ServiceLocator.provideSettingsRepository(this)
    }

    override fun onStartListening() {
        super.onStartListening()
        observeJob?.cancel()
        observeJob = scope.launch {
            combine(
                budsController.isConnected,
                budsController.activeNoiseControl,
                budsController.effectiveModel
            ) { connected, activeMode, model ->
                Triple(connected, activeMode, model.hasNoiseControl)
            }.collect { (connected, activeMode, hasModes) ->
                updateTileState(connected, activeMode, hasModes)
            }
        }
    }

    override fun onStopListening() {
        super.onStopListening()
        observeJob?.cancel()
    }

    private fun updateTileState(connected: Boolean, activeMode: NoiseControlMode?, hasModes: Boolean) {
        val tile = qsTile ?: return
        val words = LanguageUtils.setLocale(this)
        val mode = activeMode?.takeIf { hasModes } ?: NoiseControlMode.OFF
        tile.label = words.getString(R.string.qs_tile_label)
        tile.subtitle = words.getString(if (!connected) R.string.out_disconnected else if (hasModes) mode.displayNameRes else budsController.effectiveModel.value.withoutModesRes)
        tile.icon = Icon.createWithResource(this, modeDrawable(if (connected) mode else NoiseControlMode.OFF))
        tile.state = if (!connected || !hasModes) Tile.STATE_UNAVAILABLE else if (mode == NoiseControlMode.OFF) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        val connected = budsController.isConnected.value
        if (!connected || !budsController.effectiveModel.value.hasNoiseControl) return

        val currentMode = budsController.activeNoiseControl.value
        val behavior = settingsRepository.getTileBehavior()
        val supportsTransparencyNC = budsController.effectiveModel.value.supportsTransparencyNC

        val nextMode = budsController.effectiveModel.value.ambientToggle(currentMode) ?: when (behavior) {
            0 -> { // ANC <-> Transparent
                if (currentMode == NoiseControlMode.NOISE_CANCELLATION) {
                    if (supportsTransparencyNC) NoiseControlMode.TRANSPARENT else NoiseControlMode.OFF
                } else {
                    NoiseControlMode.NOISE_CANCELLATION
                }
            }
            1 -> { // ANC <-> Off
                if (currentMode == NoiseControlMode.NOISE_CANCELLATION) NoiseControlMode.OFF else NoiseControlMode.NOISE_CANCELLATION
            }
            2 -> { // Transparent <-> Off
                if (currentMode == NoiseControlMode.TRANSPARENT) NoiseControlMode.OFF else {
                    if (supportsTransparencyNC) NoiseControlMode.TRANSPARENT else NoiseControlMode.NOISE_CANCELLATION
                }
            }
            3 -> { // Cycle All
                when (currentMode) {
                    NoiseControlMode.NOISE_CANCELLATION -> if (supportsTransparencyNC) NoiseControlMode.TRANSPARENT else NoiseControlMode.OFF
                    NoiseControlMode.TRANSPARENT -> NoiseControlMode.OFF
                    NoiseControlMode.OFF -> NoiseControlMode.NOISE_CANCELLATION
                    else -> NoiseControlMode.NOISE_CANCELLATION
                }
            }
            else -> NoiseControlMode.NOISE_CANCELLATION
        }

        budsController.sendNoiseControl(nextMode)
    }
}
