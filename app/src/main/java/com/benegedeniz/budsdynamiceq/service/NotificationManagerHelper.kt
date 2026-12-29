package com.benegedeniz.budsdynamiceq.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.benegedeniz.budsdynamiceq.MainActivity
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.ui.home.availableModes
import com.benegedeniz.budsdynamiceq.ui.home.canUse
import com.benegedeniz.budsdynamiceq.ui.home.currentMode
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import com.benegedeniz.budsdynamiceq.ui.widget.batteryText
import com.benegedeniz.budsdynamiceq.ui.widget.wavePicture
import com.benegedeniz.budsdynamiceq.util.LanguageUtils

const val ACTION_AUTO_CONNECT = "io.github.khaledbahaaeldin.budzy.AUTO_CONNECT"
const val ACTION_SET_MODE = "io.github.khaledbahaaeldin.budzy.SET_MODE"
const val EXTRA_MODE = "mode"

private const val CHANNEL = "buds_service_channel"
const val STATUS_NOTE = 1
private const val EVENT_NOTE = 2
private const val EVENT_MS = 6000L

/** Builds the lasting notification with battery and noise control, and the short ones about gestures. */
class NotificationManagerHelper(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createNotificationChannel() {
        val words = LanguageUtils.setLocale(context)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, words.getString(R.string.out_channel), NotificationManager.IMPORTANCE_LOW))
    }

    private fun note(title: String, text: String) = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_earbuds).setColor(context.getColor(R.color.note_primary)).setContentTitle(title).setContentText(text)
        .setContentIntent(PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        .setOnlyAlertOnce(true).setShowWhen(false)

    fun connecting(): Notification = LanguageUtils.setLocale(context).let { note(it.getString(R.string.out_connecting), it.getString(R.string.out_connecting_text)) }.setOngoing(true).build()

    fun status(buds: BudsUiState, rule: String?, picture: Bitmap?): Notification {
        val words = LanguageUtils.setLocale(context)
        if (!buds.isConnected) return note(words.getString(R.string.out_disconnected), words.getString(R.string.waiting_for_buds)).setOngoing(true).build()
        val name = words.getString(buds.effectiveModel.displayNameRes)
        val battery = batteryText(words, buds)
        return note(name, rule ?: battery).setLargeIcon(picture).setOngoing(true)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle()).setCustomBigContentView(expanded(words, buds, name, rule, picture)).build()
    }

    fun expanded(words: Context, buds: BudsUiState, name: String, rule: String?, picture: Bitmap?) = RemoteViews(context.packageName, R.layout.notification_expanded).apply {
        setImageViewBitmap(R.id.note_picture, picture)
        setTextViewText(R.id.note_title, name)
        setTextViewText(R.id.note_text, rule ?: words.getString(if (buds.effectiveModel.hasNoiseControl) buds.currentMode.displayNameRes else R.string.home_open_ear))
        removeAllViews(R.id.note_batteries)
        val density = context.resources.displayMetrics.density
        listOf(R.string.home_left to buds.batteryL, R.string.home_right to buds.batteryR, R.string.buds_case to buds.batteryCase).forEach { (label, value) ->
            val level = value.coerceAtLeast(0) / 100f
            val width = (100 * density).toInt()
            val height = (10 * density).toInt()
            addView(
                R.id.note_batteries,
                RemoteViews(context.packageName, R.layout.note_battery).apply {
                    setTextViewText(R.id.note_percent, if (value > 0) "$value%" else "--")
                    setTextViewText(R.id.note_name, words.getString(label))
                    setImageViewBitmap(R.id.note_track, wavePicture(level, true, width, height))
                    setImageViewBitmap(R.id.note_level, wavePicture(level, false, width, height))
                },
            )
        }
        removeAllViews(R.id.note_modes)
        if (buds.effectiveModel.hasNoiseControl) availableModes(buds.effectiveModel).forEach { mode ->
            addView(
                R.id.note_modes,
                RemoteViews(context.packageName, if (mode == buds.currentMode) R.layout.note_mode_on else R.layout.note_mode_off).apply {
                    setTextViewText(R.id.note_mode, words.getString(mode.displayNameRes))
                    if (buds.canUse(mode)) setOnClickPendingIntent(R.id.note_mode, setMode(mode))
                    else setFloat(R.id.note_mode, "setAlpha", .5f)
                },
            )
        }
    }

    private fun setMode(mode: NoiseControlMode) = PendingIntent.getBroadcast(
        context, 10 + mode.ordinal, Intent(ACTION_SET_MODE).setPackage(context.packageName).putExtra(EXTRA_MODE, mode.name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun showStatus(buds: BudsUiState, rule: String?, picture: Bitmap?) = manager.notify(STATUS_NOTE, status(buds, rule, picture))

    /** Something that just happened. It leaves by itself. */
    fun showEvent(title: String, text: String) = manager.notify(EVENT_NOTE, note(title, text).setTimeoutAfter(EVENT_MS).setAutoCancel(true).build())

    fun clear() {
        manager.cancel(STATUS_NOTE)
        manager.cancel(EVENT_NOTE)
    }
}
