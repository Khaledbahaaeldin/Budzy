@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.setup

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand
import com.benegedeniz.budsdynamiceq.ui.connect.shortName
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.home.SpringVisibility
import com.benegedeniz.budsdynamiceq.ui.kit.Btn
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.Card
import com.benegedeniz.budsdynamiceq.ui.kit.CardText
import com.benegedeniz.budsdynamiceq.ui.kit.CardTitle
import com.benegedeniz.budsdynamiceq.ui.kit.Chip
import com.benegedeniz.budsdynamiceq.ui.kit.IconBlob
import com.benegedeniz.budsdynamiceq.ui.kit.Lead
import com.benegedeniz.budsdynamiceq.ui.kit.MODELS_IN_ORDER
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.SubHead
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.cardColor
import com.benegedeniz.budsdynamiceq.ui.kit.display
import com.benegedeniz.budsdynamiceq.util.PermissionManager
import kotlinx.coroutines.delay

/** Asked together, but only the Bluetooth ones decide the tick: status notifications are a bonus. */
private val ASKED = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.POST_NOTIFICATIONS)
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
    else -> arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN)
}

private fun hasBluetooth(context: Context) = ASKED.take(2).all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

@Composable
fun SetupScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var bluetooth by remember { mutableStateOf(hasBluetooth(context)) }
    var access by remember { mutableStateOf(PermissionManager.hasNotificationAccess(context)) }
    LifecycleResumeEffect(context) {
        bluetooth = hasBluetooth(context)
        access = PermissionManager.hasNotificationAccess(context)
        onPauseOrDispose {}
    }
    // Access can be recorded a moment after returning from Settings, so keep looking while this is open.
    LaunchedEffect(access) {
        while (!access) {
            delay(700)
            access = PermissionManager.hasNotificationAccess(context)
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        bluetooth = hasBluetooth(context)
        // Android stops showing its question after two refusals; its settings page is then the only way.
        if (!bluetooth && activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, ASKED[0])) openAppSettings(activity)
    }
    SetupContent(bluetooth, access, { ask.launch(ASKED) }, { PermissionManager.openNotificationAccess(context) }, onDone)
}

private fun openAppSettings(activity: Activity) = activity.startActivity(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null)),
)

@Composable
fun SetupContent(bluetooth: Boolean, access: Boolean, onBluetooth: () -> Unit, onAccess: () -> Unit, onDone: () -> Unit) {
    Page(
        null,
        foot = {
            if (bluetooth && access) WideBtn(stringResource(R.string.choose_earbuds), onDone)
            else WideBtn(stringResource(R.string.continue_anyway), onDone, ButtonKind.NEUTRAL)
        },
    ) {
        Text(
            stringResource(R.string.setup_title), style = display(36), color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 24.dp, bottom = 10.dp).semantics { heading() },
        )
        Lead(stringResource(R.string.setup_lead))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Permission(bluetooth, Icons.Rounded.Bluetooth, stringResource(R.string.setup_bluetooth), stringResource(R.string.setup_bluetooth_text), onBluetooth)
            Permission(access, Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.setup_access), stringResource(R.string.setup_access_text), onAccess)
        }
        SubHead(stringResource(R.string.setup_works_with))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MODELS_IN_ORDER.forEach { Chip(if (it.brand == BudsBrand.SAMSUNG) it.shortName() else stringResource(it.displayNameRes)) }
        }
    }
}

/** Its shape turns into a cookie with a tick the moment Android says yes. */
@Composable
private fun Permission(isAllowed: Boolean, icon: ImageVector, title: String, text: String, onAllow: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    var wasAllowed by remember { mutableStateOf(isAllowed) }
    LaunchedEffect(isAllowed) {
        if (isAllowed && !wasAllowed) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        wasAllowed = isAllowed
    }
    val container by animateColorAsState(if (isAllowed) scheme.primaryContainer else cardColor, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "card")
    Card(container = container, content = if (isAllowed) scheme.onPrimaryContainer else scheme.onSurface) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBlob(
                if (isAllowed) RadialShape.Cookie9 else RadialShape.Circle, 48.dp, if (isAllowed) scheme.primary else scheme.surfaceContainerHighest,
                if (isAllowed) Icons.Rounded.Check else icon, if (isAllowed) scheme.onPrimary else scheme.onSurfaceVariant, iconSize = 24.dp,
            )
            Column(Modifier.weight(1f)) {
                CardTitle(title)
                CardText(text)
                SpringVisibility(!isAllowed) { Btn(stringResource(R.string.setup_allow), onAllow, Modifier.padding(top = 14.dp), small = true) }
            }
        }
    }
}
