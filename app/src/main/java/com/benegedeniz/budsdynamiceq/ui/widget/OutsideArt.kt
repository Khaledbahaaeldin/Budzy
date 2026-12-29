package com.benegedeniz.budsdynamiceq.ui.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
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
import com.benegedeniz.budsdynamiceq.ui.home.EarbudArt
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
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
    oneEarbudNoiseControlEnabled = oneEarbudNoiseControlEnabled.value, activeNoiseControl = activeNoiseControl.value,
)

fun BudsController.outside(): Flow<BudsUiState> = combine(
    listOf<Flow<Any?>>(
        isConnected, effectiveModel, savedFinish, detectedFinish, batteryL, batteryR, batteryCase, placementL, placementR, oneEarbudNoiseControlEnabled, activeNoiseControl,
    ),
) { now() }.distinctUntilChanged()

@DrawableRes
fun modeDrawable(mode: NoiseControlMode?): Int = when (mode) {
    NoiseControlMode.NOISE_CANCELLATION -> R.drawable.ic_mode_anc
    NoiseControlMode.TRANSPARENT -> R.drawable.ic_mode_transparent
    NoiseControlMode.ADAPTIVE -> R.drawable.ic_mode_adaptive
    else -> R.drawable.ic_mode_off
}

/** The pair at rest, cut close. */
fun pairPicture(art: EarbudArt, height: Int): Bitmap {
    val image = ImageBitmap(height * 3 / 2, height)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) { drawPair(art, height / 196f, 0f) }
    return image.asAndroidBitmap()
}

/** [shape] in white, for tinting. */
internal fun shapePicture(shape: RadialShape, size: Int): Bitmap {
    val path = androidx.compose.ui.graphics.Path()
    RadialShape.trace(path, shape.radii, size / 2f, size / 2f, size / 2f / shape.radii.max())
    return picture(size, size) { drawPath(path.asAndroidPath(), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }) }
}

/** A battery line in white, for tinting: the wavy part up to [level], or with [isRest] the straight part after it. */
fun wavePicture(level: Float, isRest: Boolean, width: Int, height: Int): Bitmap = picture(width, height) {
    val stroke = height * .38f
    val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }
    val from = stroke / 2
    val to = width - stroke / 2
    val end = from + (to - from) * level.coerceIn(0f, 1f)
    if (isRest) {
        val start = if (level <= 0f) from else end + stroke * 2f
        if (start < to) drawLine(start, height / 2f, to, height / 2f, pen)
    } else if (level > 0f) {
        val length = height * 2.2f
        val swing = (height - stroke) / 2
        val path = Path().apply { moveTo(from, height / 2f) }
        var x = from
        while (x < end) {
            x = (x + 1f).coerceAtMost(end)
            path.lineTo(x, height / 2f + swing * sin((x - from) / length * 2 * PI).toFloat())
        }
        drawPath(path, pen)
    }
}

private inline fun picture(width: Int, height: Int, draw: Canvas.() -> Unit): Bitmap =
    Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888).also { Canvas(it).draw() }
