@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.benegedeniz.budsdynamiceq.ui.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.ui.home.springClickable
import kotlin.math.roundToInt

// ---- Buttons ----

enum class ButtonKind { FILLED, TONAL, NEUTRAL, TEXT, DANGER }

@Composable
fun Btn(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.FILLED,
    icon: ImageVector? = null,
    small: Boolean = false,
    enabled: Boolean = true,
    contentColor: Color = Color.Unspecified,
) {
    val scheme = MaterialTheme.colorScheme
    val (container, content) = when (kind) {
        ButtonKind.FILLED -> scheme.primary to scheme.onPrimary
        ButtonKind.TONAL -> scheme.secondaryContainer to scheme.onSecondaryContainer
        ButtonKind.NEUTRAL -> scheme.surfaceContainerHighest to scheme.onSurface
        ButtonKind.TEXT -> Color.Transparent to scheme.primary
        ButtonKind.DANGER -> scheme.errorContainer to scheme.onErrorContainer
    }
    Button(
        onClick, shapes = ButtonDefaults.shapes(), enabled = enabled,
        modifier = modifier.heightIn(min = if (small) 48.dp else 56.dp),
        colors = ButtonDefaults.buttonColors(container, if (contentColor == Color.Unspecified) content else contentColor, scheme.surfaceContainerHighest, scheme.onSurfaceVariant),
        contentPadding = PaddingValues(horizontal = if (kind == ButtonKind.TEXT) 16.dp else if (small) 20.dp else 18.dp, vertical = 8.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = 8.dp).size(22.dp))
        Text(
            label, maxLines = 1, textAlign = TextAlign.Center, softWrap = false,
            style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 0.sp),
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = if (small) 15.sp else 16.sp, stepSize = 1.sp),
        )
    }
}

/** Fills the rest of a button row. */
@Composable
fun RowScope.WideBtn(label: String, onClick: () -> Unit, kind: ButtonKind = ButtonKind.FILLED, icon: ImageVector? = null, enabled: Boolean = true) =
    Btn(label, onClick, Modifier.weight(1f), kind, icon, enabled = enabled)

// ---- Rows ----

private val ROW_CORNER = 26.dp

private fun groupShape(index: Int, last: Int, outer: Dp = ROW_CORNER, inner: Dp = 8.dp): RoundedCornerShape {
    val top = if (index == 0) outer else inner
    val bottom = if (index == last) outer else inner
    return RoundedCornerShape(top, top, bottom, bottom)
}

/** Collects the rows of one group, so each can take the corners of its place in it. */
class RowsScope internal constructor() {
    internal val rows = mutableListOf<@Composable (RoundedCornerShape) -> Unit>()
    fun item(content: @Composable (RoundedCornerShape) -> Unit) {
        rows += content
    }

    /** A row that opens something. */
    fun link(title: String, detail: String? = null, icon: ImageVector? = null, end: ImageVector? = Icons.AutoMirrored.Rounded.KeyboardArrowRight, lead: (@Composable () -> Unit)? = null, enabled: Boolean = true, onClick: () -> Unit) = item { shape ->
        RowFrame(shape, Modifier.springPress(enabled, onClick)) {
            RowText(title, detail, icon, lead, enabled)
            if (end != null) Icon(end, null, tint = LocalContentColor.current.copy(alpha = if (enabled) 1f else .5f))
        }
    }

    fun info(title: String, detail: String? = null, icon: ImageVector? = null) = item { shape ->
        RowFrame(shape, Modifier.semantics(mergeDescendants = true) {}) { RowText(title, detail, icon) }
    }

    fun switch(title: String, checked: Boolean, detail: String? = null, icon: ImageVector? = null, lead: (@Composable () -> Unit)? = null, enabled: Boolean = true, onChange: (Boolean) -> Unit) = item { shape ->
        val haptics = LocalHapticFeedback.current
        RowFrame(
            shape,
            Modifier.toggleable(checked, enabled = enabled, role = Role.Switch) {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onChange(it)
            },
        ) {
            RowText(title, detail, icon, lead, enabled)
            BudzySwitch(checked, null, enabled)
        }
    }

    /** Opens a page about a setting; the switch at the end works without opening it. */
    fun linkSwitch(title: String, checked: Boolean, detail: String?, icon: ImageVector?, enabled: Boolean, onChange: (Boolean) -> Unit, onClick: () -> Unit) = item { shape ->
        RowFrame(shape, Modifier.springPress(true, onClick)) {
            RowText(title, detail, icon)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
            BudzySwitch(checked, onChange, enabled, Modifier.semantics { contentDescription = title })
        }
    }

    fun radio(title: String, selected: Boolean, detail: String? = null, lead: (@Composable () -> Unit)? = null, onClick: () -> Unit) = item { shape ->
        val scheme = MaterialTheme.colorScheme
        val haptics = LocalHapticFeedback.current
        val container by animateColorAsState(if (selected) scheme.primaryContainer else cardColor, MaterialTheme.motionScheme.fastEffectsSpec(), label = "row")
        RowFrame(
            shape,
            Modifier.selectable(selected, role = Role.RadioButton) {
                if (!selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            },
            container, if (selected) scheme.onPrimaryContainer else scheme.onSurface,
        ) {
            RowText(title, detail, null, lead)
            RadioMark(selected)
        }
    }
}

@Composable
fun Rows(modifier: Modifier = Modifier, build: RowsScope.() -> Unit) {
    val scope = RowsScope().apply(build)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        scope.rows.forEachIndexed { i, row -> row(groupShape(i, scope.rows.lastIndex)) }
    }
}

/** One row of a long lazy list, with the corners of its place in it. */
@Composable
fun PlacedRow(index: Int, last: Int, build: RowsScope.() -> Unit) {
    RowsScope().apply(build).rows.forEach { it(groupShape(index, last)) }
}

private fun Modifier.springPress(enabled: Boolean, onClick: () -> Unit) = this.then(Modifier.springClickable(0.dp, 0.dp, .985f, enabled, onClick = onClick))

@Composable
fun RowFrame(shape: RoundedCornerShape, modifier: Modifier = Modifier, container: Color = cardColor, content: Color = MaterialTheme.colorScheme.onSurface, body: @Composable RowScope.() -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides content) {
        Row(
            Modifier.fillMaxWidth().clip(shape).background(container).then(modifier).heightIn(min = 72.dp).padding(start = 18.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), content = body,
        )
    }
}

@Composable
fun RowScope.RowText(title: String, detail: String?, icon: ImageVector? = null, lead: (@Composable () -> Unit)? = null, enabled: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    val dim = Modifier.graphicsLayer { alpha = if (enabled) 1f else .5f }
    if (icon != null) Icon(icon, null, dim, tint = scheme.primary)
    if (lead != null) Box(dim) { lead() }
    Column(Modifier.weight(1f).then(dim)) {
        Text(title, style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 21.sp, letterSpacing = 0.sp), fontWeight = FontWeight.SemiBold, color = LocalContentColor.current)
        if (!detail.isNullOrEmpty()) {
            val plain = LocalContentColor.current == scheme.onSurface
            Text(detail, style = SMALL, color = if (plain) scheme.onSurfaceVariant else LocalContentColor.current, modifier = Modifier.padding(top = 1.dp))
        }
    }
}

val SMALL: TextStyle
    @Composable get() = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 18.sp, letterSpacing = 0.sp)

@Composable
fun BudzySwitch(checked: Boolean, onChange: ((Boolean) -> Unit)?, enabled: Boolean = true, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    Switch(
        checked, enabled = enabled, modifier = modifier,
        onCheckedChange = onChange?.let { change ->
            {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                change(it)
            }
        },
        thumbContent = if (checked) {
            { Icon(Icons.Rounded.Check, null, Modifier.size(SwitchDefaults.IconSize)) }
        } else null,
    )
}

/** A ring that fills into a rounded square with a tick. */
@Composable
private fun RadioMark(selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val on by animateFloatAsState(if (selected) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "radio")
    val corner = RoundedCornerShape((12f - 3f * on).dp)
    Box(
        Modifier.size(24.dp).clip(corner).background(if (selected) scheme.primary else scheme.outline).padding((2f * (1f - on)).coerceAtLeast(0f).dp).clip(corner)
            .background(if (selected) scheme.primary else cardColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Check, null, Modifier.size(18.dp).graphicsLayer { alpha = on.coerceIn(0f, 1f); scaleX = .6f + .4f * on; scaleY = scaleX }, tint = scheme.onPrimary)
    }
}

// ---- Cards ----

@Composable
fun Card(modifier: Modifier = Modifier, container: Color = cardColor, content: Color = MaterialTheme.colorScheme.onSurface, padding: Dp = 20.dp, onClick: (() -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides content) {
        Column(
            modifier.fillMaxWidth()
                .then(if (onClick != null) Modifier.springClickable(28.dp, onClick = onClick) else Modifier.clip(RoundedCornerShape(28.dp)))
                .background(container).padding(padding),
            content = body,
        )
    }
}

@Composable
fun CardTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 24.sp), fontWeight = FontWeight.Bold, color = LocalContentColor.current, modifier = modifier)

@Composable
fun CardText(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 21.sp, letterSpacing = 0.sp), color = LocalContentColor.current, modifier = modifier.padding(top = 6.dp))

@Composable
fun NoticeCard(title: String, text: String, isError: Boolean = true, modifier: Modifier = Modifier, extra: @Composable ColumnScope.() -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    Card(modifier, if (isError) scheme.errorContainer else scheme.tertiaryContainer, if (isError) scheme.onErrorContainer else scheme.onTertiaryContainer) {
        CardTitle(title)
        CardText(text)
        extra()
    }
}

// ---- Choices ----

class Choice(val label: String, val icon: ImageVector? = null)

/** Connected buttons in one row: the chosen one rounds off and takes room from its neighbours. */
@Composable
fun Segments(choices: List<Choice>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, enabled: (Int) -> Boolean = { true }) {
    val tall = choices.any { it.icon != null }
    val spring = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    fun rest(i: Int) = .55f + choices[i].label.length.coerceIn(3, 13) * .05f + if (i == selected) .3f else 0f
    val weights = remember(choices.size) { List(choices.size) { Animatable(rest(it)) } }
    val scale = LocalDensity.current.fontScale
    Layout(
        modifier = modifier.fillMaxWidth().height(if (tall) (46 + 28 * scale).dp else (32 + 24 * scale).dp).selectableGroup(),
        content = {
            choices.forEachIndexed { i, choice ->
                val source = remember { MutableInteractionSource() }
                val pressed by source.collectIsPressedAsState()
                val target = rest(i) + if (pressed) .15f else 0f
                LaunchedEffect(target) { weights[i].animateTo(target, spring) }
                ChoiceCell(choice, i == selected, enabled(i), source, if (tall) 38.dp else 28.dp, 14.dp) { onSelect(i) }
            }
        },
    ) { measurables, constraints ->
        val gap = 4.dp.roundToPx()
        val room = constraints.maxWidth - gap * (measurables.size - 1)
        val total = weights.sumOf { it.value.toDouble() }
        val placeables = measurables.mapIndexed { i, m -> m.measure(Constraints.fixed((room * weights[i].value / total).roundToInt().coerceAtLeast(0), constraints.maxHeight)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            var x = 0
            placeables.forEach {
                it.placeRelative(x, 0)
                x += it.width + gap
            }
        }
    }
}

@Composable
private fun ChoiceCell(choice: Choice, isSelected: Boolean, enabled: Boolean, source: MutableInteractionSource, on: Dp, off: Dp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val container by animateColorAsState(if (isSelected) scheme.primary else cardColor, effects, label = "container")
    val content by animateColorAsState(if (isSelected) scheme.onPrimary else scheme.onSurface, effects, label = "content")
    val corner by animateDpAsState(if (isSelected) on else off, MaterialTheme.motionScheme.fastSpatialSpec(), label = "corner")
    Column(
        modifier
            .graphicsLayer {
                shape = RoundedCornerShape(corner.coerceAtLeast(6.dp))
                clip = true
                alpha = if (enabled) 1f else .5f
            }
            .drawBehind { drawRect(container) }
            .selectable(isSelected, source, ripple(), enabled = enabled, role = Role.RadioButton) {
                if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        choice.icon?.let { Icon(it, null, Modifier.size(24.dp), tint = content) }
        Text(
            choice.label, color = content, textAlign = TextAlign.Center, maxLines = if (choice.icon == null) 2 else 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.sp, lineHeight = 17.sp), fontWeight = FontWeight.Bold,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.sp, stepSize = 1.sp),
        )
    }
}

/** Presets as a grid of three columns that share one look with [Segments]. */
@Composable
fun ChoiceGrid(choices: List<Choice>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, columns: Int = 3, enabled: Boolean = true) {
    val height = (36 + 24 * LocalDensity.current.fontScale).dp
    Column(modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        choices.indices.chunked(columns).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                line.forEach { i ->
                    ChoiceCell(choices[i], i == selected, enabled, remember { MutableInteractionSource() }, 30.dp, 14.dp, Modifier.weight(1f).height(height)) { onSelect(i) }
                }
            }
        }
    }
}

@Composable
fun Chip(label: String, selected: Boolean = false, icon: ImageVector? = null, container: Color = Color.Unspecified, onClick: (() -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    val base = LocalContentColor.current
    val corner by animateDpAsState(if (selected) 24.dp else 16.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "chip")
    val fill by animateColorAsState(if (selected) scheme.primary else if (container != Color.Unspecified) container else base.copy(alpha = .11f), MaterialTheme.motionScheme.fastEffectsSpec(), label = "chip")
    val ink = if (selected) scheme.onPrimary else base
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier.clip(RoundedCornerShape(corner.coerceAtLeast(4.dp))).background(fill)
            .then(
                if (onClick != null) Modifier.toggleable(selected, role = Role.Button) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onClick()
                } else Modifier
            )
            .heightIn(min = if (onClick != null) 48.dp else 36.dp).padding(horizontal = if (onClick != null) 16.dp else 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = ink)
        Text(label, style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.sp), fontWeight = FontWeight.SemiBold, color = ink)
    }
}

/** What runs, in order: joined chips read left to right. Waits are quieter than actions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowChips(steps: List<Pair<String, Boolean>>, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    FlowRow(modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        steps.forEachIndexed { i, (label, isWait) ->
            val start = if (i == 0) 16.dp else 6.dp
            val end = if (i == steps.lastIndex) 16.dp else 6.dp
            Text(
                label, style = SMALL, fontWeight = if (isWait) FontWeight.Normal else FontWeight.SemiBold,
                color = if (isWait) scheme.onSurfaceVariant else scheme.onSurface,
                modifier = Modifier.background(scheme.surfaceContainerHigh, RoundedCornerShape(start, end, end, start)).padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
    }
}

// ---- Fields ----

@Composable
fun SearchField(query: String, onQuery: (String) -> Unit, hint: String, modifier: Modifier = Modifier, autoFocus: Boolean = false, onClose: (() -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    if (autoFocus) LaunchedEffect(Unit) { requester.requestFocus() }
    BasicTextField(
        query, onQuery, singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface, fontSize = 17.sp, letterSpacing = 0.sp),
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        modifier = modifier.fillMaxWidth().focusRequester(requester).onFocusChanged { focused = it.isFocused }.semantics { contentDescription = hint },
    ) { field ->
        val ring by animateDpAsState(if (focused) 3.dp else 0.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "ring")
        Row(
            Modifier.clip(CircleShape).background(if (focused) scheme.primary else cardColor).padding(ring.coerceAtLeast(0.dp)).clip(CircleShape).background(cardColor)
                .heightIn(min = 56.dp).padding(start = 20.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = scheme.onSurface)
            Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                if (query.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, letterSpacing = 0.sp), color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clearAndSetSemantics {})
                field()
            }
            if (query.isNotEmpty()) BarButton(Icons.Rounded.Close, stringResource(R.string.clear_search), { onQuery("") })
            else if (onClose != null) BarButton(Icons.Rounded.Close, stringResource(R.string.close), onClose)
        }
    }
}

@Composable
fun NameField(value: String, onValue: (String) -> Unit, modifier: Modifier = Modifier, label: String? = null, hint: String = "", helper: (@Composable () -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label != null) Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurface, modifier = Modifier.padding(start = 6.dp).clearAndSetSemantics {})
        BasicTextField(
            value, onValue, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface, fontSize = 17.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label ?: hint },
        ) { field ->
            Box(Modifier.background(cardColor, RoundedCornerShape(18.dp)).heightIn(min = 56.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, letterSpacing = 0.sp), color = scheme.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics {})
                field()
            }
        }
        helper?.invoke()
    }
}

/** Thick track, thin handle. With [centered] the fill starts from the middle. */
@Composable
fun BudzySlider(
    value: Float, onValue: (Float) -> Unit, range: ClosedFloatingPointRange<Float>, label: String, modifier: Modifier = Modifier,
    steps: Int = 0, centered: Boolean = false, onDone: () -> Unit = {}, enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = SliderDefaults.colors(inactiveTrackColor = scheme.surfaceContainerHighest, activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent)
    val state = remember(steps, range) { SliderState(value, steps, range) }
    state.value = value
    Slider(
        state, onValue, modifier.fillMaxWidth().height(52.dp).semantics { contentDescription = label }, enabled = enabled,
        onValueChangeFinished = onDone, colors = colors,
        thumb = { SliderDefaults.Thumb(remember { MutableInteractionSource() }, colors = colors, enabled = enabled, thumbSize = androidx.compose.ui.unit.DpSize(4.dp, 52.dp)) },
        track = { state ->
            if (centered) SliderDefaults.CenteredTrack(state, Modifier.height(36.dp), enabled, trackCornerSize = 14.dp, colors = colors, drawStopIndicator = null)
            else SliderDefaults.Track(state, 14.dp, Modifier.height(36.dp), enabled, colors = colors, drawStopIndicator = null)
        },
    )
}

/** Page dots; the current one stretches. */
@Composable
fun StepDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val label = "${current + 1} / $count"
    Row(modifier.fillMaxWidth().semantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == current) 36.dp else 12.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "dot")
            Box(Modifier.width(width.coerceAtLeast(8.dp)).height(12.dp).clip(CircleShape).background(if (i == current) scheme.primary else scheme.outlineVariant))
        }
    }
}
