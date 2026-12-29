package com.benegedeniz.budsdynamiceq.ui.wearstate

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.data.model.GestureAction
import com.benegedeniz.budsdynamiceq.data.model.WearStateAction
import com.benegedeniz.budsdynamiceq.data.model.WearStateTrigger
import com.benegedeniz.budsdynamiceq.ui.flow.Step
import com.benegedeniz.budsdynamiceq.ui.flow.StepEditor
import com.benegedeniz.budsdynamiceq.ui.flow.chips
import com.benegedeniz.budsdynamiceq.ui.kit.BarButton
import com.benegedeniz.budsdynamiceq.ui.kit.BudzySwitch
import com.benegedeniz.budsdynamiceq.ui.kit.Card
import com.benegedeniz.budsdynamiceq.ui.kit.CardTitle
import com.benegedeniz.budsdynamiceq.ui.kit.EarbudStage
import com.benegedeniz.budsdynamiceq.ui.kit.FlowChips
import com.benegedeniz.budsdynamiceq.ui.kit.FullScreen
import com.benegedeniz.budsdynamiceq.ui.kit.Lead
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.SubHead
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn

@Composable
fun WearStateScreen(viewModel: WearStateViewModel, model: BudsModel, finish: BudsFinish?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler { onBack() }
    val state by viewModel.uiState.collectAsState()
    var editing by remember { mutableStateOf<WearStateAction?>(null) }
    WearContent(state.actions, model, finish, { editing = it }, viewModel::toggleAction, onBack, modifier)
    editing?.let { action ->
        FullScreen({ editing = null }) {
            WearEditor(action, model, finish, onClose = { editing = null }) {
                viewModel.saveAction(it)
                editing = null
            }
        }
    }
}

@Composable
private fun WearStateAction.title() = when (id) {
    "default_removed", "default_wearing" -> stringResource(trigger.displayNameRes)
    else -> name.ifBlank { stringResource(trigger.displayNameRes) }
}

@Composable
fun WearContent(actions: List<WearStateAction>, model: BudsModel, finish: BudsFinish?, onEdit: (WearStateAction) -> Unit, onToggle: (WearStateAction, Boolean) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Page(stringResource(R.string.wear_state_actions), modifier, onBack = onBack) {
        Lead(stringResource(R.string.wear_lead))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            actions.forEach { action ->
                val title = action.title()
                val isOneOut = action.trigger == WearStateTrigger.EARBUD_REMOVED
                Card(padding = 0.dp) {
                    Box(Modifier.background(if (isOneOut) scheme.tertiaryContainer else scheme.primaryContainer)) {
                        EarbudStage(finish, null, Color.Transparent, 150.dp, scale = .74f, right = if (isOneOut) .28f else 1f)
                    }
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CardTitle(title, Modifier.weight(1f))
                        BarButton(Icons.Rounded.Edit, stringResource(R.string.edit_named, title), { onEdit(action) })
                        BudzySwitch(action.enabled, { onToggle(action, it) }, modifier = Modifier.semantics { contentDescription = title })
                    }
                    FlowChips(action.actions.chips(model), Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 18.dp).graphicsLayer { alpha = if (action.enabled) 1f else .5f })
                }
            }
        }
    }
}

@Composable
fun WearEditor(action: WearStateAction, model: BudsModel, finish: BudsFinish?, onClose: () -> Unit, onSave: (WearStateAction) -> Unit) {
    var steps by remember { mutableStateOf(action.actions.map { Step(it) }) }
    val isOneOut = action.trigger == WearStateTrigger.EARBUD_REMOVED
    val scroll = rememberScrollState()
    Page(
        action.title(), onClose = onClose, scroll = scroll,
        foot = { WideBtn(stringResource(R.string.save), { onSave(action.copy(actions = steps.map { it.action })) }, enabled = steps.isNotEmpty()) },
    ) {
        EarbudStage(finish, null, Color.Transparent, 170.dp, scale = .85f, right = if (isOneOut) .28f else 1f)
        SubHead(stringResource(R.string.step_what), Modifier.padding(top = 0.dp))
        // The fit test needs both earbuds in, and here it may sit among other steps.
        StepEditor(steps, { steps = it }, model, scroll, fitTestAlone = false, forbidden = if (isOneOut) listOf(GestureAction.FIT_TEST) else emptyList(), canInsist = true)
    }
}
