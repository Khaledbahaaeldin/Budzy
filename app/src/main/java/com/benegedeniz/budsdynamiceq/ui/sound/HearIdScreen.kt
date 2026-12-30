@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.sound

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.EarCurves
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.HearIdProfile
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.HearIdState
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.SoundcoreStatus
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.hearIdNumber
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.hearIdNumbers
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.hearIdProfile
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.data.model.CustomEqualizer
import com.benegedeniz.budsdynamiceq.ui.buds.BudsViewModel
import com.benegedeniz.budsdynamiceq.ui.home.BUD_SIZE
import com.benegedeniz.budsdynamiceq.ui.home.EarbudArt
import com.benegedeniz.budsdynamiceq.ui.home.drawBud
import com.benegedeniz.budsdynamiceq.ui.kit.BarButton
import com.benegedeniz.budsdynamiceq.ui.kit.BudzySheet
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.Choice
import com.benegedeniz.budsdynamiceq.ui.kit.LocalNotices
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.SMALL
import com.benegedeniz.budsdynamiceq.ui.kit.Segments
import com.benegedeniz.budsdynamiceq.ui.kit.Statement
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.cardColor
import com.benegedeniz.budsdynamiceq.ui.kit.rememberEarbudArt
import kotlinx.coroutines.delay

private val TENTHS = GainScale(EarCurves.LIMIT, EarCurves.STEP, ::hearIdNumber)
private const val UNDO_STEPS = 50

@Composable
fun HearIdScreen(viewModel: BudsViewModel, onBack: () -> Unit, onTest: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler { onBack() }
    val buds by viewModel.uiState.collectAsState()
    val live by viewModel.soundcoreStatus.collectAsState()
    // The last profile stays readable after the earbuds have left.
    var last by remember { mutableStateOf<SoundcoreStatus?>(null) }
    LaunchedEffect(live) { if (live != null) last = live }
    val context = LocalContext.current
    val notices = LocalNotices.current
    val copied = stringResource(R.string.hear_id_copied)
    HearIdContent(
        status = live ?: last,
        isConnected = buds.isConnected && live != null,
        modelName = stringResource(buds.effectiveModel.displayNameRes),
        finish = buds.finish,
        onSwitch = viewModel::setHearId,
        onCurves = viewModel::setHearIdCurves,
        onCopy = {
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("HearID", it))
            if (Build.VERSION.SDK_INT < 33) notices?.show(copied) // Newer versions of Android say so themselves.
        },
        onTest = onTest,
        onBack = onBack,
        modifier = modifier,
    )
}

/** [onCurves] gets the owner's own curves, or null to use the original. */
@Composable
fun HearIdContent(
    status: SoundcoreStatus?, isConnected: Boolean, modelName: String, finish: BudsFinish?,
    onSwitch: (Boolean) -> Unit, onCurves: (EarCurves?) -> Unit, onCopy: (String) -> Unit, onTest: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier,
) {
    val profile = status?.hearIdProfile
    if (profile == null) {
        Page(stringResource(R.string.hear_id), modifier, onBack = onBack) {
            if (status == null) Statement(stringResource(R.string.hear_id), stringResource(R.string.need_sound), Modifier.padding(top = 96.dp))
            else Statement(stringResource(R.string.hear_id_no_profile), stringResource(R.string.hear_id_no_profile_about), Modifier.padding(top = 96.dp))
        }
        return
    }
    val isOn = status.isHearIdOn
    val isGenre = status.hearIdState == HearIdState.GENRE
    val canEdit = isConnected && isOn && !isGenre

    // What the finger has drawn but the earbuds have not been given yet, or have not confirmed.
    var draft by remember { mutableStateOf<EarCurves?>(null) }
    var sent by remember { mutableStateOf<EarCurves?>(null) }
    var past by remember(profile.original) { mutableStateOf(emptyList<EarCurves>()) }
    var gestureStart by remember { mutableStateOf<EarCurves?>(null) }
    var isHeld by remember { mutableStateOf(false) }
    var movesBoth by rememberSaveable { mutableStateOf(false) }
    var isCopying by remember { mutableStateOf(false) }
    val yours = draft ?: profile.yours

    fun send(curves: EarCurves) {
        draft = curves
        sent = curves
        onCurves(curves)
    }
    val flush by rememberUpdatedState { draft?.takeIf { it != sent }?.let(::send) ?: Unit }
    LaunchedEffect(profile) { if (draft == sent) draft = null }
    LaunchedEffect(draft) {
        if (draft == null) sent = null
        else {
            delay(250)
            flush()
        }
    }
    DisposableEffect(Unit) { onDispose { flush() } }

    fun change(ear: Int, band: Int, gain: Int) {
        val from = gestureStart ?: yours
        if (gestureStart == null) {
            past = (past + yours).takeLast(UNDO_STEPS)
            if (isHeld) gestureStart = yours
        }
        draft = from.moved(ear, band, gain, movesBoth)
    }

    Page(
        stringResource(R.string.hear_id), modifier, onBack = onBack,
        actions = {
            BarButton(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.undo), {
                past.lastOrNull()?.let {
                    past = past.dropLast(1)
                    send(it)
                }
            }, enabled = canEdit && past.isNotEmpty())
        },
    ) {
        val name = stringResource(R.string.hear_id)
        val about = stringResource(if (isGenre) R.string.hear_id_genre else if (isOn) R.string.hear_id_shapes else R.string.hear_id_saved)
        Rows {
            switch(name, isOn, about, Icons.Rounded.Hearing, enabled = isConnected && (isOn || !isGenre)) {
                flush()
                onSwitch(it)
            }
        }
        if (status.isHearIdRefused) Note(stringResource(R.string.hear_id_refused), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Segments(
            listOf(Choice(stringResource(R.string.hear_id_original)), Choice(stringResource(R.string.hear_id_yours))),
            if (isGenre) -1 else if (profile.isYours) 1 else 0,
            {
                flush()
                if ((it == 1) != profile.isYours) onCurves(if (it == 1) yours else null)
            },
            Modifier.padding(vertical = 12.dp), enabled = { canEdit },
        )
        val art by rememberEarbudArt(finish)
        val shown = if (profile.isYours) yours else profile.original
        val scheme = MaterialTheme.colorScheme
        EarCards(
            shown, art, canEdit && profile.isYours, Modifier.alpha(if (isConnected && isOn) 1f else .5f),
            onHold = {
                isHeld = it
                if (!it) gestureStart = null
            },
            onBand = ::change,
        )
        if (profile.isYours) {
            val both = stringResource(R.string.hear_id_both)
            Rows(Modifier.padding(top = 12.dp)) { switch(both, movesBoth, enabled = canEdit) { movesBoth = it } }
        } else if (!isGenre) Text(
            stringResource(R.string.hear_id_original_about), style = SMALL, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 14.dp),
        )
        if (!isGenre) {
            val test = stringResource(R.string.hear_test)
            val testAbout = stringResource(R.string.hear_test_row)
            Rows(Modifier.padding(top = 12.dp)) {
                link(test, testAbout, Icons.Rounded.GraphicEq, enabled = isConnected) {
                    flush()
                    onTest()
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (profile.isYours) WideBtn(
                stringResource(R.string.hear_id_over),
                {
                    past = (past + yours).takeLast(UNDO_STEPS)
                    send(profile.original)
                },
                ButtonKind.NEUTRAL, Icons.Rounded.RestartAlt, enabled = canEdit && yours != profile.original,
            )
            WideBtn(stringResource(R.string.hear_id_copy), { isCopying = true }, ButtonKind.TONAL, Icons.Rounded.ContentCopy)
        }
        if (isCopying) CopySheet(hearIdText(status, profile.copy(yours = yours), modelName), onCopy) { isCopying = false }
    }
}

/** The curve of each ear on a color of its own. */
@Composable
internal fun EarCards(
    curves: EarCurves, art: EarbudArt?, editable: Boolean, modifier: Modifier = Modifier,
    onHold: (Boolean) -> Unit = {}, onBand: (ear: Int, band: Int, gain: Int) -> Unit = { _, _, _ -> },
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (ear in 0..1) {
            val (paper, ink) = earColors(ear)
            EarCard(ear, curves.ear(ear), art, editable, paper, ink, onHold) { band, gain -> onBand(ear, band, gain) }
        }
    }
}

/** The background of an ear and what is drawn on it. */
@Composable
internal fun earColors(ear: Int): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return when {
        ear == 0 -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        scheme.background.luminance() < .5f -> Color(0xFF5E2A10) to Color(0xFFFFD9C7)
        else -> Color(0xFFFFD9C7) to Color(0xFF76330F)
    }
}

@Composable
private fun EarCard(
    ear: Int, gains: List<Int>, art: EarbudArt?, editable: Boolean, paper: Color, ink: Color,
    onHold: (Boolean) -> Unit, onBand: (Int, Int) -> Unit,
) {
    val name = stringResource(if (ear == 0) R.string.hear_id_left else R.string.hear_id_right)
    val labels = CustomEqualizer.SOUNDCORE_LABELS
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(paper).padding(top = 10.dp, bottom = 12.dp)) {
        Row(Modifier.padding(horizontal = 18.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Canvas(Modifier.size(36.dp)) { art?.let { drawBud(if (ear == 0) it.left else it.right, center, size.width / BUD_SIZE, 0f, 1f) } }
            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ink)
        }
        GainCurve(gains, labels, labels.map { "$name, ${stringResource(R.string.eq_band, it)}" }, editable, ink, paper, 138.dp, TENTHS, grab = 30.dp, onHold, onBand)
    }
}

@Composable
internal fun Note(text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text, style = SMALL, color = scheme.onErrorContainer,
        modifier = modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(scheme.errorContainer).padding(horizontal = 18.dp, vertical = 14.dp),
    )
}

/** Both versions of the profile as text, for a message to somebody else. */
@Composable
fun hearIdText(status: SoundcoreStatus, profile: HearIdProfile, modelName: String): String {
    val original = stringResource(R.string.hear_id_original)
    val yours = stringResource(R.string.hear_id_yours)
    val ears = listOf(stringResource(R.string.hear_id_left), stringResource(R.string.hear_id_right))
    val inUse = when {
        !status.isHearIdOn -> stringResource(R.string.nc_off)
        status.hearIdState == HearIdState.GENRE -> stringResource(R.string.hear_id_genre_name)
        profile.isYours -> yours
        else -> original
    }
    return buildString {
        append(stringResource(R.string.hear_id_text, modelName, inUse)).append('\n')
        for ((version, curves) in listOf(original to profile.original, yours to profile.yours)) {
            for (ear in 0..1) append("\n$version, ${ears[ear]}:\n${hearIdNumbers(curves.ear(ear))}")
        }
    }
}

@Composable
private fun CopySheet(text: String, onCopy: (String) -> Unit, onClose: () -> Unit) {
    BudzySheet(
        onClose, stringResource(R.string.hear_id_copy_title), stringResource(R.string.hear_id_copy_about),
        buttons = { sheet ->
            WideBtn(stringResource(R.string.close), { sheet.close() }, ButtonKind.NEUTRAL)
            WideBtn(stringResource(R.string.hear_id_copy_now), { sheet.close { onCopy(text) } })
        },
    ) {
        SelectionContainer {
            Text(
                text, style = SMALL, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(cardColor).padding(18.dp),
            )
        }
    }
}
