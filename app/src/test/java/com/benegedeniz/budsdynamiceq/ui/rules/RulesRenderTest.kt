package com.benegedeniz.budsdynamiceq.ui.rules

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.EqRule
import com.benegedeniz.budsdynamiceq.data.model.FlowAction
import com.benegedeniz.budsdynamiceq.data.model.GestureAction
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.WearStateAction
import com.benegedeniz.budsdynamiceq.data.model.WearStateTrigger
import com.benegedeniz.budsdynamiceq.media.SongMetadata
import com.benegedeniz.budsdynamiceq.ui.flow.ActionList
import com.benegedeniz.budsdynamiceq.ui.kit.FlatSheet
import com.benegedeniz.budsdynamiceq.ui.kit.pass
import com.benegedeniz.budsdynamiceq.ui.kit.shoot
import com.benegedeniz.budsdynamiceq.ui.kit.show
import com.benegedeniz.budsdynamiceq.ui.state.RulesUiState
import com.benegedeniz.budsdynamiceq.ui.wearstate.WearContent
import com.benegedeniz.budsdynamiceq.ui.wearstate.WearEditor
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RulesRenderTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val model = BudsModel.BUDS_2_PRO
    private val song = SongMetadata("Blue in Green", "Miles Davis", "Jazz")
    private var state by mutableStateOf(
        RulesUiState(
            rules = listOf(
                EqRule(id = "a", keyword = "podcast", preset = EqPreset.CLEAR, noiseControl = NoiseControlMode.TRANSPARENT, priority = 0),
                EqRule(id = "b", keyword = "jazz", preset = EqPreset.SOFT, noiseControl = NoiseControlMode.NOISE_CANCELLATION, priority = 1),
                EqRule(id = "c", keyword = "techno", preset = EqPreset.BASS_BOOST, noiseControl = NoiseControlMode.IGNORE, priority = 2),
            ),
            isConnected = true, effectiveModel = model, currentMetadata = song, recentHistory = listOf(song, SongMetadata("Hello", "Adele")),
            manualPreset = EqPreset.DYNAMIC, manualNoiseControl = NoiseControlMode.NOISE_CANCELLATION,
        ),
    )

    private fun rules(dark: Boolean = false) = rule.show(dark = dark) { RulesContent(state, { state = state.copy(rules = it) }, { _, _ -> }, {}, {}, {}, {}, {}, {}) }

    @Test fun draggingReordersRules() {
        rules()
        rule.shoot("rules")
        rule.onNodeWithContentDescription("Move podcast").performTouchInput {
            down(center)
            repeat(12) { moveBy(Offset(0f, 20f)) }
            up()
        }
        rule.pass(900)
        assertEquals("a", state.rules[if (state.rules[1].id == "a") 1 else 2].id)
        assertEquals("b", state.rules[0].id)
    }

    @Test fun emptyDark() {
        state = state.copy(rules = emptyList(), currentMetadata = null)
        rules(dark = true)
        rule.shoot("rules-empty-dark")
    }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun smallRussian() {
        rules()
        rule.shoot("rules-ru-small")
    }

    @Test fun songPartsFillTheKeyword() {
        var saved = ""
        rule.show { RuleEditor(null, song, state.recentHistory, model, {}, { keyword, _, _ -> saved = keyword }, {}) }
        rule.onNodeWithText("Save rule").assertIsNotEnabled()
        rule.onNodeWithText("Jazz").performClick()
        rule.pass(300)
        rule.onNodeWithText("Matches the song playing now").assertExists()
        rule.shoot("rule-new")
        rule.onNodeWithText("Save rule").performClick()
        assertEquals("genre: Jazz", saved)
    }

    @Test fun keywordPartsRoundTrip() {
        assertEquals(mapOf(SongPart.TITLE to "Hello", SongPart.ARTIST to "Adele"), partsOf("title:Hello artist: Adele"))
        assertEquals("title: Hello artist: Adele", keywordOf(partsOf("title:Hello artist: Adele")))
    }

    private val wear = listOf(
        WearStateAction("default_removed", "", WearStateTrigger.EARBUD_REMOVED, listOf(FlowAction.SystemAction(GestureAction.PAUSE)), true),
        WearStateAction("default_wearing", "", WearStateTrigger.BOTH_WEARING, listOf(FlowAction.DelayAction(500), FlowAction.SystemAction(GestureAction.PLAY), FlowAction.ModifyVolumeAction(true, 10), FlowAction.TtsAction("Hi")), false),
    )

    @Test fun wearActions() {
        rule.show { WearContent(wear, model, com.benegedeniz.budsdynamiceq.data.model.BudsFinish.BUDS_2_PRO_VIOLET, {}, { _, _ -> }, {}) }
        rule.shoot("wear")
    }

    @Test fun removingAStepAndSaving() {
        var saved: WearStateAction? = null
        rule.show(dark = true) { WearEditor(wear[1], model, com.benegedeniz.budsdynamiceq.data.model.BudsFinish.BUDS_2_PRO_VIOLET, {}) { saved = it } }
        rule.shoot("wear-edit-dark")
        rule.onNodeWithContentDescription("Remove Play").performScrollTo().performClick()
        rule.pass(300)
        rule.onNodeWithText("Save").performClick()
        assertEquals(3, saved!!.actions.size)
    }

    @Test fun actions() {
        rule.show { FlatSheet("Choose an action") { ActionList(model, true, true, emptyList()) {} } }
        rule.shoot("actions")
    }
}
