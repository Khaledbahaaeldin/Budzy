@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.sound

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.ui.buds.BudsViewModel
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.home.bothWorn
import com.benegedeniz.budsdynamiceq.ui.kit.Btn
import com.benegedeniz.budsdynamiceq.ui.kit.BudzySlider
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.Card
import com.benegedeniz.budsdynamiceq.ui.kit.CardText
import com.benegedeniz.budsdynamiceq.ui.kit.CardTitle
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.Statement
import com.benegedeniz.budsdynamiceq.ui.kit.display
import com.benegedeniz.budsdynamiceq.ui.kit.drawShape
import kotlin.math.abs
import kotlin.math.roundToInt

/** The earbuds count 0 (all left) to 32 (all right). */
internal const val CENTER = 16

@Composable
internal fun balanceName(value: Int): String {
    val percent = (abs(value - CENTER) / 16f * 100).roundToInt()
    return when {
        value < CENTER -> stringResource(R.string.balance_left, percent)
        value > CENTER -> stringResource(R.string.balance_right, percent)
        else -> stringResource(R.string.balance_centered)
    }
}

@Composable
fun BalanceScreen(viewModel: BudsViewModel, onBack: () -> Unit, onTest: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler { onBack() }
    val buds by viewModel.uiState.collectAsState()
    BalanceContent(buds.stereoBalance, buds.isConnected, buds.bothWorn, viewModel::setStereoBalance, onTest, onBack, modifier)
}

@Composable
fun BalanceContent(balance: Int, isConnected: Boolean, canTest: Boolean, onBalance: (Int) -> Unit, onTest: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    var isHeld by remember { mutableStateOf(false) }
    var place by remember { mutableFloatStateOf(balance.toFloat()) }
    LaunchedEffect(balance) { if (!isHeld) place = balance.toFloat() }
    val value = place.roundToInt()
    // The earbuds take a moment per change, so while the finger moves only the latest value is sent now and then.
    LaunchedEffect(isHeld) {
        var sent = balance
        while (isHeld) {
            val now = place.roundToInt()
            if (now != sent) {
                sent = now
                onBalance(now)
            }
            kotlinx.coroutines.delay(250)
        }
    }

    Page(stringResource(R.string.left_right_sound_balance), modifier, onBack = onBack) {
        Lobes(value, Modifier.fillMaxWidth().alpha(if (isConnected) 1f else .5f))
        Statement(balanceName(value), null, Modifier.padding(top = 4.dp, bottom = 14.dp), size = 38)
        BudzySlider(
            place,
            { raw ->
                isHeld = true
                val next = if (raw in 15f..17f) 16f else raw
                if (next.roundToInt() != place.roundToInt()) {
                    haptics.performHapticFeedback(if (next == 16f) HapticFeedbackType.SegmentTick else HapticFeedbackType.SegmentFrequentTick)
                }
                place = next
            },
            0f..32f, stringResource(R.string.balance_slider), centered = true, enabled = isConnected,
            onDone = {
                isHeld = false
                onBalance(place.roundToInt())
            },
        )
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 22.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            val side = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.home_left), style = side, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f).clearAndSetSemantics {})
            Btn(
                stringResource(R.string.balance_center),
                {
                    place = 16f
                    onBalance(CENTER)
                },
                kind = ButtonKind.TEXT, small = true, enabled = isConnected && value != CENTER,
            )
            Text(stringResource(R.string.home_right), style = side, color = MaterialTheme.colorScheme.onBackground, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.weight(1f).clearAndSetSemantics {})
        }
        val scheme = MaterialTheme.colorScheme
        Card(Modifier.alpha(if (canTest) 1f else .6f), scheme.primaryContainer, scheme.onPrimaryContainer, onClick = if (canTest) onTest else null) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                    CardTitle(stringResource(R.string.balance_by_ear))
                    CardText(stringResource(R.string.balance_by_ear_text))
                }
                if (canTest) Icon(Icons.AutoMirrored.Rounded.ArrowForward, null)
            }
        }
    }
}

/** One shape per ear; the louder side grows and both roll with the change. */
@Composable
internal fun Lobes(balance: Int, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val percent by animateFloatAsState((balance - CENTER) / 16f * 100, MaterialTheme.motionScheme.fastSpatialSpec(), label = "balance")
    val text = rememberTextMeasurer()
    val style = display(32)
    val l = stringResource(R.string.l)
    val r = stringResource(R.string.r)
    val path = remember { Path() }
    Canvas(modifier.height(220.dp).clearAndSetSemantics {}) {
        val u = minOf(size.width / 360f, size.height / 220f)
        fun lobe(x: Float, radius: Float, turn: Float, color: androidx.compose.ui.graphics.Color, ink: androidx.compose.ui.graphics.Color, name: String) {
            val at = Offset(center.x + x * u, center.y)
            drawShape(path, RadialShape.Cookie9.radii, color, radius * u, turn, at)
            val measured = text.measure(name, style)
            drawText(measured, ink, at - Offset(measured.size.width / 2f, measured.size.height / 2f))
        }
        lobe(-76f, 76f - percent * .26f, -percent * .012f, scheme.primary, scheme.onPrimary, l)
        lobe(76f, 76f + percent * .26f, percent * .012f, scheme.tertiaryContainer, scheme.onTertiaryContainer, r)
    }
}
