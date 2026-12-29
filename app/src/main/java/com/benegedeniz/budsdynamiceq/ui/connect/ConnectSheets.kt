@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.connect

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.kit.BarButton
import com.benegedeniz.budsdynamiceq.ui.kit.Btn
import com.benegedeniz.budsdynamiceq.ui.kit.BudzyDialog
import com.benegedeniz.budsdynamiceq.ui.kit.BudzySheet
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.IconBlob
import com.benegedeniz.budsdynamiceq.ui.kit.MODELS_IN_ORDER
import com.benegedeniz.budsdynamiceq.ui.kit.RowFrame
import com.benegedeniz.budsdynamiceq.ui.kit.RowText
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.cardColor
import com.benegedeniz.budsdynamiceq.ui.kit.picture
import com.benegedeniz.budsdynamiceq.ui.state.BudsUiState
import com.benegedeniz.budsdynamiceq.ui.home.springClickable
import kotlinx.coroutines.launch

@Composable
fun BudsModel.shortName(): String = BudsBrand.shorten(stringResource(displayNameRes))

@Composable
fun ModelPicture(model: BudsModel, width: Int, height: Int) {
    val picture = model.picture
    if (picture != null) {
        Image(painterResource(picture), null, Modifier.size(width.dp, height.dp))
    } else {
        Icon(Icons.Rounded.Headphones, null, Modifier.size(width.dp, height.dp).padding(6.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---- Choose earbuds ----

class PairedBuds(val address: String, val name: String, val model: BudsModel)

@SuppressLint("MissingPermission")
fun BluetoothDevice.asPairedBuds(): PairedBuds {
    val label = try { name } catch (_: SecurityException) { null }
    return PairedBuds(address, label ?: address, BudsModel.fromName(label ?: ""))
}

/** Bluetooth's own switch, followed live so the sheet moves on by itself once it is turned on. */
@Composable
private fun rememberBluetoothOn(onChange: () -> Unit): Boolean {
    val context = LocalContext.current
    val adapter = remember { context.getSystemService(BluetoothManager::class.java)?.adapter }
    var isOn by remember { mutableStateOf(adapter?.isEnabled == true) }
    DisposableEffect(adapter) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                isOn = adapter?.isEnabled == true
                onChange()
            }
        }
        context.registerReceiver(receiver, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return isOn
}

fun openBluetoothSettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}

@Composable
fun DevicesSheet(devices: List<BluetoothDevice>, savedMac: String?, onSelect: (BluetoothDevice) -> Unit, onRefresh: () -> Unit, onForget: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val isOn = rememberBluetoothOn(onRefresh)
    val enable = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { onRefresh() }
    // Other headphones and speakers may be paired too; those that look like Galaxy Buds come first.
    val buds = remember(devices, savedMac) {
        devices.map { it.asPairedBuds() }.sortedWith(compareBy({ it.address != savedMac }, { it.model == BudsModel.UNKNOWN }, { it.name.lowercase() }))
    }
    val saved = buds.firstOrNull { it.address == savedMac }
    val isListed = isOn && buds.isNotEmpty()
    BudzySheet(
        onClose, stringResource(R.string.choose_earbuds), if (isListed) stringResource(R.string.devices_sub) else null,
        end = { RefreshButton(onRefresh) },
        buttons = if (!isListed) null else {
            { sheet -> DevicesFooter(saved, onForget) { sheet.close { openBluetoothSettings(context) } } }
        },
    ) { sheet ->
        DevicesList(
            buds, savedMac, isOn,
            onSelect = { chosen -> devices.firstOrNull { it.address == chosen.address }?.let { sheet.close { onSelect(it) } } },
            onTurnOn = {
                try {
                    enable.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                } catch (_: Exception) {
                    openBluetoothSettings(context)
                }
            },
            onSettings = { openBluetoothSettings(context) },
        )
    }
}

/** Turns once per press, so a refresh that finds nothing new still shows it looked. */
@Composable
internal fun RefreshButton(onRefresh: () -> Unit) {
    val turn = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    BarButton(Icons.Rounded.Refresh, stringResource(R.string.devices_look_again), {
        onRefresh()
        scope.launch { turn.animateTo(turn.targetValue + 360f, spring(.7f, 120f)) }
    }, Modifier.graphicsLayer { rotationZ = turn.value })
}

@Composable
internal fun RowScope.DevicesFooter(saved: PairedBuds?, onForget: () -> Unit, onPair: () -> Unit) {
    // Side by side when both fit, otherwise one under the other.
    FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        if (saved != null) {
            val name = if (saved.model == BudsModel.UNKNOWN) saved.name else saved.model.shortName()
            Btn(stringResource(R.string.devices_forget, name), onForget, kind = ButtonKind.TEXT, contentColor = MaterialTheme.colorScheme.error)
        } else Spacer(Modifier)
        Btn(stringResource(R.string.devices_pair), onPair, kind = ButtonKind.TONAL, small = true)
    }
}

@Composable
internal fun ColumnScope.DevicesList(buds: List<PairedBuds>, savedMac: String?, isBluetoothOn: Boolean, onSelect: (PairedBuds) -> Unit, onTurnOn: () -> Unit, onSettings: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    when {
        !isBluetoothOn -> Empty(
            Icons.Rounded.BluetoothDisabled, RadialShape.Cookie4, scheme.errorContainer, scheme.onErrorContainer,
            stringResource(R.string.bt_off_title), stringResource(R.string.bt_off_text), stringResource(R.string.bt_turn_on), onTurnOn,
        )
        buds.isEmpty() -> Empty(
            Icons.AutoMirrored.Rounded.BluetoothSearching, RadialShape.Bloom, scheme.secondaryContainer, scheme.onSecondaryContainer,
            stringResource(R.string.bt_none_title), stringResource(R.string.bt_none_text), stringResource(R.string.bt_settings), onSettings,
        )
        else -> Rows {
            buds.forEach { pair ->
                val isLast = pair.address == savedMac
                item { shape ->
                    RowFrame(shape, Modifier.springClickable(0.dp, 0.dp, .985f) { onSelect(pair) }) {
                        ModelPicture(pair.model, 69, 45)
                        RowText(pair.name, if (isLast) stringResource(R.string.devices_before) else pair.address)
                        Icon(if (isLast) Icons.Rounded.History else Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = if (isLast) scheme.primary else scheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun Empty(icon: ImageVector, shape: RadialShape, color: Color, ink: Color, title: String, text: String, button: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        IconBlob(shape, 148.dp, color, icon, ink, iconSize = 60.dp)
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = 22.dp))
        Btn(button, onClick, Modifier.fillMaxWidth())
    }
}

// ---- Model ----

@Composable
fun ModelSheet(connected: BudsModel, chosen: BudsModel?, isUnknown: Boolean, onPick: (BudsModel?) -> Unit, onClose: () -> Unit) {
    var choice by remember { mutableStateOf(chosen) }
    BudzySheet(
        onClose, stringResource(if (isUnknown) R.string.model_unknown_title else R.string.model_title),
        if (isUnknown) stringResource(R.string.model_unknown_text) else null,
        buttons = { sheet -> ModelFooter(isUnknown, choice != null) { sheet.close { if (choice != chosen) onPick(choice) } } },
    ) { ModelGrid(connected, choice, isUnknown) { choice = it } }
}

@Composable
internal fun RowScope.ModelFooter(isUnknown: Boolean, isChosen: Boolean, onDone: () -> Unit) =
    WideBtn(stringResource(if (isUnknown) R.string.model_use else R.string.done), onDone, enabled = !isUnknown || isChosen)

@Composable
internal fun ColumnScope.ModelGrid(connected: BudsModel, choice: BudsModel?, isUnknown: Boolean, onChoice: (BudsModel?) -> Unit) {
    Column(Modifier.selectableGroup()) {
        if (!isUnknown) {
            val found = if (connected != BudsModel.UNKNOWN) stringResource(R.string.model_found, stringResource(connected.displayNameRes)) else null
            val auto = stringResource(R.string.model_auto)
            Rows(Modifier.padding(bottom = 12.dp)) { radio(auto, choice == null, found) { onChoice(null) } }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Soundcore pairs always say what they are, so only Galaxy Buds can be picked by hand.
            MODELS_IN_ORDER.filter { it.brand == BudsBrand.SAMSUNG }.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    pair.forEach { ModelCell(it, it == choice, Modifier.weight(1f)) { onChoice(it) } }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ModelCell(model: BudsModel, isChosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.Dp>()
    val corner by animateDpAsState(if (isChosen) 32.dp else 16.dp, spatial, label = "corner")
    val ring by animateDpAsState(if (isChosen) 3.dp else 0.dp, spatial, label = "ring")
    val fill by animateColorAsState(if (isChosen) scheme.primaryContainer else cardColor, MaterialTheme.motionScheme.fastEffectsSpec(), label = "fill")
    val shape = RoundedCornerShape(corner.coerceAtLeast(8.dp))
    Column(
        modifier.clip(shape).background(fill)
            .then(if (ring > 0.dp) Modifier.border(ring, scheme.primary, shape) else Modifier)
            .selectable(isChosen, role = Role.RadioButton) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ModelPicture(model, 112, 73)
        Text(
            model.shortName(), style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.sp), fontWeight = FontWeight.SemiBold,
            color = if (isChosen) scheme.onPrimaryContainer else scheme.onSurface, textAlign = TextAlign.Center,
        )
    }
}

// ---- Menu ----

/** Grouped by what the actions do; forgetting sits apart so it is hard to hit by mistake. */
@Composable
fun EarbudMenu(buds: BudsUiState, isOpen: Boolean, onClose: () -> Unit, onColor: () -> Unit, onModel: () -> Unit, onOther: () -> Unit, onDisconnect: () -> Unit, onForget: () -> Unit) {
    fun pick(action: () -> Unit): () -> Unit = { onClose(); action() }
    DropdownMenu(isOpen, onClose, containerColor = Color.Transparent, tonalElevation = 0.dp, shadowElevation = 0.dp, shape = RoundedCornerShape(22.dp)) {
        EarbudMenuItems(buds, pick(onColor), pick(onModel), pick(onOther), pick(onDisconnect), pick(onForget))
    }
}

@Composable
internal fun EarbudMenuItems(buds: BudsUiState, onColor: () -> Unit, onModel: () -> Unit, onOther: () -> Unit, onDisconnect: () -> Unit, onForget: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.width(270.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MenuGroup(
            listOfNotNull(
                if (buds.hasFinishChoice) MenuItem(R.string.change_color, Icons.Rounded.Palette, onColor) else null,
                // A Soundcore pair says itself what it is.
                if (buds.effectiveModel.brand == BudsBrand.SAMSUNG) MenuItem(R.string.change_model, Icons.Rounded.DevicesOther, onModel) else null,
            )
        )
        MenuGroup(listOf(MenuItem(R.string.other_earbuds, Icons.Rounded.Earbuds, onOther), MenuItem(R.string.disconnect, Icons.Rounded.BluetoothDisabled, onDisconnect)))
        MenuGroup(listOf(MenuItem(R.string.forget_these, Icons.Rounded.Delete, onForget)), scheme.errorContainer, scheme.onErrorContainer)
    }
}

private class MenuItem(val label: Int, val icon: ImageVector, val onClick: () -> Unit)

@Composable
private fun MenuGroup(items: List<MenuItem>, container: Color = MaterialTheme.colorScheme.surfaceContainerLow, ink: Color? = null) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        items.forEachIndexed { i, item ->
            val top = if (i == 0) 22.dp else 6.dp
            val bottom = if (i == items.lastIndex) 22.dp else 6.dp
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(top, top, bottom, bottom)).background(container)
                    .springClickable(0.dp, 0.dp, .98f, onClick = item.onClick).height(56.dp).padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(item.icon, null, tint = ink ?: scheme.primary)
                Text(stringResource(item.label), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, letterSpacing = 0.sp), fontWeight = FontWeight.SemiBold, color = ink ?: scheme.onSurface, maxLines = 1)
            }
        }
    }
}

// ---- Dialogs ----

/** Shown when something that needs earbuds is opened without them; the main button goes to the fix. */
@Composable
fun ConnectFirstDialog(model: BudsModel, reason: String, onConnect: () -> Unit, onClose: () -> Unit) = BudzyDialog(
    onClose, stringResource(R.string.need_title), reason,
    art = { ConnectFirstArt(model) },
) { ConnectFirstButtons(onConnect, onClose) }

@Composable
internal fun ConnectFirstArt(model: BudsModel) = Row(Modifier.alpha(.6f)) { ModelPicture(model.takeIf { it != BudsModel.UNKNOWN } ?: BudsModel.BUDS_2_PRO, 129, 84) }

@Composable
internal fun RowScope.ConnectFirstButtons(onConnect: () -> Unit, onClose: () -> Unit) {
    Btn(stringResource(R.string.not_now), onClose, kind = ButtonKind.TEXT)
    WideBtn(stringResource(R.string.connect), { onClose(); onConnect() })
}

@Composable
fun ExperimentalDialog(model: BudsModel, onTurnOn: () -> Unit, onClose: () -> Unit) = BudzyDialog(
    onClose, stringResource(R.string.experimental_title, model.shortName()), stringResource(R.string.experimental_text),
    art = { ExperimentalArt() },
) {
    Btn(stringResource(R.string.not_now), onClose, kind = ButtonKind.TEXT)
    WideBtn(stringResource(R.string.turn_on), { onClose(); onTurnOn() })
}

@Composable
internal fun ExperimentalArt() {
    val scheme = MaterialTheme.colorScheme
    IconBlob(RadialShape.Burst, 72.dp, scheme.tertiaryContainer, Icons.Rounded.Science, scheme.onTertiaryContainer)
}
