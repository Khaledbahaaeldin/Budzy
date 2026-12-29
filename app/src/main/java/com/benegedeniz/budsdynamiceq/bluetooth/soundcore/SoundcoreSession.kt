package com.benegedeniz.budsdynamiceq.bluetooth.soundcore

import android.util.Log
import com.benegedeniz.budsdynamiceq.bluetooth.BudsLink
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.repository.DeviceStateRepository
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One live connection to a Soundcore pair. Commands go out one at a time and each waits for its answer; what is asked
 * before the pair has told what it is waits too, since every command is built on the owner's own settings.
 */
class SoundcoreSession(
    private val link: BudsLink,
    private val deviceState: DeviceStateRepository,
    private val scope: CoroutineScope,
    private val onModel: (BudsModel) -> Unit,
    private val firstWaitMs: Long = 500,
) {
    private class WantedPreset(val preset: EqPreset, val chosen: Boolean)

    private val _status = MutableStateFlow<SoundcoreStatus?>(null)
    val status: StateFlow<SoundcoreStatus?> = _status.asStateFlow()

    /** The last answer to the state request as it came in, for a report about a model this app does not know. */
    @Volatile var lastState: ByteArray? = null
        private set

    // Everything below is guarded by this session's lock.
    private var wantedNoise: NoiseControlMode? = null
    private var wantedPreset: WantedPreset? = null
    private var sentPreset: EqPreset? = null
    private var wantedLdac: Boolean? = null
    private var wantsState = false
    private var awaited: Pair<Int, CompletableDeferred<Unit>>? = null

    private val wake = Channel<Unit>(Channel.CONFLATED)

    /** Listens until the link ends, and throws an [IOException] when it breaks. */
    suspend fun run() {
        val talking = scope.launch { talk() }
        try {
            val buffer = ByteArray(4096)
            var filled = 0
            while (currentCoroutineContext().isActive) {
                val count = link.input.read(buffer, filled, buffer.size - filled)
                if (count == -1) break
                filled += count
                val used = SoundcoreFrames.read(buffer, filled, ::hear)
                buffer.copyInto(buffer, 0, used, filled)
                filled -= used
            }
        } finally {
            talking.cancel()
        }
    }

    fun requestState() {
        synchronized(this) { wantsState = true }
        wake.trySend(Unit)
    }

    fun setNoise(mode: NoiseControlMode) {
        synchronized(this) {
            val now = _status.value
            if (now != null) {
                if (now.noise == null || SoundcoreCommands.noise(now.model, now.noise, mode) == null) return
                deviceState.activeNoiseControl.value = mode
            }
            wantedNoise = mode
        }
        wake.trySend(Unit)
    }

    /** Shown as done at once, and taken back when the earbuds do not answer. */
    fun setLdac(on: Boolean) {
        synchronized(this) {
            val now = _status.value
            if (now?.ldac == null || now.ldac == on) return
            _status.value = now.copy(ldac = on)
            wantedLdac = on
        }
        wake.trySend(Unit)
    }

    /** [chosen] is true when the owner tapped the preset. Only then may it switch off HearID. */
    fun setEqualizer(preset: EqPreset, chosen: Boolean) {
        // A tap is followed by the rules passing on the same choice, which must not undo the permission it gave.
        synchronized(this) { wantedPreset = WantedPreset(preset, chosen || wantedPreset?.chosen == true) }
        wake.trySend(Unit)
    }

    private suspend fun talk() {
        try {
            var alive = ask(SoundcoreCommand(SoundcoreCommands.STATE))
            while (alive) {
                val preset = synchronized(this) { wantedPreset.also { wantedPreset = null } }
                val noise = synchronized(this) { wantedNoise }
                val ldac = synchronized(this) { wantedLdac }
                val state = synchronized(this) { wantsState.also { wantsState = false } }
                if (preset != null) sendPreset(preset)
                if (noise != null) sendNoise(noise)
                if (ldac != null) sendLdac(ldac)
                if (state) alive = ask(SoundcoreCommand(SoundcoreCommands.STATE))
                if (preset == null && noise == null && ldac == null && !state) {
                    withTimeoutOrNull(REFRESH_MS) { wake.receive() } ?: requestState()
                }
            }
            Log.w(TAG, "No answer, closing the link")
        } catch (e: IOException) {
            Log.e(TAG, "Write failed: ${e.message}")
        }
        // Ends run() as well, so the connection is given up or made again like any other that breaks.
        try {
            link.close()
        } catch (e: IOException) {
            Log.e(TAG, "Error closing link: ${e.message}")
        }
    }

    private suspend fun sendNoise(mode: NoiseControlMode) {
        val now = _status.value
        val command = now?.noise?.takeIf { SoundcoreStatus.noiseMode(it) != mode }?.let { SoundcoreCommands.noise(now.model, it, mode) }
        val done = command != null && ask(command)
        synchronized(this) {
            if (done) _status.value = _status.value?.copy(noise = command.body)
            if (wantedNoise == mode) wantedNoise = null
            showNoise()
        }
    }

    private suspend fun sendLdac(on: Boolean) {
        val done = ask(SoundcoreCommands.ldac(on))
        synchronized(this) {
            if (wantedLdac != on) return
            wantedLdac = null
            if (!done) _status.value = _status.value?.copy(ldac = !on)
        }
    }

    private suspend fun sendPreset(wanted: WantedPreset) {
        val now = _status.value ?: return
        if (now.isHearIdOn && !wanted.chosen) return
        if (!now.isHearIdOn && wanted.preset == synchronized(this) { sentPreset }) return
        val command = SoundcoreCommands.equalizer(now, wanted.preset) ?: return
        if (!ask(command)) return
        synchronized(this) {
            sentPreset = wanted.preset
            _status.value = _status.value?.let { status -> status.copy(hearId = status.hearId?.copyOf()?.also { it[0] = 0 }) }
        }
    }

    /** Sends [command], again after a while without an answer, and returns whether one came. */
    private suspend fun ask(command: SoundcoreCommand): Boolean {
        val answer = CompletableDeferred<Unit>()
        synchronized(this) { awaited = command.id to answer }
        val message = SoundcoreFrames.build(command.id, command.body)
        for (attempt in 1..ATTEMPTS) {
            link.output.write(message)
            if (withTimeoutOrNull(firstWaitMs * attempt) { answer.await() } != null) return true
        }
        return false
    }

    private fun hear(command: Int, body: ByteArray) {
        var newModel: BudsModel? = null
        synchronized(this) {
            val now = _status.value
            when (command) {
                SoundcoreCommands.STATE -> {
                    val read = SoundcoreStatus.read(body) ?: return
                    lastState = body
                    if (read.model != now?.model) newModel = read.model
                    _status.value = wantedLdac?.let { read.copy(ldac = it) } ?: read
                    show(read)
                }
                SoundcoreCommands.BATTERY -> if (now != null && now.model != BudsModel.SOUNDCORE_OTHER && body.size >= 2) {
                    change(now.copy(left = percent(now, body[0]), right = percent(now, body[1])))
                }
                SoundcoreCommands.CHARGING -> if (now != null && now.model != BudsModel.SOUNDCORE_OTHER && body.size >= 2) {
                    change(now.copy(chargingLeft = body[0].toInt() == 1, chargingRight = body[1].toInt() == 1))
                }
                SoundcoreCommands.LDAC_CHANGED -> if (now?.ldac != null && wantedLdac == null && body.isNotEmpty()) {
                    _status.value = now.copy(ldac = body[0].toInt() == 1)
                }
                SoundcoreCommands.NOISE_CHANGED -> if (now?.noise != null) {
                    change(now.copy(noise = now.noise.copyOf().also { body.copyInto(it, 0, 0, minOf(body.size, it.size)) }))
                }
            }
            awaited?.takeIf { it.first == command }?.second?.complete(Unit)
        }
        newModel?.let(onModel)
    }

    private fun percent(now: SoundcoreStatus, raw: Byte) = SoundcoreStatus.percent(now.model, raw.toInt() and 0xFF)

    private fun change(status: SoundcoreStatus) {
        _status.value = status
        show(status)
    }

    private fun show(status: SoundcoreStatus) {
        deviceState.batteryL.value = shown(status.left)
        deviceState.batteryR.value = shown(status.right)
        deviceState.batteryCase.value = status.case ?: -1
        deviceState.chargingL.value = status.chargingLeft
        deviceState.chargingR.value = status.chargingRight
        showNoise()
    }

    /** Zero stands for "unknown" in this app, but the lowest step of an earbud that is there means nearly empty. */
    private fun shown(battery: Int?) = battery?.coerceAtLeast(1) ?: -1

    /** Shows what the earbuds report, unless something else has just been asked for. */
    private fun showNoise() {
        if (wantedNoise == null) deviceState.activeNoiseControl.value = _status.value?.noise?.let(SoundcoreStatus::noiseMode)
    }

    private companion object {
        const val TAG = "SoundcoreSession"
        const val ATTEMPTS = 3
        const val REFRESH_MS = 60_000L
    }
}
