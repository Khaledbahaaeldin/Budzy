package com.benegedeniz.budsdynamiceq.ui.kit

import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Where the head points, as a quaternion in screen axes: x right, y up, z towards the viewer. */
class HeadPose(val x: Float, val y: Float, val z: Float, val w: Float) {
    companion object {
        val Ahead = HeadPose(0f, 0f, 0f, 1f)

        /** [yaw] turns to the viewer's right, [pitch] nods down, [roll] tilts; all in radians. */
        fun of(yaw: Float, pitch: Float, roll: Float = 0f): HeadPose {
            val cy = cos(yaw / 2); val sy = sin(yaw / 2)
            val cx = cos(pitch / 2); val sx = sin(pitch / 2)
            val cz = cos(roll / 2); val sz = sin(roll / 2)
            return HeadPose(
                cy * sx * cz + sy * cx * sz,
                sy * cx * cz - cy * sx * sz,
                cy * cx * sz - sy * sx * cz,
                cy * cx * cz + sy * sx * sz,
            )
        }
    }
}

/** One smooth surface: points, normals and triangles. */
private class Mesh(val points: FloatArray, val normals: FloatArray, val triangles: IntArray, val part: Int)

private const val SKIN = 0
private const val BUD = 1

private inline fun bump(v: Float, s: Float) = exp(-(v / s) * (v / s))

/** Closed grid of [rows] by [columns] points, wrapped around, with normals taken from its faces. */
private fun surface(rows: Int, columns: Int, part: Int, at: (u: Float, v: Float) -> FloatArray): Mesh {
    val points = FloatArray(rows * columns * 3)
    for (r in 0 until rows) for (c in 0 until columns) {
        at(c.toFloat() / columns, r.toFloat() / (rows - 1)).copyInto(points, (r * columns + c) * 3)
    }
    val triangles = IntArray((rows - 1) * columns * 6)
    var t = 0
    for (r in 0 until rows - 1) for (c in 0 until columns) {
        val a = r * columns + c
        val b = r * columns + (c + 1) % columns
        val d = a + columns
        val e = b + columns
        for (k in intArrayOf(a, d, b, b, d, e)) triangles[t++] = k
    }
    val normals = FloatArray(points.size)
    for (i in triangles.indices step 3) {
        val a = triangles[i] * 3; val b = triangles[i + 1] * 3; val c = triangles[i + 2] * 3
        val ux = points[b] - points[a]; val uy = points[b + 1] - points[a + 1]; val uz = points[b + 2] - points[a + 2]
        val vx = points[c] - points[a]; val vy = points[c + 1] - points[a + 1]; val vz = points[c + 2] - points[a + 2]
        val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
        for (k in intArrayOf(a, b, c)) { normals[k] += nx; normals[k + 1] += ny; normals[k + 2] += nz }
    }
    for (i in normals.indices step 3) {
        val l = sqrt(normals[i] * normals[i] + normals[i + 1] * normals[i + 1] + normals[i + 2] * normals[i + 2]).coerceAtLeast(1e-6f)
        normals[i] /= l; normals[i + 1] /= l; normals[i + 2] /= l
    }
    return Mesh(points, normals, triangles, part)
}

/** Seen from outside, triangles run so that their normals point out. */
private fun ball(rows: Int, columns: Int, part: Int, shape: (x: Float, y: Float, z: Float) -> FloatArray) = surface(rows, columns, part) { u, v ->
    val a = u * 2 * PI.toFloat()
    val b = v * PI.toFloat()
    shape(sin(b) * sin(a), cos(b), sin(b) * cos(a))
}

private fun face(x0: Float, y0: Float, z0: Float): FloatArray {
    var x = x0
    var y = y0
    var z = z0
    val front = max(0f, z)
    val low = max(0f, -y)
    x *= .8f * (1 - .3f * low * low)
    z *= .94f
    z += low * low * .1f * (if (z > 0) 1f else -1.2f)
    y *= 1.12f
    z += front * (
        .22f * bump(x0, .13f) * bump(y0 + .12f, .2f) + .07f * bump(x0, .1f) * bump(y0 - .12f, .22f) -
            .09f * (bump(x0 - .32f, .17f) + bump(x0 + .32f, .17f)) * bump(y0 - .1f, .13f) +
            .05f * bump(x0, .24f) * bump(y0 + .44f, .1f) + .07f * bump(x0, .26f) * bump(y0 + .78f, .16f)
        )
    return floatArrayOf(x, y, z)
}

private val HEAD: List<Mesh> by lazy {
    buildList {
        add(ball(46, 60, SKIN, ::face))
        for (side in intArrayOf(-1, 1)) {
            add(ball(12, 16, SKIN) { x, y, z ->
                val ez = z * .18f
                val ex = x * .1f
                val a = side * .45f
                floatArrayOf(side * .8f + ex * cos(a) + ez * sin(a), -.04f + y * .27f, -.06f - ex * sin(a) + ez * cos(a))
            })
            add(ball(12, 16, BUD) { x, y, z -> floatArrayOf(side * .9f + x * .1f, -.08f + y * .15f, .05f + z * .15f) })
        }
    }
}

private val NECK: Mesh by lazy {
    // Radius and height from under the jaw out to the shoulders.
    val profile = arrayOf(.40f to .1f, .405f to -.2f, .41f to -.5f, .5f to -.85f, .95f to -1.15f, 1.3f to -1.6f)
    surface(24, 40, SKIN) { u, v ->
        val f = v * (profile.size - 1)
        val i = f.toInt().coerceAtMost(profile.size - 2)
        val t = (f - i).let { it * it * (3 - 2 * it) }
        val r = profile[i].first + (profile[i + 1].first - profile[i].first) * t
        val y = profile[i].second + (profile[i + 1].second - profile[i].second) * t
        val a = u * 2 * PI.toFloat()
        floatArrayOf(sin(a) * r, y - .72f, cos(a) * r * .8f - .12f)
    }
}

/** Turns, lights and sorts the mesh, then hands the triangles to the canvas with a colour at every corner. */
private class HeadPainter {
    private val meshes = HEAD
    private val triangleCount = meshes.sumOf { it.triangles.size / 3 }
    private val pointCount = meshes.sumOf { it.points.size / 3 }
    private val screen = FloatArray(pointCount * 2)
    private val depth = FloatArray(pointCount)
    private val colors = IntArray(pointCount)
    private val order = LongArray(triangleCount)
    private val corners = IntArray(triangleCount * 3)
    private val outXY = FloatArray(triangleCount * 6)
    private val outColor = IntArray(triangleCount * 3)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val fill = Paint()

    fun draw(canvas: AndroidCanvas, size: Float, pose: HeadPose, skin: Color, bud: Color) {
        // The neck follows a little, so the head does not look screwed on.
        val yaw = 2 * (pose.w * pose.y + pose.x * pose.z)
        paint(canvas, listOf(NECK), HeadPose.of(yaw * .25f, 0f), size, skin, bud, .12f, 0f)
        paint(canvas, meshes, pose, size, skin, bud, .12f, 1f)
    }

    private fun paint(canvas: AndroidCanvas, parts: List<Mesh>, q: HeadPose, size: Float, skin: Color, bud: Color, lift: Float, forward: Float) {
        val cx = size / 2
        val cy = size / 2
        val zoom = size * 2.17f // 26 degree lens
        // Rotation matrix from the quaternion.
        val xx = q.x * q.x; val yy = q.y * q.y; val zz = q.z * q.z
        val xy = q.x * q.y; val xz = q.x * q.z; val yz = q.y * q.z
        val wx = q.w * q.x; val wy = q.w * q.y; val wz = q.w * q.z
        val m00 = 1 - 2 * (yy + zz); val m01 = 2 * (xy - wz); val m02 = 2 * (xz + wy)
        val m10 = 2 * (xy + wz); val m11 = 1 - 2 * (xx + zz); val m12 = 2 * (yz - wx)
        val m20 = 2 * (xz - wy); val m21 = 2 * (yz + wx); val m22 = 1 - 2 * (xx + yy)
        val push = forward * 2 * wx * .15f

        var base = 0
        var count = 0
        for (mesh in parts) {
            val p = mesh.points
            val n = mesh.normals
            val tone = if (mesh.part == SKIN) skin else bud
            val r = tone.red; val g = tone.green; val b = tone.blue
            val shine = if (mesh.part == SKIN) .16f else .5f
            for (i in 0 until p.size / 3) {
                val k = i * 3
                val x = m00 * p[k] + m01 * p[k + 1] + m02 * p[k + 2]
                val y = m10 * p[k] + m11 * p[k + 1] + m12 * p[k + 2] + lift
                val z = m20 * p[k] + m21 * p[k + 1] + m22 * p[k + 2] + push
                val s = zoom / (8.6f - z)
                screen[(base + i) * 2] = cx + x * s
                screen[(base + i) * 2 + 1] = cy - y * s
                depth[base + i] = z
                val nx = m00 * n[k] + m01 * n[k + 1] + m02 * n[k + 2]
                val ny = m10 * n[k] + m11 * n[k + 1] + m12 * n[k + 2]
                val nz = m20 * n[k] + m21 * n[k + 1] + m22 * n[k + 2]
                // Key light from the upper left, soft sky fill, a cool rim on the right, one highlight.
                val key = max(0f, nx * -.45f + ny * .62f + nz * .64f)
                val sky = .5f + .5f * ny
                val rim = (1f - max(0f, nz)).pow(3) * max(0f, nx * .8f + .2f)
                val gloss = max(0f, nx * -.28f + ny * .4f + nz * .87f).pow(26) * shine
                val light = .34f + .24f * sky + .52f * key
                fun channel(c: Float) = ((c * light + rim * .22f + gloss).coerceIn(0f, 1f) * 255).toInt()
                colors[base + i] = (0xFF shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
            }
            val tri = mesh.triangles
            for (i in tri.indices step 3) {
                val a = base + tri[i]; val c = base + tri[i + 1]; val e = base + tri[i + 2]
                val area = (screen[c * 2] - screen[a * 2]) * (screen[e * 2 + 1] - screen[a * 2 + 1]) - (screen[e * 2] - screen[a * 2]) * (screen[c * 2 + 1] - screen[a * 2 + 1])
                if (area >= 0f) continue // Facing away.
                corners[count * 3] = a; corners[count * 3 + 1] = c; corners[count * 3 + 2] = e
                val key = ((depth[a] + depth[c] + depth[e]) * 100_000f).toLong() + 10_000_000L
                order[count] = (key shl 20) or count.toLong()
                count++
            }
            base += p.size / 3
        }
        order.sort(0, count)
        for (i in 0 until count) {
            val t = (order[i] and 0xFFFFF).toInt() * 3
            for (j in 0..2) {
                val v = corners[t + j]
                outXY[i * 6 + j * 2] = screen[v * 2]
                outXY[i * 6 + j * 2 + 1] = screen[v * 2 + 1]
                outColor[i * 3 + j] = colors[v]
            }
        }
        smoothEdges(canvas, parts, size)
        canvas.drawVertices(AndroidCanvas.VertexMode.TRIANGLES, count * 6, outXY, 0, null, 0, outColor, 0, null, 0, 0, fill)
    }

    /** Triangles are drawn without anti-aliasing, so a soft line along the outline hides the steps. */
    private fun smoothEdges(canvas: AndroidCanvas, parts: List<Mesh>, size: Float) {
        edge.strokeWidth = max(1.5f, size / 260f)
        var base = 0
        for (mesh in parts) {
            val tri = mesh.triangles
            // Triangles come in pairs that share a grid cell, so a cell with one side turned away lies on the outline.
            for (i in tri.indices step 6) {
                val first = faces(base, tri, i)
                val second = faces(base, tri, i + 3)
                if (first == second) continue
                val a = base + tri[i + 1]
                val b = base + tri[i + 2]
                edge.color = colors[a]
                canvas.drawLine(screen[a * 2], screen[a * 2 + 1], screen[b * 2], screen[b * 2 + 1], edge)
            }
            base += mesh.points.size / 3
        }
    }

    private fun faces(base: Int, tri: IntArray, i: Int): Boolean {
        val a = base + tri[i]; val c = base + tri[i + 1]; val e = base + tri[i + 2]
        return (screen[c * 2] - screen[a * 2]) * (screen[e * 2 + 1] - screen[a * 2 + 1]) - (screen[e * 2] - screen[a * 2]) * (screen[c * 2 + 1] - screen[a * 2 + 1]) < 0f
    }
}

/** A head wearing earbuds, in the colours of the theme. [pose] is read while drawing, so moving it costs no recomposition. */
@Composable
fun Head3D(modifier: Modifier = Modifier, alpha: Float = 1f, budColor: Color? = null, pose: () -> HeadPose) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < .5f
    val skin = lerp(scheme.primary, scheme.primaryContainer, if (dark) .15f else .45f)
    val bud = budColor ?: scheme.tertiary
    val painter = remember { HeadPainter() }
    Canvas(modifier) {
        val side = min(size.width, size.height)
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val saved = if (alpha < 1f) native.saveLayerAlpha(0f, 0f, size.width, size.height, (alpha * 255).toInt()) else native.save()
            native.translate((size.width - side) / 2, (size.height - side) / 2)
            painter.draw(native, side, pose(), skin, bud)
            native.restoreToCount(saved)
        }
    }
}
