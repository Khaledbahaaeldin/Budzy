package com.benegedeniz.budsdynamiceq.service

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsController
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.EqRule
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.ui.home.loadEarbuds
import com.benegedeniz.budsdynamiceq.ui.widget.outside
import com.benegedeniz.budsdynamiceq.ui.widget.pairPicture
import com.benegedeniz.budsdynamiceq.util.LanguageUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Keeps the lasting notification in step with the earbuds, the matched rule and the language. */
class NotificationCoordinator(
    private val context: Context, private val scope: CoroutineScope, private val budsController: BudsController, private val notes: NotificationManagerHelper,
) {
    private val language = MutableStateFlow(0)
    private val prefs = context.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE)
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> if (key == "AppLanguage") language.value++ }
    private var picture: Pair<BudsFinish, Bitmap>? = null

    fun stop() = prefs.unregisterOnSharedPreferenceChangeListener(listener)

    fun start() {
        prefs.registerOnSharedPreferenceChangeListener(listener)
        scope.launch {
            combine(budsController.outside(), budsController.lastMatchedRule, language) { buds, rule, _ -> buds to rule }.collect { (buds, rule) ->
                val finish = buds.finish
                if (finish != null && picture?.first != finish) {
                    picture = finish to pairPicture(loadEarbuds(context.resources, finish), (48 * context.resources.displayMetrics.density).toInt())
                }
                notes.showStatus(buds, rule?.let { ruleText(LanguageUtils.setLocale(context), it) }, picture?.second?.takeIf { finish != null })
            }
        }
    }
}

/** Names the rule and only what it changes. */
internal fun ruleText(words: Context, rule: EqRule): String {
    val sound = rule.preset.takeIf { it != EqPreset.DEFAULT && it != EqPreset.IGNORE }?.displayNameRes
    val noise = rule.noiseControl.takeIf { it != NoiseControlMode.DEFAULT && it != NoiseControlMode.IGNORE }?.displayNameRes
    val changes = listOfNotNull(sound, noise).joinToString(", ") { words.getString(it) }
    return if (changes.isEmpty()) words.getString(R.string.active_rule, rule.keyword) else words.getString(R.string.out_rule, rule.keyword, changes)
}
