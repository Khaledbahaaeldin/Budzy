package com.benegedeniz.budsdynamiceq.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** The battery ring: one half per earbud, both filling upwards from the bottom. Shared by Home, the notification and the widgets. */
object BatteryRing {
    private const val SWEEP = 2.68f
    private const val LEFT_START = 1.8f
    private const val RIGHT_START = 1.34f

    /** Room between the fill and the rest of the track, as a part of the half. */
    const val GAP = .055f

    /** Above this the rest of the track is too short to draw. */
    const val FULL = .93f

    /**
     * Writes one half between two levels into [path]. It follows the outline of [radii] a little flatter than the
     * outline itself, [radius] from the centre. [ripple] is the height of the charging wave.
     */
    fun trace(
        path: Path, radii: FloatArray, isLeft: Boolean, from: Float, to: Float, cx: Float, cy: Float, radius: Float,
        rotation: Float = 0f, stretchX: Float = 1f, stretchY: Float = 1f, ripple: Float = 0f, time: Float = 0f,
    ) {
        path.rewind()
        val steps = 60
        for (i in 0..steps) {
            val level = from + (to - from) * i / steps
            val angle = if (isLeft) LEFT_START + SWEEP * level else RIGHT_START - SWEEP * level
            val r = (1f + (at(radii, angle - rotation) - 1f) * .9f) * radius + ripple * sin(angle * 22f - time * 6f)
            val x = cx + cos(angle) * r * stretchX
            val y = cy + sin(angle) * r * stretchY
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
    }

    private fun at(radii: FloatArray, angle: Float): Float {
        val turns = angle / (2 * PI).toFloat()
        val place = (turns - floor(turns)) * radii.size
        val i = place.toInt()
        val a = radii[i % radii.size]
        return a + (radii[(i + 1) % radii.size] - a) * (place - i)
    }
}

/** The numbers of the ring, in the corners it leaves free. */
@Composable
internal fun RingLabels(buds: BudsUiState, modifier: Modifier = Modifier) = Box(modifier.padding(horizontal = 20.dp)) {
    RingLabel(R.string.home_left, buds.leftBattery, 27.sp, Alignment.Start, Modifier.align(Alignment.BottomStart).padding(bottom = 2.dp))
    RingLabel(R.string.home_right, buds.rightBattery, 27.sp, Alignment.End, Modifier.align(Alignment.BottomEnd).padding(bottom = 2.dp))
    if (buds.caseBattery.isKnown) RingLabel(R.string.buds_case, buds.caseBattery, 19.sp, Alignment.End, Modifier.align(Alignment.TopEnd).padding(top = 13.dp))
}

@Composable
private fun RingLabel(@StringRes name: Int, battery: Battery, size: TextUnit, side: Alignment.Horizontal, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = side) {
        Text(
            battery.text, fontSize = size, lineHeight = size * 1.12f, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.headlineMedium,
            color = if (battery.isLow) scheme.error else if (battery.isKnown) scheme.onBackground else scheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(name), style = MaterialTheme.typography.bodyMedium.copy(letterSpacing = 0.sp), fontWeight = FontWeight.Medium, color = scheme.onSurfaceVariant)
            if (battery.isCharging) Icon(Icons.Rounded.Bolt, stringResource(R.string.charging), Modifier.size(17.dp), tint = scheme.primary)
        }
    }
}
