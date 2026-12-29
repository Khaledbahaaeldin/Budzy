package com.benegedeniz.budsdynamiceq.ui.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsController
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.ui.home.BatteryRing
import com.benegedeniz.budsdynamiceq.ui.home.EarbudArt
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.home.budAlpha
import com.benegedeniz.budsdynamiceq.ui.kit.drawPair
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.PI
import kotlin.math.sin

// What the widgets, the notification and the tile share: they are drawn by Android, so they need plain pictures.

/** The part of the app's state that is shown outside it. */
fun BudsController.now() = BudsUiState(
    isConnected = isConnected.value, effectiveModel = effectiveModel.value ?: com.benegedeniz.budsdynamiceq.bluetooth.BudsModel.UNKNOWN,
    savedFinish = savedFinish.value, detectedFinish = detectedFinish.value,
    batteryL = batteryL.value, batteryR = batteryR.value, batteryCase = batteryCase.value, placementL = placementL.value, placementR = placementR.value,
    chargingL = chargingL.value, chargingR = chargingR.value, chargingCase = chargingCase.value,
    oneEarbudNoiseControlEnabled = oneEarbudNoiseControlEnabled.value, activeNoiseControl = activeNoiseControl.value,
)

fun BudsController.outside(): Flow<BudsUiState> = combine(
    listOf<Flow<Any?>>(
        isConnected, effectiveModel, savedFinish, detectedFinish, batteryL, batteryR, batteryCase, placementL, placementR,
        chargingL, chargingR, chargingCase, oneEarbudNoiseControlEnabled, activeNoiseControl,
    ),
) { now() }.distinctUntilChanged()

@DrawableRes
fun modeDrawable(mode: NoiseControlMode?): Int = when (mode) {
    NoiseControlMode.NOISE_CANCELLATION -> R.drawable.ic_mode_anc
    NoiseControlMode.TRANSPARENT -> R.drawable.ic_mode_transparent
    NoiseControlMode.ADAPTIVE -> R.drawable.ic_mode_adaptive
    else -> R.drawable.ic_mode_off
}

/** The pair at rest in the middle of a picture, [height] tall. Each earbud fades when it is not worn, both when nothing is connected. */
internal fun pairPicture(art: EarbudArt, buds: BudsUiState, height: Float, width: Int, room: Int): Bitmap {
    val image = ImageBitmap(width.coerceAtLeast(1), room.coerceAtLeast(1))
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) {
        if (buds.isConnected) drawPair(art, height / 196f, 0f, budAlpha(buds.placementL), budAlpha(buds.placementR)) else drawPair(art, height / 196f, 0f, alpha = .45f)
    }
    return image.asAndroidBitmap()
}

// The plain pictures below are masks: they carry no color of their own and are tinted where they are shown.

/** [shape] as large as the picture, or with its middle line [radius] pixels from the centre. */
internal fun shapePicture(shape: RadialShape, width: Int, height: Int = width, radius: Float = width / 2f / shape.radii.max()): Bitmap = mask(width, height) {
    val path = androidx.compose.ui.graphics.Path()
    RadialShape.trace(path, shape.radii, width / 2f, height / 2f, radius)
    drawPath(path.asAndroidPath(), fill())
}

/** One stretch of the battery ring. */
internal class RingPart(val isLeft: Boolean, val from: Float, val to: Float)

internal fun ringPicture(shape: RadialShape, parts: List<RingPart>, width: Int, height: Int, radius: Float, stroke: Float): Bitmap = mask(width, height) {
    val path = androidx.compose.ui.graphics.Path()
    parts.forEach {
        BatteryRing.trace(path, shape.radii, it.isLeft, it.from, it.to, width / 2f, height / 2f, radius)
        drawPath(path.asAndroidPath(), line(stroke))
    }
}

/** The see-through line on the chosen mode's button: it swings as far as [share] of the sound outside. */
internal fun soundPicture(share: Float, width: Int, height: Int): Bitmap = mask(width, height) {
    val stroke = height / 4f
    val wave = height * 1.7f
    val path = Path()
    var x = stroke
    while (x <= width - stroke) {
        val y = height / 2f + (height - stroke) / 2 * share * sin(x / wave * 2 * PI).toFloat()
        if (path.isEmpty) path.moveTo(x, y) else path.lineTo(x, y)
        x += 1f
    }
    drawPath(path, line(stroke).apply { alpha = 153 })
}

/** What fills a battery pill: up to [level] from the left, or from the bottom when it [stands]. */
internal fun fillPicture(level: Float, stands: Boolean, width: Int, height: Int, corner: Float, inner: Float): Bitmap = mask(width, height) {
    val w = width.toFloat()
    val h = height.toFloat()
    clipPath(Path().apply { addRoundRect(0f, 0f, w, h, corner, corner, Path.Direction.CW) })
    // Starts well outside, so only the end that shows the level is rounded.
    if (stands) drawRoundRect(0f, h * (1f - level), w, h + inner * 2, inner, inner, fill()) else drawRoundRect(-inner * 2, 0f, w * level, h, inner, inner, fill())
}

private fun fill() = Paint(Paint.ANTI_ALIAS_FLAG)

private fun line(width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = width
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
}

/** One byte a pixel: notifications and widgets may only carry so much. */
private inline fun mask(width: Int, height: Int, draw: Canvas.() -> Unit): Bitmap =
    Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ALPHA_8).also { Canvas(it).draw() }
