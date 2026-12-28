@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.benegedeniz.budsdynamiceq.ui.setup

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.WatchOff
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.kit.Btn
import com.benegedeniz.budsdynamiceq.ui.kit.ButtonKind
import com.benegedeniz.budsdynamiceq.ui.kit.EarbudStage
import com.benegedeniz.budsdynamiceq.ui.kit.Head3D
import com.benegedeniz.budsdynamiceq.ui.kit.HeadPose
import com.benegedeniz.budsdynamiceq.ui.kit.MorphShape
import com.benegedeniz.budsdynamiceq.ui.kit.StepDots
import com.benegedeniz.budsdynamiceq.ui.kit.WideBtn
import com.benegedeniz.budsdynamiceq.ui.kit.display
import com.benegedeniz.budsdynamiceq.ui.kit.rememberClock
import kotlin.math.sin

private enum class IntroPage(val shape: RadialShape, @param:StringRes val title: Int, @param:StringRes val text: Int) {
    WELCOME(RadialShape.Bloom, R.string.intro_welcome_title, R.string.intro_welcome_text),
    RULES(RadialShape.Cookie9, R.string.intro_rules_title, R.string.intro_rules_text),
    GESTURES(RadialShape.Cookie4, R.string.intro_gestures_title, R.string.intro_gestures_text),
    WEARABLE(RadialShape.Burst, R.string.intro_wearable_title, R.string.intro_wearable_text),
    READY(RadialShape.Cookie12, R.string.you_re_all_set, R.string.intro_ready_text),
}

/** Five short pages that share one shape; it changes form as you move on. */
@Composable
fun IntroScreen(startPage: Int = 0, onDone: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    var index by rememberSaveable { mutableIntStateOf(startPage) }
    val page = IntroPage.entries[index]
    val last = IntroPage.entries.lastIndex
    val current by rememberUpdatedState(index)
    BackHandler(index > 0) { index-- }
    val color = when (page) {
        IntroPage.WELCOME -> scheme.primary
        IntroPage.RULES -> scheme.tertiaryContainer
        IntroPage.GESTURES -> scheme.surfaceContainerHighest
        IntroPage.WEARABLE -> scheme.errorContainer
        IntroPage.READY -> scheme.primaryContainer
    }
    // Text keeps its own height, up to a share of the screen, and the picture gets everything that is left.
    BoxWithConstraints(Modifier.fillMaxSize().background(scheme.background)) {
        val textMax = maxHeight * .5f
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .pointerInput(Unit) {
                    var moved = 0f
                    detectHorizontalDragGestures(onDragStart = { moved = 0f }, onDragEnd = {
                        if (moved < -48.dp.toPx() && current < last) index = current + 1
                        if (moved > 48.dp.toPx() && current > 0) index = current - 1
                    }) { change, amount ->
                        change.consume()
                        moved += amount
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().heightIn(min = 150.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                val side = minOf(maxHeight - 16.dp, maxWidth - 24.dp, 330.dp)
                MorphShape(page.shape, color, Modifier.size(side), rollIn = true)
                AnimatedContent(
                    page,
                    transitionSpec = {
                        (scaleIn(spring(.6f, 260f), .8f) + fadeIn(motion.defaultEffectsSpec())) togetherWith (scaleOut(motion.fastSpatialSpec(), .9f) + fadeOut(motion.fastEffectsSpec()))
                    },
                    label = "art",
                ) { Art(it, side) }
            }
            AnimatedContent(
                page,
                Modifier.heightIn(max = textMax),
                transitionSpec = {
                    val way = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(motion.defaultSpatialSpec()) { it / 5 * way } + fadeIn(motion.defaultEffectsSpec())) togetherWith
                        (slideOutHorizontally(motion.fastSpatialSpec()) { -it / 8 * way } + fadeOut(motion.fastEffectsSpec()))
                },
                label = "text",
            ) { shown ->
                Column(
                    Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(shown.title), style = display(36), color = scheme.onBackground, modifier = Modifier.semantics { heading() })
                    Text(stringResource(shown.text), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 24.sp, letterSpacing = 0.sp), color = scheme.onSurfaceVariant, minLines = 2)
                }
            }
            StepDots(IntroPage.entries.size, index)
            Row(Modifier.widthIn(max = 592.dp).fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (index < last) Btn(stringResource(R.string.skip), onDone, kind = ButtonKind.TEXT)
                WideBtn(stringResource(if (index < last) R.string.btn_next else R.string.btn_get_started), { if (index < last) index++ else onDone() })
            }
        }
    }
}

@Composable
private fun Art(page: IntroPage, side: Dp) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.size(side), contentAlignment = Alignment.Center) {
        when (page) {
            IntroPage.WELCOME, IntroPage.READY ->
                EarbudStage(BudsFinish.of(com.benegedeniz.budsdynamiceq.bluetooth.BudsModel.BUDS_2_PRO).last(), null, scheme.primary, side, scale = side / 300.dp * 1.1f)
            IntroPage.RULES -> Icon(Icons.Rounded.LibraryMusic, null, Modifier.size(side * .36f), tint = scheme.onTertiaryContainer)
            IntroPage.WEARABLE -> Icon(Icons.Rounded.WatchOff, null, Modifier.size(side * .33f), tint = scheme.onErrorContainer)
            IntroPage.GESTURES -> {
                val clock by rememberClock()
                Head3D(Modifier.fillMaxWidth(.8f).height(side * .8f)) { HeadPose.of(.35f + sin(clock * 1.4f) * .35f, .1f + sin(clock * 2.1f) * .12f) }
            }
        }
    }
}
