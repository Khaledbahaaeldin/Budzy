package com.benegedeniz.budsdynamiceq.ui.headshake

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.data.model.FlowAction
import com.benegedeniz.budsdynamiceq.data.model.GestureAction
import com.benegedeniz.budsdynamiceq.data.model.HeadGesture
import com.benegedeniz.budsdynamiceq.gesture.QuaternionSample
import com.benegedeniz.budsdynamiceq.ui.flow.Step
import com.benegedeniz.budsdynamiceq.ui.kit.FlatSheet
import com.benegedeniz.budsdynamiceq.ui.kit.pass
import com.benegedeniz.budsdynamiceq.ui.kit.shoot
import com.benegedeniz.budsdynamiceq.ui.kit.show
import com.benegedeniz.budsdynamiceq.ui.state.HeadShakeUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GesturesRenderTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val model = BudsModel.BUDS_2_PRO
    private val finish = BudsFinish.BUDS_2_PRO_VIOLET

    private fun nods(speed: Float, onY: Boolean = false) = List(60) { i ->
        val a = .2f * sin(i * speed)
        QuaternionSample(i * 20L, if (onY) 0f else sin(a), if (onY) sin(a) else 0f, 0f, cos(a))
    }

    private val nod = HeadGesture(id = "a", name = "Nod twice", actions = listOf(FlowAction.SystemAction(GestureAction.PLAY_PAUSE)), templates = listOf(nods(.4f)))
    private val shake = HeadGesture(
        id = "b", name = "Shake no", templates = listOf(nods(.6f, true)), enabled = false,
        actions = listOf(FlowAction.SystemAction(GestureAction.NEXT_TRACK), FlowAction.DelayAction(500), FlowAction.TtsAction("Skipped")),
    )
    private val walking = HeadGesture(id = "w", name = "Walking", actions = emptyList(), templates = List(8) { nods(.3f) }, isNoiseProfile = true, blockGesturesOnMatch = true)
    private val bus = walking.copy(id = "x", name = "Bus ride", templates = List(8) { nods(.9f, true) }, enabled = false)
    private val ready = HeadShakeUiState(gestures = listOf(nod, shake, walking), headShakeEnabled = true, isConnected = true)
    private var both = true

    @Composable
    private fun Gestures(state: HeadShakeUiState) = GesturesContent(state, model, rememberHeadMotion(null), {}, { both = it }, {}, {}, {}, {}, {}, {}, {}, {}, {})

    @Test fun listening() {
        rule.show { Gestures(ready) }
        rule.shoot("gest")
    }

    @Test fun caughtDark() {
        rule.show(dark = true) { Gestures(ready.copy(lastDetectedGesture = nod)) }
        rule.shoot("gest-hit-dark")
    }

    @Test fun muted() {
        rule.show { Gestures(ready.copy(lastDetectedGesture = walking)) }
        rule.shoot("gest-muted")
    }

    @Test fun blocked() {
        rule.show { Gestures(ready.copy(doubleTapEdgeConflict = true)) }
        rule.shoot("gest-blocked")
    }

    @Test fun oneEarbudIsEnough() {
        rule.show { Gestures(ready.copy(isMissingEarbud = true, requireBothEarbuds = true)) }
        rule.shoot("gest-out")
        rule.onNodeWithText("One earbud is enough").performClick()
        assertEquals(false, both)
    }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun emptySmallRussian() {
        rule.show { Gestures(ready.copy(gestures = emptyList(), headShakeEnabled = false)) }
        rule.shoot("gest-ru-small")
    }

    private var name by mutableStateOf("Nod twice")
    private var steps by mutableStateOf(listOf(Step(FlowAction.SystemAction(GestureAction.PLAY_PAUSE))))

    private fun record(view: RecordView, on: RecordActions = RecordActions(), dark: Boolean = false) = rule.show(dark = dark) {
        RecordContent(view, on, name, { name = it }, steps, { steps = it }, model, finish, rememberHeadMotion(null)) { 3f }
    }

    @Test fun setUpNeedsAName() {
        name = ""
        record(RecordView(RecordingState.SETUP))
        rule.shoot("rec-setup")
        rule.onNodeWithText("Record it").assertIsNotEnabled()
    }

    @Test fun recording() {
        record(RecordView(RecordingState.RECORDING, name, recorded = 2))
        rule.shoot("rec-now")
    }

    @Test fun sampleDone() {
        var redone = false
        record(RecordView(RecordingState.SAMPLE_DONE, name, recorded = 3, warning = R.string.gesture_looks_different), RecordActions(onRedo = { redone = true }), dark = true)
        rule.shoot("rec-done-dark")
        rule.onNodeWithText("Redo last").performClick()
        assertTrue(redone)
    }

    @Test fun caught() {
        record(RecordView(RecordingState.TESTING, name, recorded = 5, isCaught = true))
        rule.shoot("rec-caught")
    }

    @Test fun lost() {
        record(RecordView(RecordingState.SAMPLE_DONE, name, isConnected = false))
        rule.shoot("rec-lost")
    }

    @Test fun recordingAFilter() {
        record(RecordView(RecordingState.CONTINUOUS_RECORDING, "Walking", isFilter = true, progress = .4f))
        rule.shoot("rec-filter")
    }

    @Test fun editing() {
        var on = true
        rule.show { GestureEditor(nod, model, true, {}, {}) { _, _, _, enabled -> on = enabled } }
        rule.shoot("gest-edit")
        rule.onNodeWithText("Use this gesture").performClick()
        rule.onNodeWithText("Save").performClick()
        assertEquals(false, on)
    }

    @Test fun filters() {
        rule.show { MovementContent(listOf(walking, bus), true, { _, _ -> }, {}, {}, {}, {}) }
        rule.shoot("moves")
    }

    @Test fun noFiltersDark() {
        rule.show(dark = true) { MovementContent(emptyList(), true, { _, _ -> }, {}, {}, {}, {}) }
        rule.shoot("moves-empty-dark")
    }

    @Test fun sensor() {
        rule.show { FlatSheet("Live sensor data") { SensorBody(nods(.4f)[5], rememberHeadMotion(null), true) {} } }
        rule.shoot("sensor")
    }

    @Test fun intro1() = intro(0)
    @Test fun intro2() = intro(1)
    @Test fun intro3() = intro(2)

    private fun intro(page: Int) {
        rule.show { FlatSheet(null) { IntroPage(page, finish) } }
        rule.shoot("gest-intro$page")
    }

    @Test fun similar() {
        rule.show { FlatSheet(null) { SimilarArt("Nod twice", nods(.45f), nods(.4f)) } }
        rule.shoot("similar")
    }

    @Test fun collecting() {
        rule.show { CollectContent(1, false, 0, true, {}, {}, {}, {}, {}, {}) }
        rule.shoot("collect")
        rule.onNodeWithContentDescription("Previous pose").assertExists()
    }

    @Test fun collectedDark() {
        rule.show(dark = true) { CollectContent(POSES, false, 0, true, {}, {}, {}, {}, {}, {}) }
        rule.shoot("collect-done-dark")
    }

    @Test fun swingFollowsTheAxisThatMoves() {
        val swing = swingOf(nods(.4f, true), 40)
        assertEquals(1f, swing.maxOf { abs(it) }, .05f)
        assertTrue(swing.min() < -.5f && swing.max() > .5f)
        assertEquals(40, swingOf(emptyList(), 40).size)
    }
}
