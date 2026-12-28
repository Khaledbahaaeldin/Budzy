@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.home.springClickable
import com.benegedeniz.budsdynamiceq.ui.kit.BudzySwitch
import com.benegedeniz.budsdynamiceq.ui.kit.Chip
import com.benegedeniz.budsdynamiceq.ui.kit.IconBlob
import com.benegedeniz.budsdynamiceq.ui.kit.RowFrame
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.SMALL
import com.benegedeniz.budsdynamiceq.ui.kit.SearchField
import com.benegedeniz.budsdynamiceq.ui.kit.SubHead

/** One thing search can find. With [onSwitch] it can be changed right there; otherwise tapping opens its page. */
class SearchItem(
    val title: String,
    val place: String,
    val words: String = "",
    val isOn: Boolean = false,
    val enabled: Boolean = true,
    val onSwitch: ((Boolean) -> Unit)? = null,
    val onOpen: () -> Unit = {},
)

/** Names first, then the page they live on and other words people use for them. */
internal fun List<SearchItem>.matching(query: String): List<SearchItem> {
    val wanted = query.trim()
    val (named, rest) = partition { it.title.contains(wanted, ignoreCase = true) }
    return named + rest.filter { it.place.contains(wanted, ignoreCase = true) || it.words.contains(wanted, ignoreCase = true) }
}

@Composable
fun SearchOverlay(isOpen: Boolean, items: @Composable () -> List<SearchItem>, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        isOpen, modifier.fillMaxSize(),
        enter = slideInVertically(motion.defaultSpatialSpec()) { -it / 8 } + fadeIn(motion.fastEffectsSpec()),
        exit = slideOutVertically(motion.fastSpatialSpec()) { -it / 8 } + fadeOut(motion.fastEffectsSpec()),
    ) {
        SearchPage(items(), onClose)
    }
}

@Composable
fun SearchPage(items: List<SearchItem>, onClose: () -> Unit, startQuery: String = "", autoFocus: Boolean = true) {
    var query by rememberSaveable { mutableStateOf(startQuery) }
    val scheme = MaterialTheme.colorScheme
    val suggestions = listOf(R.string.equalizer, R.string.earbud_fit_test, R.string.language, R.string.find_my_earbuds)
    Column(
        Modifier.fillMaxSize().background(scheme.background).statusBarsPadding().navigationBarsPadding().imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SearchField(
            query, { query = it }, stringResource(R.string.search_app_wide),
            Modifier.widthIn(max = 640.dp).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp), autoFocus, onClose,
        )
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            val found = remember(query, items) { if (query.isBlank()) emptyList() else items.matching(query) }
            when {
                query.isBlank() -> {
                    SubHead(stringResource(R.string.search_try))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestions.forEach { id ->
                            val word = stringResource(id)
                            if (items.any { it.title == word }) Chip(word) { query = word }
                        }
                    }
                }
                found.isEmpty() -> NothingFound(query.trim())
                else -> Rows { found.forEach { hit -> item { shape -> Hit(hit, query.trim(), shape) } } }
            }
        }
    }
}

@Composable
private fun Hit(hit: SearchItem, query: String, shape: androidx.compose.foundation.shape.RoundedCornerShape) {
    val haptics = LocalHapticFeedback.current
    val change = hit.onSwitch
    val press = if (change != null) {
        Modifier.toggleable(hit.isOn, enabled = hit.enabled, role = Role.Switch) {
            haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            change(it)
        }
    } else Modifier.springClickable(0.dp, 0.dp, .985f, onClick = hit.onOpen)
    RowFrame(shape, press) {
        Column(Modifier.weight(1f).alpha(if (hit.enabled) 1f else .5f)) {
            Text(marked(hit.title, query), style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp), fontWeight = FontWeight.SemiBold)
            Text(hit.place, style = SMALL, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (change != null) BudzySwitch(hit.isOn, null, hit.enabled) else Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
    }
}

@Composable
private fun marked(text: String, query: String): AnnotatedString {
    val at = text.indexOf(query, ignoreCase = true)
    if (at < 0) return AnnotatedString(text)
    val color = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        append(text.substring(0, at))
        withStyle(SpanStyle(color = color, fontWeight = FontWeight.Black)) { append(text.substring(at, at + query.length)) }
        append(text.substring(at + query.length))
    }
}

@Composable
private fun NothingFound(query: String) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        IconBlob(RadialShape.Cookie4, 150.dp, scheme.surfaceContainerHighest, Icons.Rounded.SearchOff, scheme.onSurfaceVariant, iconSize = 60.dp)
        Text(stringResource(R.string.search_none, query), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = scheme.onBackground, modifier = Modifier.padding(top = 10.dp))
        Text(stringResource(R.string.search_none_text), style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp), textAlign = TextAlign.Center, color = scheme.onSurfaceVariant)
    }
}
