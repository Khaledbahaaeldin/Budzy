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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** A copy of the hearing profile on the phone, in case the earbuds ever lose theirs. */
interface HearIdCopy {
    var profile: ByteArray?

    /** A hearing test has changed the earbuds, and [profile] has to go back to them. */
    var isTesting: Boolean
}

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
    private val copy: HearIdCopy? = null,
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
    /** The whole profile as it should be, until the earbuds have taken it. */
    private var wantedHearId: ByteArray? = null
    /** What to go back to when they do not. */
    private var knownHearId: ByteArray? = null
    /** What they have taken, until their next state shows whether they kept it. */
    private var sentHearId: ByteArray? = null
    /** True from the start of a hearing test until the owner has kept its result or left it. */
    private var isTesting = false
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
        synchronized(this) {
            if (chosen) {
                wantedHearId = null
                sentHearId = null
                _status.value = _status.value?.copy(isHearIdWaiting = false)
            }
            wantedPreset = WantedPreset(preset, chosen || wantedPreset?.chosen == true)
        }
        wake.trySend(Unit)
    }

    /** Shown as done at once; afterwards the earbuds are asked, and what they say counts. */
    fun setHearId(on: Boolean) {
        synchronized(this) {
            val now = _status.value ?: return
            if (SoundcoreCommands.hearId(now, on) == null) return
            wantHearId(now, now.withHearId(on).hearId ?: return)
        }
        wake.trySend(Unit)
    }

    /** Puts the owner's own [curves] in use, or the ones from the HearID test when null. Works like [setHearId]. */
    fun setHearIdCurves(curves: EarCurves?) {
        synchronized(this) {
            val now = _status.value ?: return
            if (!now.isHearIdOn) return
            val profile = now.hearIdWith(curves) ?: return
            if (!profile.contentEquals(now.hearId)) wantHearId(now, profile)
        }
        wake.trySend(Unit)
    }

    /** Turns HearID on with even curves, so that nothing colors the tones. What the owner had is on the phone before anything is sent. */
    fun startHearingTest() {
        synchronized(this) {
            val now = _status.value ?: return
            val copy = copy ?: return
            if (now.hearIdState != HearIdState.READY) return
            // A test that was cut off has left its own curves in the earbuds, and the copy is what the owner had.
            if (!copy.isTesting) copy.profile = now.hearId
            copy.isTesting = true
            isTesting = true
            tryHearing(EarCurves.EVEN)
        }
    }

    /** During a hearing test: uses [curves], or what the owner had before when null. */
    fun tryHearing(curves: EarCurves?) {
        synchronized(this) {
            if (!isTesting) return
            val now = _status.value ?: return
            wantHearId(now, (if (curves == null) copy?.profile else now.hearIdWith(curves)?.also { it[0] = 1 }) ?: return)
        }
        wake.trySend(Unit)
    }

    /** Keeps what is in use now, or brings back what the owner had. */
    fun finishHearingTest(keep: Boolean) {
        synchronized(this) {
            if (!isTesting) return
            if (!keep) tryHearing(null)
            isTesting = false
            val now = _status.value ?: return
            if (keep) {
                copy?.profile = now.hearId
                if (!now.isHearIdWaiting) copy?.isTesting = false
            }
        }
    }

    /** The profile to bring back after a test that was cut off, or null when the earbuds have it, or a newer one from the Soundcore app. */
    private fun leftBehind(status: SoundcoreStatus): ByteArray? {
        val before = copy?.takeIf { it.isTesting }?.profile ?: return null
        val now = status.hearId?.takeIf { it.size == before.size } ?: return null
        val isSameTest = TEST_BYTES.all { before[it] == now[it] }
        return before.takeIf { isSameTest && !isKept(it, status) }
    }

    private fun wantHearId(now: SoundcoreStatus, profile: ByteArray) {
        if (!isTesting && now.hearIdState != HearIdState.NONE) copy?.profile = profile
        if (wantedHearId == null) knownHearId = now.hearId
        wantedPreset = null
        wantedHearId = profile
        sentHearId = null
        _status.value = now.copy(hearId = profile, isHearIdRefused = false, isHearIdWaiting = true)
    }

    private fun isKept(sent: ByteArray, status: SoundcoreStatus): Boolean {
        val asked = status.copy(hearId = sent)
        return asked.isHearIdOn == status.isHearIdOn && asked.hearIdProfile == status.hearIdProfile
    }

    private fun SoundcoreStatus.withHearId(on: Boolean) = copy(hearId = hearId?.copyOf()?.also { it[0] = if (on) 1 else 0 })

    /** What the earbuds said, with the profile from the phone where theirs is gone. */
    private fun SoundcoreStatus.withCopy(): SoundcoreStatus {
        val kept = this@SoundcoreSession.copy?.profile
        return if (hearIdState != HearIdState.NONE || kept?.size != hearId?.size) this else copy(hearId = kept).withHearId(isHearIdOn)
    }

    private suspend fun talk() {
        try {
            var alive = ask(SoundcoreCommand(SoundcoreCommands.STATE))
            while (alive) {
                val preset = synchronized(this) { wantedPreset.also { wantedPreset = null } }
                val noise = synchronized(this) { wantedNoise }
                val ldac = synchronized(this) { wantedLdac }
                val hearId = synchronized(this) { wantedHearId }
                val state = synchronized(this) { wantsState.also { wantsState = false } }
                if (preset != null) sendPreset(preset)
                if (noise != null) sendNoise(noise)
                if (ldac != null) sendLdac(ldac)
                if (hearId != null) sendHearId(hearId)
                if (state) alive = ask(SoundcoreCommand(SoundcoreCommands.STATE))
                if (preset == null && noise == null && ldac == null && hearId == null && !state) {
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

    private suspend fun sendHearId(profile: ByteArray) {
        val command = _status.value?.copy(hearId = profile)?.let { SoundcoreCommands.hearId(it, it.isHearIdOn) }
        val done = command != null && ask(command)
        if (done) delay(firstWaitMs) // Time to settle before the earbuds are asked what came of it.
        synchronized(this) {
            if (done) {
                sentPreset = null
                knownHearId = profile
            }
            if (wantedHearId !== profile) return
            wantedHearId = null
            if (done) sentHearId = profile else _status.value = _status.value?.copy(hearId = knownHearId, isHearIdRefused = true, isHearIdWaiting = false)
            wantsState = true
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
            val status = _status.value ?: return
            val equalizer = if (status.equalizer == null) null else SoundcoreCommands.equalizerOf(command.body)
            _status.value = status.copy(equalizer = equalizer).let { if (wantedHearId == null) it.withHearId(false) else it }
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
                    val whole = read.withCopy()
                    val refused = sentHearId?.let { !isKept(it, whole) } ?: (now?.isHearIdRefused == true)
                    val isConfirmed = sentHearId != null && !refused
                    sentHearId = null
                    if (now == null) {
                        wantedHearId = leftBehind(whole)
                        if (wantedHearId == null) copy?.isTesting = false
                    } else if (isConfirmed && wantedHearId == null && !isTesting) {
                        copy?.isTesting = false
                    }
                    if (wantedHearId != null) knownHearId = whole.hearId
                    _status.value = whole.copy(
                        ldac = wantedLdac ?: whole.ldac, hearId = wantedHearId ?: whole.hearId, isHearIdRefused = refused, isHearIdWaiting = wantedHearId != null,
                    )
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

        /** What the Soundcore test saved and when, inside the profile. */
        val TEST_BYTES = 1 until SoundcoreStatus.HEAR_ID_TYPE
    }
}
