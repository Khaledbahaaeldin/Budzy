package com.benegedeniz.budsdynamiceq.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.benegedeniz.budsdynamiceq.MainActivity
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.ui.home.Battery
import com.benegedeniz.budsdynamiceq.ui.home.BatteryRing
import com.benegedeniz.budsdynamiceq.ui.home.EarbudArt
import com.benegedeniz.budsdynamiceq.ui.home.availableModes
import com.benegedeniz.budsdynamiceq.ui.home.canUse
import com.benegedeniz.budsdynamiceq.ui.home.caseBattery
import com.benegedeniz.budsdynamiceq.ui.home.currentMode
import com.benegedeniz.budsdynamiceq.ui.home.leftBattery
import com.benegedeniz.budsdynamiceq.ui.home.rightBattery
import com.benegedeniz.budsdynamiceq.ui.home.shapeFor
import com.benegedeniz.budsdynamiceq.ui.home.soundLetIn
import com.benegedeniz.budsdynamiceq.ui.home.withoutModesRes
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import com.benegedeniz.budsdynamiceq.ui.widget.batteryText
import com.benegedeniz.budsdynamiceq.ui.widget.RingPart
import com.benegedeniz.budsdynamiceq.ui.widget.modeDrawable
import com.benegedeniz.budsdynamiceq.ui.widget.nextMode
import com.benegedeniz.budsdynamiceq.ui.widget.pairPicture
import com.benegedeniz.budsdynamiceq.ui.widget.ringPicture
import com.benegedeniz.budsdynamiceq.ui.widget.shapePicture
import com.benegedeniz.budsdynamiceq.ui.widget.soundPicture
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

    fun status(buds: BudsUiState, rule: String?, art: EarbudArt?): Notification {
        val words = LanguageUtils.setLocale(context)
        val title = if (buds.isConnected) state(words, buds) else words.getString(R.string.out_disconnected)
        val note = note(title, if (buds.isConnected) rule ?: batteryText(words, buds) else words.getString(R.string.out_tap)).setOngoing(true)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle()).setCustomContentView(collapsed(words, buds, art))
        if (buds.isConnected) note.setCustomBigContentView(expanded(words, buds, rule, art))
        return note.build()
    }

    private fun state(words: Context, buds: BudsUiState) = words.getString(
        when {
            buds.leftBattery.isCharging && buds.rightBattery.isCharging -> R.string.charging
            buds.effectiveModel.hasNoiseControl -> buds.currentMode.displayNameRes
            else -> buds.effectiveModel.withoutModesRes
        },
    )

    /** One short row: the earbuds in their battery ring, the mode, and a shape that goes to the next one. */
    fun collapsed(words: Context, buds: BudsUiState, art: EarbudArt?) = RemoteViews(context.packageName, R.layout.notification_collapsed).apply {
        hero(buds, art, 50, 48, 7.5f)
        setTextViewText(R.id.note_title, if (buds.isConnected) state(words, buds) else words.getString(R.string.out_disconnected))
        setTextViewText(R.id.note_text, words.getString(R.string.out_tap))
        fit(R.id.note_title, 16f)
        fit(R.id.note_text, 14f)
        setViewVisibility(R.id.note_text, if (buds.isConnected) View.GONE else View.VISIBLE)
        setViewVisibility(R.id.note_numbers, if (buds.isConnected) View.VISIBLE else View.GONE)
        removeAllViews(R.id.note_numbers)
        if (buds.isConnected) {
            setContentDescription(R.id.note_numbers, batteryText(words, buds))
            listOf(buds.leftBattery, buds.rightBattery).forEach { addView(R.id.note_numbers, number(R.layout.note_number, it, R.color.note_soft).apply { fit(R.id.note_percent, 15f) }) }
        }
        val next = nextMode(buds)
        setViewVisibility(R.id.note_next, if (next == null) View.GONE else View.VISIBLE)
        if (next != null) {
            setImageViewBitmap(R.id.note_next_shape, shapePicture(shapeFor(buds.currentMode), px(48)))
            setImageViewResource(R.id.note_next_icon, modeDrawable(buds.currentMode))
            setContentDescription(R.id.note_next, words.getString(R.string.out_next, words.getString(next.displayNameRes)))
            setOnClickPendingIntent(R.id.note_next, setMode(next))
        }
    }

    /** The home page in small. */
    fun expanded(words: Context, buds: BudsUiState, rule: String?, art: EarbudArt?) = RemoteViews(context.packageName, R.layout.notification_expanded).apply {
        hero(buds, art, 107, 104, 5.5f)
        setTextViewText(R.id.note_title, BudsBrand.shorten(words.getString(buds.effectiveModel.displayNameRes)))
        setTextViewText(R.id.note_mode_name, state(words, buds))
        removeAllViews(R.id.note_batteries)
        listOf(R.string.home_left to buds.leftBattery, R.string.home_right to buds.rightBattery, R.string.buds_case to buds.caseBattery).forEachIndexed { i, (label, battery) ->
            if (i < 2 || battery.isKnown) {
                addView(R.id.note_batteries, number(R.layout.note_battery, battery, R.color.note_text).apply { setTextViewText(R.id.note_name, words.getString(label)) })
            }
        }
        setViewVisibility(R.id.note_rule, if (rule == null) View.GONE else View.VISIBLE)
        setTextViewText(R.id.note_text, rule)
        removeAllViews(R.id.note_modes)
        setViewVisibility(R.id.note_modes, if (buds.effectiveModel.hasNoiseControl) View.VISIBLE else View.GONE)
        val modes = availableModes(buds.effectiveModel)
        if (buds.effectiveModel.hasNoiseControl) modes.forEach { mode ->
            val isOn = mode == buds.currentMode
            val button = RemoteViews(context.packageName, if (isOn) R.layout.note_mode_on else if (modes.size > 3) R.layout.note_mode_tight else R.layout.note_mode_off)
            val name = words.getString(mode.displayNameRes)
            button.setImageViewResource(R.id.note_mode_icon, modeDrawable(mode))
            button.setContentDescription(R.id.note_mode, name)
            if (isOn) {
                button.setTextViewText(R.id.note_mode_label, name)
                button.setImageViewBitmap(R.id.note_sound, soundPicture(soundLetIn(mode), px(130), px(12)))
            }
            if (buds.canUse(mode)) button.setOnClickPendingIntent(R.id.note_mode, setMode(mode)) else button.setFloat(R.id.note_mode, "setAlpha", .5f)
            addView(R.id.note_modes, button)
        }
    }

    private fun number(layout: Int, battery: Battery, color: Int) = RemoteViews(context.packageName, layout).apply {
        setTextViewText(R.id.note_percent, battery.text)
        val ink = if (battery.isLow) R.color.note_error else color
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setColor(R.id.note_percent, "setTextColor", ink) else setTextColor(R.id.note_percent, context.getColor(ink))
        setViewVisibility(R.id.note_bolt, if (battery.isCharging) View.VISIBLE else View.GONE)
    }

    /** Android gives a collapsed notification 48dp, so its text can follow the system's text size only so far. */
    private fun RemoteViews.fit(id: Int, size: Float) = setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, size * context.resources.configuration.fontScale.coerceAtMost(1.2f))

    /** Fills the layers of note_hero. [stroke] is in units of a stage 132 wide. */
    private fun RemoteViews.hero(buds: BudsUiState, art: EarbudArt?, widthDp: Int, heightDp: Int, stroke: Float) {
        val width = px(widthDp)
        val height = px(heightDp)
        val u = height / 128f
        val shape = shapeFor(if (buds.isConnected) buds.currentMode else NoiseControlMode.OFF)
        val layer = when {
            !buds.isConnected || buds.currentMode == NoiseControlMode.OFF -> R.id.note_shape_quiet
            buds.currentMode == NoiseControlMode.NOISE_CANCELLATION -> R.id.note_shape_strong
            else -> R.id.note_shape_soft
        }
        setImageViewBitmap(layer, shapePicture(shape, width, height, 43.5f * u))
        val sides = if (buds.isConnected) listOf(true to buds.leftBattery, false to buds.rightBattery) else emptyList()
        fun ring(id: Int, parts: List<RingPart>) {
            if (parts.isNotEmpty()) setImageViewBitmap(id, ringPicture(shape, parts, width, height, 56f * u, stroke * u))
        }
        val shown = { battery: Battery -> if (battery.isKnown) battery.level else 0f }
        ring(R.id.note_ring_rest, sides.filter { shown(it.second) < BatteryRing.FULL }.map { (left, b) -> RingPart(left, if (b.isKnown) b.level + BatteryRing.GAP else 0f, 1f) })
        ring(R.id.note_ring_level, sides.filter { it.second.isKnown && !it.second.isLow }.map { (left, b) -> RingPart(left, 0f, b.level) })
        ring(R.id.note_ring_low, sides.filter { it.second.isLow }.map { (left, b) -> RingPart(left, 0f, b.level) })
        if (art != null) setImageViewBitmap(R.id.note_buds, pairPicture(art, buds, 82f * u, width, height))
    }

    private fun px(dp: Int) = (dp * context.resources.displayMetrics.density).toInt()

    private fun setMode(mode: NoiseControlMode) = PendingIntent.getBroadcast(
        context, 10 + mode.ordinal, Intent(ACTION_SET_MODE).setPackage(context.packageName).putExtra(EXTRA_MODE, mode.name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun showStatus(buds: BudsUiState, rule: String?, art: EarbudArt?) = manager.notify(STATUS_NOTE, status(buds, rule, art))

    /** Something that just happened. It leaves by itself. */
    fun showEvent(title: String, text: String) = manager.notify(EVENT_NOTE, note(title, text).setTimeoutAfter(EVENT_MS).setAutoCancel(true).build())

    fun clear() {
        manager.cancel(STATUS_NOTE)
        manager.cancel(EVENT_NOTE)
    }
}
