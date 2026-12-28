package com.benegedeniz.budsdynamiceq.ui.home

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/** A closed shape described by its radius at evenly spaced angles, so any two shapes can be blended. */
class RadialShape(val radii: FloatArray) {
    companion object {
        const val POINTS = 144
        private val COS = FloatArray(POINTS) { cos(it * 2 * PI / POINTS).toFloat() }
        private val SIN = FloatArray(POINTS) { sin(it * 2 * PI / POINTS).toFloat() }

        fun petals(count: Int, depth: Float) =
            RadialShape(FloatArray(POINTS) { 1f + depth * cos(count * it * 2 * PI / POINTS).toFloat() })

        val Circle = petals(1, 0f)
        val Cookie6 = petals(6, .075f)
        val Cookie9 = petals(9, .052f)
        val Bloom = petals(8, .125f)
        val Cookie4 = petals(4, .09f)
        val Cookie12 = petals(12, .04f)
        val Burst = RadialShape(
            FloatArray(POINTS) {
                val turn = it * 12f / POINTS
                1f + .13f * (abs(turn - floor(turn) - .5f) * 4f - 1f)
            }
        )

        /** Writes the outline of [radii] into [path]. */
        fun trace(
            path: Path, radii: FloatArray, cx: Float, cy: Float, radius: Float,
            rotation: Float = 0f, stretchX: Float = 1f, stretchY: Float = 1f,
        ) {
            val c = cos(rotation)
            val s = sin(rotation)
            path.rewind()
            for (i in 0 until POINTS) {
                val x = COS[i] * radii[i] * radius
                val y = SIN[i] * radii[i] * radius
                val px = cx + (x * c - y * s) * stretchX
                val py = cy + (x * s + y * c) * stretchY
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
        }
    }
}

/** The hero shape stands for the noise mode: rounder means quieter handling, petals mean open to the world. */
internal fun shapeFor(mode: NoiseControlMode): RadialShape = when (mode) {
    NoiseControlMode.NOISE_CANCELLATION -> RadialShape.Cookie9
    NoiseControlMode.ADAPTIVE -> RadialShape.Cookie6
    NoiseControlMode.TRANSPARENT -> RadialShape.Bloom
    else -> RadialShape.Circle
}

/**
 * Blends [shapes] at a fractional [position] into [out]. A position slightly outside the range (spring overshoot
 * or a drag past the end) extrapolates, which is what makes the shape feel elastic.
 */
internal fun blendAt(shapes: List<RadialShape>, position: Float, out: FloatArray) {
    if (shapes.size == 1) {
        shapes[0].radii.copyInto(out)
        return
    }
    val i = floor(position).toInt().coerceIn(0, shapes.size - 2)
    val t = (position - i).coerceIn(-.3f, 1.3f)
    val a = shapes[i].radii
    val b = shapes[i + 1].radii
    for (k in out.indices) out[k] = a[k] + (b[k] - a[k]) * t
}

/** A [RadialShape] as a Compose clip shape. */
internal class RadialClip(private val shape: RadialShape) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val largest = shape.radii.max()
        val path = Path()
        RadialShape.trace(path, shape.radii, size.width / 2, size.height / 2, min(size.width, size.height) / 2 / largest)
        return Outline.Generic(path)
    }
}
