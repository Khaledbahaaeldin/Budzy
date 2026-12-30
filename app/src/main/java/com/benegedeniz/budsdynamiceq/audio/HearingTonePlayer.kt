package com.benegedeniz.budsdynamiceq.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.roundToInt

/** What the hearing test needs from the phone's sound. Seconds count from the start of a tone and are negative before it. */
interface HearingTones {
    val seconds: Float

    /** False once a call, another app, the volume keys or another output got in the way. */
    val isUndisturbed: Boolean
    fun open(): Boolean
    fun play(ear: Int, hz: Int, waitSeconds: Float)
    fun quiet()
    fun close()
}

/**
 * Plays the tones of [HearingTest]. One stream stays open through the whole test: earbuds hiss a little when a stream
 * starts, and that would give each tone away.
 */
class HearingTonePlayer(context: Context) : HearingTones {
    private class Tone(val ear: Int, val hz: Int, val start: Long)

    private val audio = context.getSystemService(AudioManager::class.java)
    private val sound = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    @Volatile private var hasFocus = false
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
        .setAudioAttributes(sound)
        .setOnAudioFocusChangeListener { if (it < 0) hasFocus = false }
        .build()
    private var volumeBefore: Int? = null
    private var testVolume = 0
    @Volatile private var track: AudioTrack? = null
    @Volatile private var written = 0L
    @Volatile private var tone: Tone? = null

    override val seconds: Float
        get() {
            val played = (track ?: return -1f).playbackHeadPosition.toLong() and 0xFFFFFFFFL
            return (played - (tone ?: return -1f).start) / RATE.toFloat()
        }

    override val isUndisturbed: Boolean
        get() = track != null && hasFocus && audio.getStreamVolume(AudioManager.STREAM_MUSIC) == testVolume &&
            track?.routedDevice?.type !in PHONE_SPEAKERS

    override fun open(): Boolean {
        close()
        hasFocus = audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (!hasFocus) return false
        val format = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
        val size = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT)
        val opened = try {
            AudioTrack.Builder().setAudioAttributes(sound).setAudioFormat(format).setBufferSizeInBytes(size * 2).build().also { it.play() }
        } catch (e: RuntimeException) {
            close()
            return false
        }
        volumeBefore = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) * VOLUME).roundToInt(), 0)
        testVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        written = 0
        track = opened
        thread(name = "HearingTones") { write(opened) }
        return true
    }

    override fun play(ear: Int, hz: Int, waitSeconds: Float) {
        tone = Tone(ear, hz, written + (waitSeconds * RATE).toLong())
    }

    override fun quiet() {
        tone = null
    }

    override fun close() {
        tone = null
        track = null // The writer sees this and lets go of its stream.
        volumeBefore?.let { audio.setStreamVolume(AudioManager.STREAM_MUSIC, it, 0) }
        volumeBefore = null
        if (hasFocus) audio.abandonAudioFocusRequest(focus)
        hasFocus = false
    }

    private fun write(stream: AudioTrack) {
        val buffer = FloatArray(FRAMES * 2)
        var fading: Tone? = null
        var gain = 0f
        try {
            while (track === stream) {
                val wanted = tone
                val first = written
                for (i in 0 until FRAMES) {
                    // A tone that is stopped halfway fades first, or it would click.
                    if (fading !== wanted) {
                        gain -= FADE
                        if (fading == null || gain <= 0f) {
                            fading = wanted
                            gain = 1f
                        }
                    }
                    val value = fading?.let { HearingTest.sample((first + i - it.start) / RATE.toDouble(), it.hz) * gain } ?: 0f
                    buffer[2 * i] = if (fading?.ear == 0) value else 0f
                    buffer[2 * i + 1] = if (fading?.ear == 1) value else 0f
                }
                if (stream.write(buffer, 0, buffer.size, AudioTrack.WRITE_BLOCKING) < 0) break
                written = first + FRAMES
            }
        } finally {
            if (track === stream) track = null
            stream.release()
        }
    }

    private companion object {
        const val RATE = 48_000
        const val FRAMES = 480
        const val FADE = 1f / 960
        const val VOLUME = .6f
        val PHONE_SPEAKERS = listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_EARPIECE)
    }
}
