package com.benegedeniz.budsdynamiceq.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.EarCurves
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.HearIdCopy
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.SoundcoreSession
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.SoundcoreStatus
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.CustomEqualizer
import com.benegedeniz.budsdynamiceq.data.model.EqRule
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.FitTestResult
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import com.benegedeniz.budsdynamiceq.data.repository.DeviceStateRepository
import com.benegedeniz.budsdynamiceq.data.repository.SettingsRepository
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.IOException
import java.util.UUID

class BudsController(
    private val context: Context,
    val deviceState: DeviceStateRepository,
    val settingsRepo: SettingsRepository,
    private val openLink: (BluetoothDevice, UUID) -> BudsLink = SocketLink::open,
    private val retryDelayMs: Long = 2000,
    private val soundcoreWaitMs: Long = 500,
) {
    companion object {
        private const val TAG = "BudsController"
    }

    private val bluetoothManager: BluetoothManager? = context.getSystemService(BluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    @Volatile private var socket: BudsLink? = null
    @Volatile private var wire = BudsWire.MODERN
    @Volatile private var brand = BudsBrand.SAMSUNG
    @Volatile private var service: UUID = wire.serviceUuid
    private val soundcore = MutableStateFlow<SoundcoreSession?>(null)
    private var connectionJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)
    private val packetParser = BudsPacketParser(deviceState, settingsRepo, this)

    val isConnected = deviceState.isConnected.asStateFlow()
    val isConnecting = deviceState.isConnecting.asStateFlow()
    val isDropping = deviceState.isDropping.asStateFlow()
    val savedDeviceMac = deviceState.savedDeviceMac.asStateFlow()
    val isSpatialActive = deviceState.isSpatialActive.asStateFlow()
    val isHomePageVisible = deviceState.isHomePageVisible
    val connectedModel = deviceState.connectedModel.asStateFlow()
    val modelOverride = deviceState.modelOverride.asStateFlow()
    val savedFinish = deviceState.savedFinish.asStateFlow()
    val detectedFinish = deviceState.detectedFinish.asStateFlow()
    
    val effectiveModel = deviceState.modelOverride
        .combine(deviceState.connectedModel, ::pickModel)
        .stateIn(scope, SharingStarted.Eagerly, deviceState.modelOverride.value ?: BudsModel.UNKNOWN)

    /** What the connected Soundcore pair reports; null for Galaxy Buds and until the first answer. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val soundcoreStatus: StateFlow<SoundcoreStatus?> = soundcore
        .flatMapLatest { it?.status ?: flowOf(null) }
        .stateIn(scope, SharingStarted.Eagerly, null)
    val lastSoundcoreState: ByteArray? get() = soundcore.value?.lastState

    val activeImuSide = deviceState.activeImuSide.asStateFlow()
    val activeImuReason = deviceState.activeImuReason.asStateFlow()

    enum class ImuSide { LEFT, RIGHT, UNKNOWN }

    val invertPitch = combine(deviceState.activeImuSide, effectiveModel) { side, model ->
        if (model == BudsModel.BUDS_2 || model == BudsModel.BUDS_2_PRO) {
            side == ImuSide.RIGHT
        } else {
            side == ImuSide.LEFT
        }
    }.stateIn(scope, SharingStarted.Eagerly, false)

    val spatialDataFlow = deviceState.spatialDataFlow.asSharedFlow()
    val rawSpatialDataFlow = deviceState.rawSpatialDataFlow.asSharedFlow()
    val batteryL = deviceState.batteryL.asStateFlow()
    val batteryR = deviceState.batteryR.asStateFlow()
    val batteryCase = deviceState.batteryCase.asStateFlow()
    val chargingL = deviceState.chargingL.asStateFlow()
    val chargingR = deviceState.chargingR.asStateFlow()
    val chargingCase = deviceState.chargingCase.asStateFlow()
    val temperatureL = deviceState.temperatureL.asStateFlow()
    val temperatureR = deviceState.temperatureR.asStateFlow()
    val placementL = deviceState.placementL.asStateFlow()
    val placementR = deviceState.placementR.asStateFlow()
    val fitTestResultL = deviceState.fitTestResultL.asStateFlow()
    val fitTestResultR = deviceState.fitTestResultR.asStateFlow()
    val isFitTestScreenOpen = deviceState.isFitTestScreenOpen.asStateFlow()
    
    val isSearching = deviceState.isSearching.asStateFlow()
    val isLeftMuted = deviceState.isLeftMuted.asStateFlow()
    val isRightMuted = deviceState.isRightMuted.asStateFlow()

    val conversationDetectionEnabled = deviceState.conversationDetectionEnabled.asStateFlow()
    val oneEarbudNoiseControlEnabled = deviceState.oneEarbudNoiseControlEnabled.asStateFlow()
    val useAmbientSoundDuringCalls = deviceState.useAmbientSoundDuringCalls.asStateFlow()
    val inEarDetectionForCalls = deviceState.inEarDetectionForCalls.asStateFlow()
    val doubleTapEdgeEnabled = deviceState.doubleTapEdgeEnabled.asStateFlow()
    val ambientSoundVolume = deviceState.ambientSoundVolume.asStateFlow()
    val ancLevel = deviceState.ancLevel.asStateFlow()
    val stereoBalance = deviceState.stereoBalance.asStateFlow()
    val lastMatchedRule = deviceState.lastMatchedRule.asStateFlow()
    val manualPreset = deviceState.manualPreset.asStateFlow()
    val customEqBands1 = deviceState.customEqBands1.asStateFlow()
    val customEqBands2 = deviceState.customEqBands2.asStateFlow()
    val customEqBands3 = deviceState.customEqBands3.asStateFlow()
    val manualNoiseControl = deviceState.manualNoiseControl.asStateFlow()
    val activeNoiseControl = deviceState.activeNoiseControl.asStateFlow()

    private var targetDevice: BluetoothDevice? = null
    class QueuedPacket(val data: ByteArray, val isNc: Boolean = false, val ncMode: NoiseControlMode? = null)
    private val _packetQueue = Channel<QueuedPacket>(Channel.UNLIMITED)
    private val packetQueue = object {
        fun trySend(data: ByteArray) = _packetQueue.trySend(QueuedPacket(data))
    }

    private var keepAliveJob: Job? = null
    private var lastConnectedTime = 0L

    // NC and EQ state
    private var lastEqSendTimestamp: Long = 0
    private var lastSentEq: EqPreset? = null
    private var lastSentNcMode: NoiseControlMode? = null
    private var lastNcSendTimestamp: Long = 0
    @Volatile private var lastConfirmedNcMode: NoiseControlMode? = null
    private var ncRetryJob: Job? = null
    val lastAppNcSendTimestamp: Long get() = lastNcSendTimestamp

    init {
        deviceState.savedDeviceMac.value = settingsRepo.getSavedMacAddress()
        deviceState.connectedModel.value = settingsRepo.getDetectedModel(deviceState.savedDeviceMac.value ?: "")
        deviceState.modelOverride.value = settingsRepo.getModelOverride(deviceState.savedDeviceMac.value ?: "")
        deviceState.savedFinish.value = settingsRepo.getFinish(deviceState.savedDeviceMac.value ?: "")
        deviceState.ambientSoundVolume.value = settingsRepo.getAmbientSoundVolume(deviceState.savedDeviceMac.value)
        deviceState.ancLevel.value = settingsRepo.getAncLevel(deviceState.savedDeviceMac.value)
        loadCustomEqBands()
        
        scope.launch(Dispatchers.IO) {
            for (packet in _packetQueue) {
                if (packet.isNc && packet.ncMode != lastSentNcMode) {
                    Log.i(TAG, "Skipping obsolete NC packet: ${packet.ncMode}")
                    continue
                }
                // Read before the brand: connect() sets the brand first, so a Soundcore link is never taken for a Samsung one.
                val link = socket
                if (brand != BudsBrand.SAMSUNG) continue
                try {
                    link?.output?.write(packet.data)
                    delay(250) // Hardware processing buffer time
                    if (packet.isNc) {
                        writeCustomEqFollowup()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to send queued packet: ${e.message}")
                }
            }
        }

        scope.launch(Dispatchers.IO) {
            while (isActive) {
                if (deviceState.isConnected.value) {
                    if (!deviceState.isSpatialActive.value || deviceState.isHomePageVisible.value) {
                        packetQueue.trySend(packet(0x26.toByte(), byteArrayOf())) 
                    }
                }
                delay(15000)
            }
        }
    }

    fun startFitTest() {
        val payload = byteArrayOf(1)
        sendSppPacket(157.toByte(), payload)
        deviceState.fitTestResultL.value = FitTestResult.UNKNOWN
        deviceState.fitTestResultR.value = FitTestResult.UNKNOWN
    }

    fun stopFitTest() {
        val payload = byteArrayOf(0)
        sendSppPacket(157.toByte(), payload)
    }

    fun startFindMyEarbuds(ringWhileWearing: Boolean) {
        val msgId = if (ringWhileWearing) 166.toByte() else 160.toByte()
        sendSppPacket(msgId, byteArrayOf())
        deviceState.isSearching.value = true
        deviceState.isLeftMuted.value = false
        deviceState.isRightMuted.value = false
    }

    fun stopFindMyEarbuds() {
        sendSppPacket(161.toByte(), byteArrayOf())
        deviceState.isSearching.value = false
    }

    fun muteEarbud(leftMuted: Boolean, rightMuted: Boolean) {
        val payload = byteArrayOf(
            (if (leftMuted) 1 else 0).toByte(),
            (if (rightMuted) 1 else 0).toByte()
        )
        sendSppPacket(162.toByte(), payload)
        deviceState.isLeftMuted.value = leftMuted
        deviceState.isRightMuted.value = rightMuted
    }

    private fun packet(msgId: Byte, payload: ByteArray) = SppPacketEncoder.buildPacket(msgId, payload, wire)

    private fun sendSppPacket(msgId: Byte, payload: ByteArray) {
        val packet = packet(msgId, payload)
        packetQueue.trySend(packet)
    }

    private fun disableHardwareAutoPause() {
        sendSppPacket(SppPacketEncoder.MSG_ID_PAUSE_MEDIA_WHEN_ONE_BUD_REMOVED, byteArrayOf(0))
    }

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    fun setModelOverride(model: BudsModel?) {
        deviceState.modelOverride.value = model
        val mac = deviceState.savedDeviceMac.value
        if (mac != null) {
            settingsRepo.saveModelOverride(mac, model)
        }
    }

    fun setFinish(finish: BudsFinish) {
        val mac = deviceState.savedDeviceMac.value ?: return
        deviceState.savedFinish.value = finish
        settingsRepo.saveFinish(mac, finish)
    }

    fun setActiveImuSide(side: ImuSide, reason: String? = null) {
        deviceState.activeImuSide.value = side
        if (reason != null) {
            deviceState.activeImuReason.value = reason
        }
    }

    fun setFitTestScreenOpen(isOpen: Boolean) {
        deviceState.isFitTestScreenOpen.value = isOpen
        if (!isOpen) {
            deviceState.fitTestResultL.value = FitTestResult.UNKNOWN
            deviceState.fitTestResultR.value = FitTestResult.UNKNOWN
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BluetoothDevice> {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) return emptyList()
        return try {
            bluetoothAdapter.bondedDevices?.toList() ?: emptyList()
        } catch (_: SecurityException) {
            emptyList() // Bluetooth has not been allowed yet.
        }
    }

    @Synchronized
    @SuppressLint("MissingPermission")
    fun startAutoConnect() {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            Log.e(TAG, "Bluetooth is not enabled or available.")
            return
        }

        if (deviceState.isConnected.value || deviceState.isConnecting.value || connectionJob?.isActive == true) {
            Log.i(TAG, "Already connected or connecting, skipping auto-connect.")
            return
        }

        val savedMac = settingsRepo.getSavedMacAddress()
        if (savedMac != null) {
            try {
                val target = bluetoothAdapter.getRemoteDevice(savedMac)
                Log.i(TAG, "Auto-connecting to: ${target.address}")
                connect(target)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to get remote device: ${e.message}")
            }
        } else {
            Log.w(TAG, "No saved device found. Waiting for user selection.")
        }
    }

    @Synchronized
    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice) {
        settingsRepo.saveMacAddress(device.address)
        deviceState.savedDeviceMac.value = device.address
        deviceState.ambientSoundVolume.value = settingsRepo.getAmbientSoundVolume(device.address)
        deviceState.ancLevel.value = settingsRepo.getAncLevel(device.address)
        loadCustomEqBands()
        targetDevice = device

        var savedModel = settingsRepo.getDetectedModel(device.address)
        val name = device.name.orEmpty()
        if (savedModel == BudsModel.UNKNOWN) {
            savedModel = BudsModel.fromName(name)
            if (savedModel != BudsModel.UNKNOWN) {
                settingsRepo.saveDetectedModel(device.address, savedModel)
            }
        }
        
        deviceState.modelOverride.value = settingsRepo.getModelOverride(device.address)
        deviceState.savedFinish.value = settingsRepo.getFinish(device.address)
        deviceState.detectedFinish.value = null
        @SuppressLint("MissingPermission")
        val services = device.uuids?.map { it.uuid }.orEmpty()
        brand = if (savedModel.brand == BudsBrand.SOUNDCORE) BudsBrand.SOUNDCORE else BudsBrand.of(name, services)
        if (brand == BudsBrand.SOUNDCORE && savedModel.brand != brand) {
            savedModel = BudsModel.fromName(name).takeIf { it.brand == brand } ?: BudsModel.SOUNDCORE_OTHER
        }
        wire = BudsWire.of(pickModel(deviceState.modelOverride.value, savedModel), services)
        service = if (brand == BudsBrand.SOUNDCORE) BudsBrand.soundcoreService(services) else wire.serviceUuid
        // Only the first Buds offer that service, so a renamed pair is still recognised.
        if (savedModel == BudsModel.UNKNOWN && wire == BudsWire.ORIGINAL) savedModel = BudsModel.BUDS
        deviceState.connectedModel.value = savedModel

        val previous = connectionJob
        previous?.cancel()
        closeSocket()
        deviceState.isConnecting.value = true
        deviceState.isConnected.value = false
        deviceState.isDropping.value = false
        connectionJob = scope.launch {
            // An attempt that is still ending must not touch the new one.
            withTimeoutOrNull(3000) { previous?.join() }
            keepConnected(device)
        }
    }

    /** Connects and listens, and connects again when the link drops, for as long as [ReconnectPolicy] allows. */
    private suspend fun keepConnected(device: BluetoothDevice) {
        val policy = ReconnectPolicy()
        while (true) {
            val link = tryLink(device)
            val again = if (link == null) {
                policy.retryAfterFailure()
            } else {
                val since = SystemClock.elapsedRealtime()
                try {
                    listen(link)
                } catch (e: IOException) {
                    Log.e(TAG, "Connection read error: ${e.message}")
                } finally {
                    release(link)
                }
                currentCoroutineContext().ensureActive()
                val lasted = SystemClock.elapsedRealtime() - since
                val inCase = listOf(deviceState.placementL.value, deviceState.placementR.value)
                    .all { it == PlacementState.CASE || it == PlacementState.CLOSED_CASE }
                policy.retryAfterDrop(lasted, isAudioConnected(), inCase).also {
                    Log.w(TAG, "Link dropped after $lasted ms, trying again: $it")
                }
            }
            val context = currentCoroutineContext()
            synchronized(this) {
                context.ensureActive()
                deviceState.isDropping.value = policy.isDropping
                // Connecting goes first: the service stops as soon as neither is true.
                deviceState.isConnecting.value = again
                onLinkGone()
            }
            if (!again) return
            delay(retryDelayMs)
        }
    }

    /** Opens a link, or returns null when the earbuds do not answer. */
    private suspend fun tryLink(device: BluetoothDevice): BudsLink? {
        var link: BudsLink? = null
        try {
            link = openLink(device, service)
            socket = link
            // Whoever replaces this attempt cancels it first and then closes the socket, so one of the two always ends it.
            currentCoroutineContext().ensureActive()
            link.connect()
            currentCoroutineContext().ensureActive()
            return link
        } catch (e: IOException) {
            Log.e(TAG, "Connection error: ${e.message}")
            link?.let(::release)
            return null
        } catch (e: CancellationException) {
            link?.let(::release)
            throw e
        }
    }

    private fun hearIdCopy(): HearIdCopy? = savedDeviceMac.value?.let { mac ->
        object : HearIdCopy {
            override var profile: ByteArray?
                get() = settingsRepo.getHearIdCopy(mac)
                set(value) = settingsRepo.saveHearIdCopy(mac, value)
            override var isTesting: Boolean
                get() = settingsRepo.isHearingTestOpen(mac)
                set(value) = settingsRepo.setHearingTestOpen(mac, value)
        }
    }

    private suspend fun listen(link: BudsLink) {
        val context = currentCoroutineContext()
        val session = if (brand == BudsBrand.SOUNDCORE) SoundcoreSession(link, deviceState, scope, { ifCurrent(context) { onSoundcoreModel(it) } }, soundcoreWaitMs, hearIdCopy()) else null
        synchronized(this) {
            context.ensureActive()
            // Set before "connected", which makes the rules send their first mode and preset.
            soundcore.value = session
            lastConnectedTime = System.currentTimeMillis()
            deviceState.isConnected.value = true
            deviceState.isConnecting.value = false
        }
        Log.i(TAG, "Connected to $brand.")
        if (session != null) return session.run()

        packetQueue.trySend(packet(0x26.toByte(), byteArrayOf()))
        if (wire == BudsWire.MODERN) disableHardwareAutoPause()

        var greeted = false
        val buffer = ByteArray(4096)
        var index = 0
        while (currentCoroutineContext().isActive) {
            val bytes = link.input.read(buffer, index, buffer.size - index)
            if (bytes == -1) break
            index += bytes

            val processed = SppFrames.read(buffer, index, wire) { msgId, payload ->
                ifCurrent(context) { packetParser.parsePacket(msgId, payload, payload.size) }
                if (msgId == 0x61.toByte() && !greeted) {
                    greeted = true
                    sendSppPacket(SppPacketEncoder.MSG_ID_MANAGER_INFO, SppPacketEncoder.managerInfo(Build.VERSION.SDK_INT))
                }
            }

            if (processed > 0) {
                val remaining = index - processed
                System.arraycopy(buffer, processed, buffer, 0, remaining)
                index = remaining
            }
        }
    }

    /** Earbuds may still answer while the owner switches to another pair. That answer must not be saved for the new one. */
    private fun ifCurrent(connection: CoroutineContext, block: () -> Unit) = synchronized(this) { if (connection.isActive) block() }

    /** A hand-picked model is for Galaxy Buds. The serial number of a Soundcore pair already says for certain what it is. */
    private fun pickModel(picked: BudsModel?, detected: BudsModel): BudsModel =
        picked?.takeIf { it.brand == BudsBrand.SAMSUNG && detected.brand == BudsBrand.SAMSUNG } ?: detected

    private fun onSoundcoreModel(model: BudsModel) {
        val mac = deviceState.savedDeviceMac.value ?: return
        settingsRepo.saveDetectedModel(mac, model)
        deviceState.connectedModel.value = model
    }

    /** Clears what only holds for one connection. */
    private fun onLinkGone() {
        soundcore.value = null
        deviceState.isConnected.value = false
        deviceState.isSpatialActive.value = false
        deviceState.reset()
        keepAliveJob?.cancel()
        ncRetryJob?.cancel()
        lastSentEq = null
        lastSentNcMode = null
    }

    @SuppressLint("MissingPermission")
    private fun isAudioConnected(): Boolean = try {
        listOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET)
            .any { bluetoothAdapter?.getProfileConnectionState(it) == BluetoothProfile.STATE_CONNECTED }
    } catch (_: SecurityException) {
        false
    }

    private fun release(link: BudsLink) {
        try {
            link.close()
        } catch (e: IOException) {
            Log.e(TAG, "Error closing socket: ${e.message}")
        }
        if (socket === link) socket = null
    }

    @Synchronized
    fun disconnect(forget: Boolean = false) {
        if (forget) {
            val mac = deviceState.savedDeviceMac.value
            if (mac != null) {
                settingsRepo.forgetDevice(mac)
            } else {
                settingsRepo.clearMacAddress()
            }
            deviceState.savedDeviceMac.value = null
            deviceState.connectedModel.value = BudsModel.UNKNOWN
            deviceState.modelOverride.value = null
            deviceState.savedFinish.value = null
            loadCustomEqBands()
        }
        synchronized(spatialConsumers) { spatialConsumers.clear() }
        stopSpatialSensor()
        // Stays set after giving up, when the service ends itself through here, so the reason can still be shown.
        if (deviceState.isConnected.value || deviceState.isConnecting.value) deviceState.isDropping.value = false
        connectionJob?.cancel()
        closeSocket()
        deviceState.isConnecting.value = false
        onLinkGone()
    }

    private fun closeSocket() {
        socket?.let(::release)
    }

    /** [chosen]: the owner tapped this preset, rather than a rule or a new connection asking for it. */
    fun sendEqualizer(preset: EqPreset?, chosen: Boolean = false) {
        if (preset == EqPreset.DEFAULT || preset == EqPreset.IGNORE) return
        if (brand == BudsBrand.SOUNDCORE) {
            if (preset != null) soundcore.value?.setEqualizer(preset, chosen)
            return
        }
        if (preset != null && preset.payloadByte < 0) return // Only Soundcore pairs have it.

        val isCustom = preset?.isCustom == true
        if (isCustom && lastSentEq == preset) return
        if (!isCustom && preset == lastSentEq && preset != null) return

        lastSentEq = preset

        if (isCustom) {
            sendCustomEqualizerBands(preset!!)
        } else {
            val payloadByte = preset?.payloadByte ?: 0x00.toByte()
            val payload = OlderBuds.equalizerPayload(effectiveModel.value, preset)

            val packet = packet(SppPacketEncoder.MSG_ID_EQUALIZER, payload)
            packetQueue.trySend(packet)
            Log.i(TAG, "Queued EQ preset: ${preset?.name ?: "OFF"} (byte: 0x%02X)".format(payloadByte))
        }
    }

    fun setCustomEqBands(preset: EqPreset, bands: List<Int>) {
        if (!preset.isCustom) return
        val clamped = CustomEqualizer.clamp(bands)
        val slotIndex = when (preset) {
            EqPreset.CUSTOM_1 -> 1
            EqPreset.CUSTOM_2 -> 2
            EqPreset.CUSTOM_3 -> 3
            else -> return
        }
        val flow = when (slotIndex) {
            1 -> deviceState.customEqBands1
            2 -> deviceState.customEqBands2
            3 -> deviceState.customEqBands3
            else -> return
        }
        if (clamped == flow.value) return
        flow.value = clamped
        settingsRepo.saveCustomEqBands(deviceState.savedDeviceMac.value, clamped, slotIndex)
        if (lastSentEq == preset) {
            sendCustomEqualizerBands(preset)
        }
    }

    private fun loadCustomEqBands() {
        val mac = deviceState.savedDeviceMac.value
        deviceState.customEqBands1.value = settingsRepo.getCustomEqBands(mac, 1)
        deviceState.customEqBands2.value = settingsRepo.getCustomEqBands(mac, 2)
        deviceState.customEqBands3.value = settingsRepo.getCustomEqBands(mac, 3)
    }

    private fun sendCustomEqualizerBands(preset: EqPreset) {
        if (!effectiveModel.value.supportsCustomEqualizer) return
        if (!preset.isCustom) return
        val bands = when (preset) {
            EqPreset.CUSTOM_1 -> deviceState.customEqBands1.value
            EqPreset.CUSTOM_2 -> deviceState.customEqBands2.value
            EqPreset.CUSTOM_3 -> deviceState.customEqBands3.value
            else -> return
        }
        val payload = SppPacketEncoder.buildCustomEqualizerPayload(bands)
        val packet = packet(SppPacketEncoder.MSG_ID_CUSTOM_EQUALIZE_SEND, payload)
        packetQueue.trySend(packet)
        Log.i(TAG, "Queued custom EQ bands for slot ${preset.name}: $bands")
        
        // Follow up with EQ packet to commit the DSP table updates
        val eqPacket = packet(
            SppPacketEncoder.MSG_ID_EQUALIZER,
            byteArrayOf(effectiveModel.value.customEqualizerMode)
        )
        packetQueue.trySend(eqPacket)
        Log.i(TAG, "Queued DSP commit packet for custom EQ slot ${preset.name}")
    }

    private fun writeCustomEqFollowup() {
        if (lastSentEq?.isCustom != true) return
        if (!effectiveModel.value.supportsCustomEqualizer) return
        Log.i(TAG, "Re-pushing custom EQ after noise-control update")
        sendCustomEqualizerBands(lastSentEq!!)
    }

    /** Only the Soundcore pairs that report it have this switch. */
    fun setLdac(on: Boolean) = soundcore.value?.setLdac(on) ?: Unit

    /** Only for pairs whose [SoundcoreStatus.hearIdState] allows it. */
    fun setHearId(on: Boolean) = soundcore.value?.setHearId(on) ?: Unit

    /** Evens out the sound for a hearing test. What the owner had comes back with [finishHearingTest], or at the next connection. */
    fun startHearingTest() = soundcore.value?.startHearingTest() ?: Unit

    /** During a hearing test: how [curves] sound, or what the owner had before when null. */
    fun tryHearing(curves: EarCurves?) = soundcore.value?.tryHearing(curves) ?: Unit

    /** Keeps what [tryHearing] set last, or brings back what the owner had. */
    fun finishHearingTest(keep: Boolean) = soundcore.value?.finishHearingTest(keep) ?: Unit

    /** The owner's own curves, or null for the ones the HearID test saved. */
    fun setHearIdCurves(curves: EarCurves?) = soundcore.value?.setHearIdCurves(curves) ?: Unit

    fun sendNoiseControl(mode: NoiseControlMode?) {
        if (mode == null || mode == NoiseControlMode.IGNORE) return
        if (brand == BudsBrand.SOUNDCORE) {
            soundcore.value?.setNoise(mode)
            return
        }
        val model = effectiveModel.value
        if (!model.hasNoiseControl) return
        // An older pair would misread a mode it does not have, so a rule or gesture asking for one is ignored.
        val command = if (model.isOlder) OlderBuds.noiseCommand(model, mode) ?: return else null

        deviceState.activeNoiseControl.value = mode

        if (mode == lastSentNcMode) return
        lastSentNcMode = mode
        lastConfirmedNcMode = null
        lastNcSendTimestamp = System.currentTimeMillis()

        val (msgId, payload) = command ?: (SppPacketEncoder.MSG_ID_NOISE_CONTROLS to byteArrayOf(mode.payloadByte))
        val packet = packet(msgId, payload)
        // Pairs with a plain on/off switch may not confirm, and repeating the command would repeat their chime.
        val attempts = if (msgId == SppPacketEncoder.MSG_ID_NOISE_CONTROLS) 5 else 1
        
        ncRetryJob?.cancel()
        ncRetryJob = CoroutineScope(Dispatchers.IO).launch {
            for (attempt in 1..attempts) {
                if (attempt > 1 && lastConfirmedNcMode == mode) {
                    Log.i(TAG, "Noise Control ${mode.name} confirmed, stopping retries.")
                    break
                }
                
                try {
                    _packetQueue.trySend(QueuedPacket(packet, isNc = true, ncMode = mode))
                    Log.i(TAG, "Sent Noise Control to queue: ${mode.name} (attempt $attempt/$attempts)")
                    if (attempt == 1) {
                         writeCustomEqFollowup()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Send failed: ${e.message}")
                }
                
                delay(3000) // Wait for ANC chime to finish before retrying
                if (mode != lastSentNcMode) break
            }
        }
    }

    fun confirmNcMode(mode: NoiseControlMode) {
        lastConfirmedNcMode = mode
        if (deviceState.activeNoiseControl.value != mode) {
            if (System.currentTimeMillis() - lastNcSendTimestamp > 1500L) {
                deviceState.activeNoiseControl.value = mode
                lastSentNcMode = mode
            }
        }
    }

    fun setLastMatchedRule(rule: EqRule?) {
        deviceState.lastMatchedRule.value = rule
    }

    fun setConversationDetection(enabled: Boolean) {
        if (!deviceState.isConnected.value) return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val byteValue = if (enabled) 1.toByte() else 0.toByte()
                val encoded = packet(0x7A.toByte(), byteArrayOf(byteValue))
                packetQueue.trySend(encoded)
                deviceState.conversationDetectionEnabled.value = enabled
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun setOneEarbudNoiseControl(enabled: Boolean) {
        if (!deviceState.isConnected.value) return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val byteValue = if (enabled) 1.toByte() else 0.toByte()
                val encoded = packet(SppPacketEncoder.MSG_ID_SET_ANC_WITH_ONE_EARBUD, byteArrayOf(byteValue))
                packetQueue.trySend(encoded)
                deviceState.oneEarbudNoiseControlEnabled.value = enabled
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun setUseAmbientSoundDuringCalls(enabled: Boolean) {
        if (!deviceState.isConnected.value) return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val byteValue = if (enabled) 1.toByte() else 0.toByte()
                val encoded = packet(SppPacketEncoder.MSG_ID_SET_SIDETONE, byteArrayOf(byteValue))
                packetQueue.trySend(encoded)
                deviceState.useAmbientSoundDuringCalls.value = enabled
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun setInEarDetectionForCalls(enabled: Boolean) {
        deviceState.inEarDetectionForCalls.value = enabled
        val packet = packet(
            SppPacketEncoder.MSG_ID_SET_CALL_PATH_CONTROL,
            byteArrayOf(if (enabled) 0x00 else 0x01)
        )
        packetQueue.trySend(packet)
    }

    fun setDoubleTapEdgeEnabled(enabled: Boolean) {
        if (!deviceState.isConnected.value) return
        deviceState.doubleTapEdgeEnabled.value = enabled
        val packet = packet(
            149.toByte(),
            byteArrayOf(if (enabled) 1 else 0)
        )
        packetQueue.trySend(packet)
    }

    fun setAmbientSoundVolume(value: Int) {
        val max = effectiveModel.value.maxAmbientVolume
        val clamped = value.coerceIn(0, max)
        deviceState.ambientSoundVolume.value = clamped
        val mac = deviceState.savedDeviceMac.value
        settingsRepo.saveAmbientSoundVolume(mac, clamped)
        if (deviceState.isConnected.value) {
            val packet = packet(
                SppPacketEncoder.MSG_ID_AMBIENT_VOLUME,
                byteArrayOf(clamped.toByte())
            )
            packetQueue.trySend(packet)
        }
    }

    fun setAncLevel(value: Int) {
        val max = effectiveModel.value.maxAncLevel
        val clamped = value.coerceIn(0, max)
        deviceState.ancLevel.value = clamped
        val mac = deviceState.savedDeviceMac.value
        settingsRepo.saveAncLevel(mac, clamped)
        if (deviceState.isConnected.value) {
            val packet = packet(
                SppPacketEncoder.MSG_ID_NOISE_REDUCTION_LEVEL,
                byteArrayOf(clamped.toByte())
            )
            packetQueue.trySend(packet)
        }
    }

    fun setStereoBalance(value: Int) {
        val clamped = value.coerceIn(0, 32)
        deviceState.stereoBalance.value = clamped
        val packet = packet(
            SppPacketEncoder.MSG_ID_HEARING_ENHANCEMENTS,
            byteArrayOf(clamped.toByte())
        )
        packetQueue.trySend(packet)
    }

    fun applyEqPreset(preset: EqPreset) {
        deviceState.manualPreset.value = preset
    }

    fun setManualPreset(preset: EqPreset?) {
        deviceState.manualPreset.value = preset
    }

    fun setManualNoiseControl(mode: NoiseControlMode?) {
        deviceState.manualNoiseControl.value = mode
    }

    private val spatialConsumers = mutableSetOf<String>()
    private var stopSpatialJob: Job? = null
    private var kickstartJob: Job? = null

    /** Only pairs with head gestures use the motion sensor. The others are left alone, since they may not know these commands. */
    private fun sendSensorCommand(msgId: Byte, payload: ByteArray) {
        val model = effectiveModel.value
        if (model == BudsModel.UNKNOWN || model.supportsHeadGestures) sendSppPacket(msgId, payload)
    }

    fun startSpatialSensor(consumer: String = "default") {
        synchronized(spatialConsumers) {
            spatialConsumers.add(consumer)
            stopSpatialJob?.cancel()
        }
        
        scope.launch {
            var attempts = 0
            while (effectiveModel.value == BudsModel.UNKNOWN && attempts < 15) {
                delay(200)
                attempts++
            }
            
            val timeSinceConnect = System.currentTimeMillis() - lastConnectedTime
            if (timeSinceConnect < 1500) {
                delay(1500 - timeSinceConnect)
            }
            
            val wasActive = deviceState.isSpatialActive.value
            deviceState.isSpatialActive.value = true
            Log.i(TAG, "Starting spatial sensor for consumer: $consumer (wasActive=$wasActive)")
            
            sendSensorCommand(SppPacketEncoder.MSG_ID_SET_SPATIAL_AUDIO, byteArrayOf(1))
            sendSensorCommand(SppPacketEncoder.MSG_ID_SPATIAL_AUDIO_CONTROL, byteArrayOf(0))
            
            if (!wasActive || keepAliveJob?.isActive != true) {
                keepAliveJob?.cancel()
                keepAliveJob = scope.launch {
                    while (true) {
                        delay(2000)
                        if (deviceState.isSpatialActive.value) {
                            sendSensorCommand(SppPacketEncoder.MSG_ID_SPATIAL_AUDIO_CONTROL, byteArrayOf(4))
                        }
                    }
                }
            }
        }
    }

    fun kickstartSpatialSensor() {
        Log.i(TAG, "Kickstarting spatial sensor (Hard reset)")
        deviceState.isSpatialActive.value = false
        keepAliveJob?.cancel()
        kickstartJob?.cancel()
        sendSensorCommand(SppPacketEncoder.MSG_ID_SET_SPATIAL_AUDIO, byteArrayOf(0))
        sendSensorCommand(SppPacketEncoder.MSG_ID_SPATIAL_AUDIO_CONTROL, byteArrayOf(1))
        
        kickstartJob = scope.launch {
            delay(1500) 
            
            if (spatialConsumers.isNotEmpty()) {
                deviceState.isSpatialActive.value = true
                sendSensorCommand(SppPacketEncoder.MSG_ID_SET_SPATIAL_AUDIO, byteArrayOf(1))
                sendSensorCommand(SppPacketEncoder.MSG_ID_SPATIAL_AUDIO_CONTROL, byteArrayOf(0))
                
                keepAliveJob?.cancel()
                keepAliveJob = scope.launch {
                    while (true) {
                        delay(2000)
                        if (deviceState.isSpatialActive.value) {
                            sendSensorCommand(SppPacketEncoder.MSG_ID_SPATIAL_AUDIO_CONTROL, byteArrayOf(4))
                        }
                    }
                }
            }
        }
    }

    fun stopSpatialSensor(consumer: String = "default") {
        synchronized(spatialConsumers) {
            spatialConsumers.remove(consumer)
            if (spatialConsumers.isNotEmpty()) {
                Log.i(TAG, "Spatial sensor still needed by: $spatialConsumers, not stopping.")
                return
            }
        }

        stopSpatialJob?.cancel()
        stopSpatialJob = scope.launch {
            delay(1000)
            synchronized(spatialConsumers) {
                if (spatialConsumers.isNotEmpty()) return@launch
            }
            Log.i(TAG, "Stopping spatial sensor (no more consumers)")
            sendSensorCommand(SppPacketEncoder.MSG_ID_SPATIAL_AUDIO_CONTROL, byteArrayOf(1))
            sendSensorCommand(SppPacketEncoder.MSG_ID_SET_SPATIAL_AUDIO, byteArrayOf(0))
            deviceState.isSpatialActive.value = false
            keepAliveJob?.cancel()
        }
    }

    fun toggleNoiseControl() {
        val shown = if (brand == BudsBrand.SOUNDCORE) deviceState.activeNoiseControl.value else lastSentNcMode
        val current = shown ?: deviceState.manualNoiseControl.value
        val next = effectiveModel.value.ambientToggle(current) ?: when (current) {
            NoiseControlMode.NOISE_CANCELLATION -> if (effectiveModel.value.supportsTransparencyNC) NoiseControlMode.TRANSPARENT else NoiseControlMode.OFF
            NoiseControlMode.TRANSPARENT -> NoiseControlMode.NOISE_CANCELLATION
            else -> NoiseControlMode.NOISE_CANCELLATION
        }
        sendNoiseControl(next)
    }
}
