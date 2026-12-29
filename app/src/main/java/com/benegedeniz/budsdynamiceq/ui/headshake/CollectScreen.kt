@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.headshake

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import com.benegedeniz.budsdynamiceq.di.ServiceLocator
import com.benegedeniz.budsdynamiceq.gesture.QuaternionSample
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.kit.BarButton
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.Head3D
import com.benegedeniz.budsdynamiceq.ui.kit.HeadPose
import com.benegedeniz.budsdynamiceq.ui.kit.IconBlob
import com.benegedeniz.budsdynamiceq.ui.kit.Lead
import com.benegedeniz.budsdynamiceq.ui.kit.MorphShape
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.rememberClock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.sin

/** [yaw], [pitch] and [roll] are how the drawn head, which faces the wearer, shows the pose. */
internal enum class Pose(val title: Int, val yaw: Float, val pitch: Float, val roll: Float) {
    CENTER(R.string.collect_ahead, 0f, 0f, 0f),
    RIGHT(R.string.collect_look_right, -.85f, 0f, 0f),
    LEFT(R.string.collect_look_left, .85f, 0f, 0f),
    UP(R.string.collect_up, 0f, -.5f, 0f),
    DOWN(R.string.collect_down, 0f, .5f, 0f),
    CLOCKWISE(R.string.collect_tilt, 0f, 0f, .5f),
}

internal const val POSES = 12

@Composable
fun CollectScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val buds = remember { ServiceLocator.provideBudsController(context) }
    val model by buds.effectiveModel.collectAsState()
    val isConnected by buds.isConnected.collectAsState()
    val left by buds.placementL.collectAsState()
    val right by buds.placementR.collectAsState()
    var index by remember { mutableIntStateOf(0) }
    var isRecording by remember { mutableStateOf(false) }
    val data = remember { mutableStateMapOf<String, List<QuaternionSample>>() }
    val samples = remember { mutableStateListOf<QuaternionSample>() }

    LaunchedEffect(isRecording) { if (isRecording) buds.rawSpatialDataFlow.collect { samples.add(it) } }
    DisposableEffect(Unit) {
        buds.startSpatialSensor("sensor_debug")
        onDispose { buds.stopSpatialSensor("sensor_debug") }
    }

    val isLeft = index < POSES / 2
    // Names the developer's tools read, so they stay as they are.
    val key = (if (isLeft) "LEFT_" else "RIGHT_") + Pose.entries[index % Pose.entries.size].name
    val away = setOf(PlacementState.DISCONNECTED, PlacementState.CASE, PlacementState.CLOSED_CASE)
    val worn = if (isLeft) left else right
    val other = if (isLeft) right else left
    CollectContent(
        index, isRecording, if (isRecording) samples.size else data[key]?.size ?: 0,
        canRecord = isConnected && worn == PlacementState.WEARING && other in away, onClose = onClose,
        onStart = {
            samples.clear()
            isRecording = true
        },
        onStop = {
            isRecording = false
            data[key] = samples.toList()
        },
        onNext = { index++ }, onPrevious = { index-- }, onShare = { share(context, model, data) },
    )
}

@Composable
fun CollectContent(
    index: Int, isRecording: Boolean, samples: Int, canRecord: Boolean, onClose: () -> Unit,
    onStart: () -> Unit, onStop: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit, onShare: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val title = stringResource(R.string.collect_title)
    if (index >= POSES) return Page(title, onClose = onClose, foot = { WideBtn(stringResource(R.string.collect_share), onShare) }) {
        Box(Modifier.fillMaxWidth().padding(top = 60.dp, bottom = 16.dp), Alignment.Center) { IconBlob(RadialShape.Cookie9, 190.dp, scheme.primary, Icons.Rounded.Check, scheme.onPrimary) }
        Status(stringResource(R.string.collect_done), stringResource(R.string.collect_done_text), size = 34)
    }
    val pose = Pose.entries[index % Pose.entries.size]
    val isMoving = pose == Pose.CLOCKWISE
    Page(
        title, onClose = onClose,
        actions = { if (index > 0 && !isRecording) BarButton(Icons.Rounded.SkipPrevious, stringResource(R.string.collect_previous), onPrevious) },
        foot = {
            when {
                isRecording -> WideBtn(stringResource(R.string.gest_stop), onStop, ButtonKind.DANGER)
                samples > 0 -> {
                    WideBtn(stringResource(R.string.gest_again), onStart, ButtonKind.NEUTRAL, enabled = canRecord)
                    WideBtn(stringResource(R.string.collect_next), onNext)
                }
                else -> WideBtn(stringResource(R.string.collect_start), onStart, enabled = canRecord)
            }
        },
    ) {
        Lead(stringResource(if (index < POSES / 2) R.string.collect_left else R.string.collect_right, index + 1, POSES))
        val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
        val yaw by animateFloatAsState(pose.yaw, spec, label = "yaw")
        val pitch by animateFloatAsState(pose.pitch, spec, label = "pitch")
        val roll by animateFloatAsState(pose.roll, spec, label = "roll")
        val clock by rememberClock(isMoving)
        Box(Modifier.fillMaxWidth().height(280.dp), Alignment.Center) {
            MorphShape(if (isRecording) RadialShape.Burst else RadialShape.Cookie12, if (isRecording) scheme.primaryContainer else scheme.surfaceContainerHighest, Modifier.size(280.dp))
            Head3D(Modifier.offset(y = (-8).dp).size(230.dp)) { HeadPose.of(yaw, pitch, if (isMoving && clock > 0f) roll * (.5f - .5f * sin(clock * 2.4f + 1.57f)) else roll) }
        }
        Status(
            stringResource(pose.title),
            when {
                isRecording -> stringResource(if (isMoving) R.string.collect_recording_move else R.string.collect_recording, samples)
                samples > 0 -> stringResource(R.string.collect_has, samples)
                else -> stringResource(if (isMoving) R.string.collect_repeat else R.string.collect_hold)
            },
            size = 34,
        )
    }
}

private fun share(context: Context, model: BudsModel, data: Map<String, List<QuaternionSample>>) {
    val poses = JSONObject()
    data.forEach { (pose, samples) ->
        val list = JSONArray()
        samples.forEach { s -> list.put(JSONArray().put(s.timestampMs).put(s.w.toDouble()).put(s.x.toDouble()).put(s.y.toDouble()).put(s.z.toDouble())) }
        poses.put(pose, list)
    }
    val file = File(context.cacheDir, "sensor_debug_${model.name}.json")
    file.writeText(JSONObject().put("model", model.name).put("phases", poses).toString(2))
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(context, "${context.packageName}.provider", file))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, null))
}
