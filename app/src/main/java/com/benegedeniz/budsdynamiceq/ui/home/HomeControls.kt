@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode

internal fun modeIcon(mode: NoiseControlMode): ImageVector = when (mode) {
    NoiseControlMode.NOISE_CANCELLATION -> Icons.Rounded.NoiseAware
    NoiseControlMode.TRANSPARENT -> Icons.Rounded.Hearing
    NoiseControlMode.ADAPTIVE -> Icons.Rounded.AutoAwesome
    else -> Icons.Rounded.NoiseControlOff
}

/** Clickable surface whose corners tighten and whose scale dips on press, on the fast spatial spring. */
fun Modifier.springClickable(
    corner: Dp,
    pressedCorner: Dp = corner * .6f,
    pressedScale: Float = .97f,
    enabled: Boolean = true,
    role: Role = Role.Button,
    onClick: () -> Unit,
): Modifier = composed {
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed && enabled) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "press",
    )
    this
        .graphicsLayer {
            val s = 1f - (1f - pressedScale) * press
            scaleX = s
            scaleY = s
            shape = RoundedCornerShape((corner + (pressedCorner - corner) * press).coerceAtLeast(0.dp))
            clip = true
        }
        .clickable(source, ripple(), enabled = enabled, role = role) {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onClick()
        }
}

/** A short scale of steps with a sliding pill, used for transparent volume and ANC strength. */
@Composable
fun LevelSteps(
    title: String,
    steps: List<String>,
    selected: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val current = selected.coerceIn(0, steps.lastIndex)
    val pill by animateFloatAsState(current.toFloat(), MaterialTheme.motionScheme.fastSpatialSpec(), label = "level")
    Column(modifier.fillMaxWidth().graphicsLayer { alpha = if (enabled) 1f else .5f }) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .drawBehind {
                    val inset = 4.dp.toPx()
                    val radius = CornerRadius(size.height / 2)
                    drawRoundRect(scheme.surfaceContainerHighest, cornerRadius = radius)
                    val cell = (size.width - inset * 2) / steps.size
                    drawRoundRect(
                        scheme.secondaryContainer,
                        topLeft = Offset((inset + cell * pill).coerceIn(0f, size.width - cell), inset),
                        size = Size(cell, size.height - inset * 2), cornerRadius = radius,
                    )
                }
                .padding(horizontal = 4.dp)
                .selectableGroup(),
        ) {
            steps.forEachIndexed { i, label ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(i == current, null, null, enabled = enabled, role = Role.RadioButton) {
                            if (i != current) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(i)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (i == current) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
